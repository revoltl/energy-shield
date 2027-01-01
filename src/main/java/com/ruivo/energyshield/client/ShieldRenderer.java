package com.ruivo.energyshield.client;

import com.mojang.blaze3d.platform.GlStateManager;
import com.ruivo.energyshield.ClientConfig;
import com.ruivo.energyshield.ShieldSpecialization;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import java.util.Arrays;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.slf4j.Logger;

/**
 * 能量护盾的四态特效，配色与图层取自参考特效（C60 五边形六边形错位护盾）：
 * 青蓝为主壳色，橙金为能量点缀。对应关系如下。
 * <ul>
 *   <li>常驻：carbonShell 晶格、circuitRims 暖色电路边、carbonNodes 橙金节点、cellLight 蓝橙光晕、
 *       joiningDust 漂浮尘埃、光环。</li>
 *   <li>恢复：joiningDust 向心汇聚，晶格出现自下而上的奶金扫描带，光环增强。</li>
 *   <li>受击：impactCore 暖白核心闪光、shockFront 冲击环、shockDust 冲击尘、impactShards 飞散碎片。</li>
 *   <li>消失：碳壳面片碎裂、shockFront 水平冲击环、dissolveBits 青金消散粒子。</li>
 * </ul>
 * 球心位于佩戴者躯干中心，半径由客户端配置决定，足以包住玩家并留有边距。
 * 第一人称时贴近相机的几何自动淡出，其余几何按混合方式与贴图分批提交。
 */
final class ShieldRenderer {
    private static final Logger LOG = LogUtils.getLogger();
    private static final double TAU = Math.PI * 2.0;
    private static final ShieldGeometry GEO = ShieldGeometry.build(2);
    private static final double CENTRE_HEIGHT = 0.54;
    private static final int EDGE_SEG = 3;
    private static final int KIND_FILL = 0, KIND_EDGE = 1;
    private static final float[][] CORNER = {{-1, -1}, {-1, 1}, {1, 1}, {1, -1}};

    private ShieldRenderer() {}

    /** 护盾半径由客户端配置的缩放倍率决定。 */
    private static double baseRadius() {
        return ClientConfig.SHIELD_SCALE.get();
    }

    // Render-thread batch state, reset after each instance, including failed draws.
    private static float layerOpacity = 1f;

    // ------------------------------------------------------------------ 顶点缓冲

    private static final class Floats {
        float[] a = new float[4096];
        int n;

        void clear() { n = 0; }

        void add7(float x, float y, float z, float r, float g, float b, float al) {
            if (n + 7 > a.length) a = Arrays.copyOf(a, Math.max(a.length * 2, n + 7));
            a[n] = x; a[n + 1] = y; a[n + 2] = z; a[n + 3] = r; a[n + 4] = g; a[n + 5] = b; a[n + 6] = al * layerOpacity;
            n += 7;
        }

        void add9(float x, float y, float z, float u, float v, float r, float g, float b, float al) {
            if (n + 9 > a.length) a = Arrays.copyOf(a, Math.max(a.length * 2, n + 9));
            a[n] = x; a[n + 1] = y; a[n + 2] = z; a[n + 3] = u; a[n + 4] = v;
            a[n + 5] = r; a[n + 6] = g; a[n + 7] = b; a[n + 8] = al * layerOpacity;
            n += 9;
        }
    }

    private static final Floats TRIS = new Floats(), QUADS = new Floats(), SPRITES = new Floats();
    /** 碎片类几何用普通透明混合，保证金色在明亮天空前仍然是金色。 */
    private static final Floats FRAGS = new Floats(), SHARDS = new Floats();
    private static final Matrix4f POSE = new Matrix4f();
    private static final Vector3f TMP = new Vector3f(), RIGHT = new Vector3f(), UP = new Vector3f();
    private static double CAM_X, CAM_Y, CAM_Z;
    private static Quaternionf CAM_ROT = new Quaternionf();
    private static final ResourceLocation PARTICLES =
            ResourceLocation.fromNamespaceAndPath("energy_shield", "textures/effect/shield_particles.png");
    private static boolean WARNED;

    // ------------------------------------------------------------------ 每帧入口

    static void onRender(RenderLevelStageEvent event) {
        if (!ClientConfig.SHOW_EFFECTS.get()) return;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        if (ShieldFxClient.INSTANCES.isEmpty() && ShieldFxClient.BURSTS.isEmpty()
                && ShieldFxClient.ARCS.isEmpty() && ShieldFxClient.FROST.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick();
        double now = mc.level.getGameTime() + partial;
        Camera cam = event.getCamera();
        Vec3 eye = cam.getPosition();
        CAM_X = eye.x; CAM_Y = eye.y; CAM_Z = eye.z;
        CAM_ROT = cam.rotation();
        POSE.set(RenderSystem.getModelViewMatrix()).mul(event.getPoseStack().last().pose());
        TRIS.clear();
        QUADS.clear();
        SPRITES.clear();
        FRAGS.clear();
        SHARDS.clear();
        for (ShieldFxClient.Instance inst : ShieldFxClient.INSTANCES.values()) {
            if (ShieldFxClient.hidden(mc, inst.entityId)) continue;
            try {
                drawInstance(inst, mc, partial, now);
            } catch (RuntimeException ex) {
                if (!WARNED) {
                    WARNED = true;
                    LOG.error("[energy_shield] 护盾特效绘制出错：{}", ex.toString());
                }
            } finally {
                layerOpacity = 1f;
            }
        }
        drawElementEvents(mc, now, partial, event.getPoseStack());
        layerOpacity = 1f;
        if (TRIS.n == 0 && QUADS.n == 0 && SPRITES.n == 0 && FRAGS.n == 0 && SHARDS.n == 0) return;
        var mv = RenderSystem.getModelViewStack();
        mv.pushPose();
        mv.setIdentity();
        RenderSystem.applyModelViewMatrix();
        try {
            flush(POSE);
        } finally {
            mv.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static void drawElementEvents(Minecraft mc, double now, float partial, com.mojang.blaze3d.vertex.PoseStack pose) {
        for (var b : ShieldFxClient.BURSTS) {
            double t = net.minecraft.util.Mth.clamp((now-b.start())/14,0,1);
            boolean cold = b.radius() < 0;
            var o = b.center();
            double r = Math.abs(b.radius())*(1-(1-t)*(1-t));
            float alpha = (float)(1-t) * ShieldFxClient.effectOpacity(mc, b.owner());
            if (alpha <= 0) continue;
            float red = b.electric() ? .1f : cold ? .31f : 1;
            float green = b.electric() ? .48f : cold ? .83f : .23f, blue = cold || b.electric() ? 1 : .02f;
            for (int k=0;k<3;k++) {
                addRing(HORIZONTAL,o.x,o.y-.59+k*.24,o.z,r*(1-.055*k),.12-.035*k,
                        red,green,blue,alpha*(.84f-.19f*k),72);
            }
            for (int i=0;i<80;i++) {
                double a = i*TAU/80 + t*.24;
                double x = o.x+r*Math.cos(a), z = o.z+r*Math.sin(a);
                double y = o.y-.58 + Math.sin(t*Math.PI)*ShieldGeometry.hash(i,476)*1.3;
                addSprite(x,y,z,.13f,.36f,red,green,blue,alpha,false);
                if (b.electric()) {
                    double next = a+TAU/80;
                    double y2 = o.y-.58 + Math.sin(t*Math.PI)*ShieldGeometry.hash((i+1)%80,476)*1.3;
                    bolt(new Vec3(x,y,z),new Vec3(o.x+r*Math.cos(next),y2,o.z+r*Math.sin(next)),
                            new Vec3(0,.045,0),.65f,.95f,1,alpha);
                } else if (cold) addCrystal(x,y,z,.085f,.16f,(float)a,.8f,1,1,alpha);
                else particle(SPRITES,(i & 1) == 0 ? Motif.STAR : Motif.GLOW,
                        x,y+.16,z,.068f,.068f,(float)a,1,.62f,.10f,alpha);
            }
        }
        for (var arc : ShieldFxClient.ARCS) {
            float visibility = ShieldFxClient.effectOpacity(mc, arc.owner());
            if (visibility <= 0) continue;
            Vec3 o = arc.start(), d = arc.end().subtract(o);
            double t = net.minecraft.util.Mth.clamp((now-arc.time())/7,0,1);
            int count = net.minecraft.util.Mth.clamp((int)(d.length()*4),6,80);
            Vec3 side = d.cross(new Vec3(CAM_X,CAM_Y,CAM_Z).subtract(o)).normalize();
            Vec3 previous = o;
            for (int k=1;k<=count;k++) {
                double u = k/(double)count;
                double noise = .42*Math.sin(u*Math.PI);
                int seed = (int)(now*1.5)+k*41;
                Vec3 v = o.add(d.scale(u)).add((ShieldGeometry.hash(seed,1)-.5)*noise,
                        (ShieldGeometry.hash(seed,2)-.5)*noise,(ShieldGeometry.hash(seed,3)-.5)*noise);
                float alpha = (float)(1-t*t) * visibility;
                bolt(previous,v,side.scale(.082),.12f,.38f,1,alpha*.52f);
                bolt(previous,v,side.scale(.022),.78f,.97f,1,alpha);
                if (k%3==0) addSprite(v.x,v.y,v.z,.16f,.16f,.25f,.56f,1,alpha*.57f,false);
                previous = v;
            }
            addSprite(arc.end().x,arc.end().y,arc.end().z,.48f,.48f,.55f,.88f,1,(float)(1-t) * visibility,false);
        }
        if (ClientConfig.DISPLAY_MODE.get() == ClientConfig.DisplayMode.HIDDEN || ClientConfig.EFFECT_OPACITY.get() <= 0) return;
        layerOpacity = (float)(ClientConfig.EFFECT_OPACITY.get() * .01);
        for (var entry : ShieldFxClient.FROST.entrySet()) {
            Entity e = mc.level.getEntity(entry.getKey());
            if (e == null || !e.isAlive()) continue;
            var pos = e.getPosition(partial);
            var frost = entry.getValue();
            double r = e.getBbWidth()*.76+.09, h = e.getBbHeight()+.12;
            float fade = (float)net.minecraft.util.Mth.clamp((frost.until()-now)/4,0,1);
            int count = (int)Math.ceil(frost.amount()*12);
            for (int i=0;i<count;i++) {
                double a = i*2.4+now*.04;
                double y = pos.y + (.18+.73*ShieldGeometry.hash(i,502))*h;
                addCrystal(pos.x+r*Math.cos(a), y, pos.z+r*Math.sin(a),.055f,.095f,
                        (float)a,.58f,.95f,1,.8f*fade);
            }
            if (frost.amount() < 1) continue;
            // Render the resource pack's ice model without changing any world blocks.
            var buffers = mc.renderBuffers().bufferSource();
            int layers = net.minecraft.util.Mth.clamp((int)Math.round(h/(2*r)),1,6);
            float width = (float)(2*r*(.8+.2*fade));
            for (int i=0;i<layers;i++) {
                pose.pushPose();
                try {
                    pose.translate(pos.x-CAM_X-width/2,pos.y-CAM_Y+i*h/layers,pos.z-CAM_Z-width/2);
                    pose.scale(width,(float)(h/layers),width);
                    mc.getBlockRenderer().renderSingleBlock(net.minecraft.world.level.block.Blocks.ICE.defaultBlockState(),
                            pose,buffers,net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,e.blockPosition()),
                            net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY);
                } finally {
                    pose.popPose();
                }
            }
        }
        if (!ShieldFxClient.FROST.isEmpty()) mc.renderBuffers().bufferSource().endBatch();
    }

    private static void bolt(Vec3 a, Vec3 b, Vec3 side, float r, float g, float blue, float alpha) {
        for (int i=0;i<4;i++) {
            Vec3 v = i<2 ? a : b;
            int sign = i==0 || i==3 ? -1 : 1;
            QUADS.add7((float)(v.x+sign*side.x-CAM_X),(float)(v.y+sign*side.y-CAM_Y),
                    (float)(v.z+sign*side.z-CAM_Z),r,g,blue,alpha);
        }
    }

    private static void flush(Matrix4f pose) {
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.depthMask(false);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        try {
            if (FRAGS.n > 0 || SHARDS.n > 0) {
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                if (FRAGS.n > 0) colored(pose, FRAGS, VertexFormat.Mode.TRIANGLES);
                if (SHARDS.n > 0) textured(pose, SHARDS);
            }
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
            if (TRIS.n > 0) colored(pose, TRIS, VertexFormat.Mode.TRIANGLES);
            if (QUADS.n > 0) colored(pose, QUADS, VertexFormat.Mode.QUADS);
            if (SPRITES.n > 0) textured(pose, SPRITES);
        } finally {
            RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
            RenderSystem.depthMask(true);
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
        }
    }

    private static void colored(Matrix4f pose, Floats f, VertexFormat.Mode mode) {
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(mode, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < f.n; i += 7) {
            b.vertex(pose, f.a[i], f.a[i + 1], f.a[i + 2]).color(f.a[i + 3], f.a[i + 4], f.a[i + 5], f.a[i + 6]).endVertex();
        }
        var mesh = b.endOrDiscardIfEmpty();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    private static void textured(Matrix4f pose, Floats batch) {
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, PARTICLES);
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (int i = 0; i < batch.n; i += 9) {
            b.vertex(pose, batch.a[i], batch.a[i + 1], batch.a[i + 2])
                    .uv(batch.a[i + 3], batch.a[i + 4])
                    .color(batch.a[i + 5], batch.a[i + 6], batch.a[i + 7], batch.a[i + 8]).endVertex();
        }
        var mesh = b.endOrDiscardIfEmpty();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    // ------------------------------------------------------------------ 实例

    private static final class Ctx {
        double px, py, pz;   // 球心世界坐标
        double worldX(double x, double y, double z) { return px + x*exX + y*upX + z*ezX; }
        double worldY(double x, double y, double z) { return py + x*exY + y*upY + z*ezY; }
        double worldZ(double x, double y, double z) { return pz + x*exZ + y*upZ + z*ezZ; }
        double radius, centerHeight;
        double t;            // 当前常驻或恢复状态已经持续的秒数
        double fade;
        boolean recharge;
        boolean inside;      // Geometric proximity only, independent of first-person settings.
        float shell, ground, effects;
        float cosY, sinY, cosX, sinX, cosZ, sinZ;
        // 身体坐标系：右方向 ex、上方向 up、前方向 ez。装饰旋转先在身体局部坐标里完成，再乘这一组轴转到世界坐标。
        float exX = 1f, exY = 0f, exZ = 0f;
        float upX = 0f, upY = 1f, upZ = 0f;
        float ezX = 0f, ezY = 0f, ezZ = 1f;
        int style;
        float action;
        int hitCount;
        final float[] hx = new float[4], hy = new float[4], hz = new float[4], hAge = new float[4], hPower = new float[4];
        // 着色结果
        float r, g, b, a;
        double dist;
        // 受击叠加：透明度增量、染色比例、染色目标
        double hitAdd, hitWarm, hitR, hitG, hitB;
    }

    private static final Ctx CTX = new Ctx();
    private static final float[] POSE_FRAME = new float[PlayerPoseFrame.SIZE];
    private static final float[] DUST_W = new float[3];

    // A single palette also recolors recharge pulses, contact rings and break fragments.
    private static void tint(Floats data, int first, int stride, ShieldColors palette) {
        int low = palette.low(), high = palette.high(), mid = palette.mid();
        for (int i = first + stride - 4; i < data.n; i += stride) {
            float light = net.minecraft.util.Mth.clamp((data.a[i] + data.a[i+1] + data.a[i+2] - 1.25f) * .55f, 0f, 1f);
            for (int channel = 0; channel < 3; channel++) {
                int shift = 16 - channel*8;
                float a = (low >> shift) & 255, b = (high >> shift) & 255;
                float accent = (mid >> shift) & 255;
                float color = light < .5f ? a + (accent-a)*light*2 : accent + (b-accent)*(light*2-1);
                data.a[i+channel] = (data.a[i+channel]*.1f + .9f*color/255f);
            }
        }
    }

    private static void drawInstance(ShieldFxClient.Instance inst, Minecraft mc, float partial, double now) {
        int tris = TRIS.n, quads = QUADS.n, sprites = SPRITES.n, fragments = FRAGS.n, shards = SHARDS.n;
        boolean ownView = ShieldFxClient.ownFirstPerson(mc, inst.entityId);
        float visible = inst.visibility(now);
        if (visible <= 0 && !inst.moving(now)) return;
        CTX.shell = visible * (float)(ClientConfig.SHELL_OPACITY.get() * .01)
                * (ownView ? (float)(ClientConfig.FIRST_PERSON_OPACITY.get() * .01) : 1f);
        CTX.ground = !ClientConfig.SHOW_GROUND_RING.get() ? 0f : visible * (float)(ClientConfig.RING_OPACITY.get() * .01)
                * (ownView ? (float)(ClientConfig.FIRST_PERSON_RING_OPACITY.get() * .01) : 1f);
        CTX.action = ShieldFxClient.effectOpacity(mc, inst.entityId);
        CTX.effects = CTX.action * visible;
        if (CTX.shell == 0 && CTX.ground == 0 && CTX.effects == 0 && (CTX.action == 0 || !inst.moving(now))) return;
        CTX.fade = 0;
        drawShell(inst, mc, partial, now);
        if (inst.style > 0) {
            var palette = ShieldColors.sample(inst.style, now);
            tint(TRIS, tris, 7, palette);
            tint(QUADS, quads, 7, palette);
            tint(SPRITES, sprites, 9, palette);
            tint(FRAGS, fragments, 7, palette);
            tint(SHARDS, shards, 9, palette);
        }
        if (inst.breaking || CTX.fade <= 0) return;
        if (CTX.action > 0 && now - inst.dashAt < 7) {
            layerOpacity = CTX.action;
            impactSweep(CTX, inst.dashAxis, now - inst.dashAt);
        }
        if (CTX.effects <= 0 || inst.style <= 0) return;
        int count = ShieldSpecialization.size(inst.style);
        // Keep one shell. Thin out the persistent emitters as more abilities share it.
        for (int order = inst.style; order > 0; order >>>= 3) {
            var type = ShieldSpecialization.fromModel(order & 7);
            if (type == ShieldSpecialization.FLAME || type == ShieldSpecialization.FROST || type == ShieldSpecialization.LIGHTNING)
                elemental(CTX, type, inst, now, count);
        }
    }

    private static void elemental(Ctx c, ShieldSpecialization palette, ShieldFxClient.Instance inst, double now, int count) {
        float meter = inst.heat;
        float opacity = (float)c.fade;
        if (opacity < .005f) return;
        double t = c.t, r = c.radius;
        float pulse = c.hitCount == 0 ? 0 : (float)Math.exp(-5*c.hAge[c.hitCount-1]);
        boolean fire = palette == ShieldSpecialization.FLAME;
        boolean ice = palette == ShieldSpecialization.FROST;
        layerOpacity = c.effects;
        if (c.effects <= 0) return;
        for (int i=0; i<36; i++) {
            if (count > 1 && ShieldGeometry.hash(i, 677 + palette.model) > 1.0 / Math.sqrt(count)) continue;
            double seed = ShieldGeometry.hash(i,503);
            double age = fract(t*(fire ? .85 : .32) + seed*13);
            double y = (ice ? 1-2*age : 2*age-1);
            double radius = r*Math.sqrt(Math.max(0,1-y*y)) + .06 + seed*.17;
            double a = TAU*seed + t*(fire ? .38 : -.28) + .17*Math.sin(9*age+i);
            double lx = radius*Math.cos(a), lz = radius*Math.sin(a);
            double x = c.worldX(lx,y*r,lz), wy = c.worldY(lx,y*r,lz), z = c.worldZ(lx,y*r,lz);
            float alpha = (float)(Math.sin(Math.PI*age)*opacity);
            float size = (float)(.048 + .035*seed);
            float turn = (float)(t*.45+i);
            if (ice) {
                if (i%4 == 0) {
                    particle(SPRITES,Motif.SNOW,x,wy,z,size*1.6f,size*1.6f,turn,.68f,.96f,1,alpha);
                } else {
                    boolean star = i%4 == 1 || (i%4 == 2 && i < 28);
                    float s = size * (star ? .85f : .70f);
                    particle(SPRITES,star ? Motif.STAR : Motif.GLOW,x,wy,z,s,s,turn,
                            star ? .85f : .43f,.94f,1,alpha);
                }
            } else if (fire) {
                boolean star = i%5 < 2;
                float s = size * (star ? .95f : .81f) * (1-.52f*(float)age);
                particle(SPRITES,star ? Motif.STAR : Motif.GLOW,x,wy,z,s,s,turn,
                        1,star ? .72f : .22f,star ? .12f : .028f,alpha*(1-.52f*(float)age));
            } else {
                particle(SPRITES,Motif.CROSS,x,wy,z,size,size,turn,.27f,.48f,1,alpha);
            }
            if (fire && i<24) {
                double angle = TAU*i/24+t*.32;
                double h = r*(.19+.25*seed+.08*Math.sin(t*9+i)) + pulse*.48 + meter*.36;
                double baseY = r*(.28+.12*Math.sin(i*4+t*3));
                double bx = r*.93*Math.cos(angle), bz = r*.93*Math.sin(angle);
                double dx = .095*Math.sin(angle), dz = -.095*Math.cos(angle);
                double flicker = t*8+i*3;
                for (int k=0; k<7; k++) {
                    float u = k/7f, v = (k+1)/7f;
                    double a0 = u*(1.65 + 1.4*Math.sin(flicker-5*u));
                    double a1 = v*(1.65 + 1.4*Math.sin(flicker-5*v));
                    double w0 = (1-u)*(.66+.23*Math.sin(7*u)), w1 = (1-v)*(.66+.23*Math.sin(7*v));
                    float middle = (u+v)*.5f;
                    float glow = opacity*(1-middle)*.86f;
                    flameVertex(c,bx,baseY,bz,dx,dz,h,u,a0-w0,-1,middle,glow);
                    flameVertex(c,bx,baseY,bz,dx,dz,h,u,a0+w0, 1,middle,glow);
                    flameVertex(c,bx,baseY,bz,dx,dz,h,v,a1+w1, 1,middle,glow);
                    flameVertex(c,bx,baseY,bz,dx,dz,h,v,a1-w1,-1,middle,glow);
                }
                addSprite(c.worldX(bx,baseY+.08,bz),c.worldY(bx,baseY+.08,bz),c.worldZ(bx,baseY+.08,bz),.14f,.22f,1,.26f,.02f,.27f*opacity,false);
            }
        }
        if (!fire && !ice) lightning(c, inst, now, pulse);
    }

    // Sweep around the shield along the original dash direction, including during flight.
    private static final int SWEEP_STEPS = 48;
    private static final float[] CIRCLE_X = new float[SWEEP_STEPS + 1], CIRCLE_Y = new float[SWEEP_STEPS + 1];
    static {
        for (int i = 0; i <= SWEEP_STEPS; i++) {
            CIRCLE_X[i] = (float)Math.cos(TAU * i / SWEEP_STEPS);
            CIRCLE_Y[i] = (float)Math.sin(TAU * i / SWEEP_STEPS);
        }
    }

    // Finish one sweep even if the dash hits a wall or ends before the animation.
    private static void impactSweep(Ctx c, Vec3 axis, double age) {
        if (age < 0 || age >= 7) return;
        Ctx frame = burstFrame(axis);
        float ax = frame.upX, ay = frame.upY, az = frame.upZ;
        float cx = (float)(c.px - CAM_X), cy0 = (float)(c.py - CAM_Y), cz = (float)(c.pz - CAM_Z);
        float r = (float)c.radius * 1.025f;
        for (int band = 0; band < 3; band++) {
            double u = (age - band * .5) / 6;
            if (u <= 0 || u >= 1) continue;
            float radial = (float)Math.sin(Math.PI * u), along = (float)Math.cos(Math.PI * u);
            float alpha = (float)(c.fade * Math.min(1, radial * 3) * (band == 0 ? .84 : band == 1 ? .39 : .18));
            float half = r * (band == 0 ? .012f : .006f) * (c.inside ? .7f : 1f);
            float px = 0, py = 0, pz = 0;
            for (int i = 0; i <= SWEEP_STEPS; i++) {
                float cos = CIRCLE_X[i], sin = CIRCLE_Y[i];
                float x = frame.exX * cos + frame.ezX * sin;
                float y = frame.exY * cos + frame.ezY * sin;
                float z = frame.exZ * cos + frame.ezZ * sin;
                float bx = cx + r * (ax * along + x * radial);
                float by = cy0 + r * (ay * along + y * radial);
                float bz = cz + r * (az * along + z * radial);
                // Face the ribbon toward the eye so the ring stays visible at the silhouette.
                float tx = -frame.exX * sin + frame.ezX * cos;
                float ty = -frame.exY * sin + frame.ezY * cos;
                float tz = -frame.exZ * sin + frame.ezZ * cos;
                float nx = ty*bz - tz*by, ny = tz*bx - tx*bz, nz = tx*by - ty*bx;
                float inv = norm3(nx,ny,nz);
                ES1[0] = nx*inv; ES1[1] = ny*inv; ES1[2] = nz*inv;
                if (i > 0) {
                    float blue = band == 0 ? .62f : .15f;
                    ribbon(px,py,pz,bx,by,bz,half, 1,.81f,blue,alpha, 1,.81f,blue,alpha);
                    if (band == 0) ribbon(px,py,pz,bx,by,bz,half*3, 1,.52f,.08f,alpha*.26f, 1,.52f,.08f,alpha*.26f);
                }
                px = bx; py = by; pz = bz;
                ES0[0] = ES1[0]; ES0[1] = ES1[1]; ES0[2] = ES1[2];
            }
        }
    }

    // Build the pentagon graph once. Rotate its anchors with the same transform as the shell faces.
    private static final ShieldGeometry.Face[] POLES = Arrays.stream(GEO.faces)
            .filter(face -> face.sides == 5).toArray(ShieldGeometry.Face[]::new);
    private static final int[][] NEIGHBORS = new int[POLES.length][];
    private static final float[][] ANCHORS = new float[POLES.length][3];
    static {
        for (int i = 0; i < POLES.length; i++) {
            int[] adjacent = new int[POLES.length];
            int size = 0;
            for (int j = 0; j < POLES.length; j++) {
                if (i != j && ShieldGeometry.dot(POLES[i].normal, POLES[j].normal) > 0)
                    adjacent[size++] = j;
            }
            NEIGHBORS[i] = Arrays.copyOf(adjacent, size);
        }
    }

    private static void lightning(Ctx c, ShieldFxClient.Instance inst, double now, float pulse) {
        float meter = Mth.clamp(inst.charge, 0f, 1f);
        float flash = (float)Mth.clamp((inst.dischargeUntil - now) / 8, 0, 1);
        float r = (float)c.radius * 1.02f;
        float scale = c.inside ? .55f : 1;
        for (int i = 0; i < POLES.length; i++) {
            float[] n = POLES[i].normal, point = ANCHORS[i];
            rotate(c, n[0], n[1], n[2], point);
            double x = c.px+r*point[0], y = c.py+r*point[1], z = c.pz+r*point[2];
            float alpha = (float)(c.fade * Math.min(1, .42 + .14*Math.sin(now*.16+i*2.4) + .23*meter + flash));
            float size = scale * (.21f + .055f*meter + .15f*flash);
            addSprite(x,y,z,size,size,.12f,.42f,1,alpha,false);
            addSprite(x,y,z,size*.36f,size*.36f,.74f,.97f,1,alpha,true);
        }
        int count = flash > 0 ? 12 : 5 + Math.round(3*meter);
        int step = (int)Math.floor(now * (.18 + .09*meter));
        int seed = step*31 + inst.entityId;
        int flicker = (int)Math.floor(now*.8)*101 + seed;
        int start = Math.floorMod(seed, POLES.length);
        Arrays.fill(LINKS, 0);
        // Continue from the last tip, favouring unlit faces. A node can carry several
        // branches, but an edge cannot be drawn twice, even in the opposite direction.
        for (int i = 0; i < count; i++) {
            int end = -1;
            for (int tries = 0; tries < POLES.length; tries++) {
                int[] neighbors = NEIGHBORS[start];
                int first = (int)(ShieldGeometry.hash(seed+i,7)*neighbors.length);
                for (int j = 0; j < neighbors.length; j++) {
                    int next = neighbors[(first+j) % neighbors.length];
                    if ((LINKS[start] & (1 << next)) != 0) continue;
                    end = next;
                    if (LINKS[next] == 0) break;
                }
                if (end >= 0) break;
                start = (start+1) % POLES.length;
            }
            if (end < 0) break;
            LINKS[start] |= 1 << end;
            LINKS[end] |= 1 << start;
            float alpha = (float)(c.fade * Math.min(1, .50 + .38*(1-fract(now*.24+.37*i)) + .18*meter + pulse + flash));
            discharge(c,ANCHORS[start],ANCHORS[end],r,alpha,flicker+i*71,scale);
            start = end;
        }

        if (pulse > .20f) {
            int hit = c.hitCount-1;
            float x = c.hx[hit], y = c.hy[hit], z = c.hz[hit];
            float inv = norm3(x,y,z);
            if (inv == 0) return;
            W1[0] = x*inv; W1[1] = y*inv; W1[2] = z*inv;
            for (int i = 0; i < ANCHORS.length; i++) {
                float dot = ShieldGeometry.dot(W1,ANCHORS[i]);
                if (dot > .42f && dot < .99f)
                    discharge(c,ANCHORS[i],W1,r,(float)c.fade*pulse,flicker+i,scale);
            }
        }
    }

    private static final int[] LINKS = new int[POLES.length];

    // Interpolate on the sphere and jitter only the interior points, keeping both endpoints pinned.
    private static void discharge(Ctx c, float[] a, float[] b, float r, float alpha, int seed, float scale) {
        float cx = (float)(c.px - CAM_X), cy = (float)(c.py - CAM_Y), cz = (float)(c.pz - CAM_Z);
        float px = cx + r*a[0], py = cy + r*a[1], pz = cz + r*a[2];
        for (int k = 1; k <= 12; k++) {
            float u = k / 12f, v = 1-u, jitter = u*v*.73f;
            float x = a[0]*v + b[0]*u + jitter*(ShieldGeometry.hash(seed+k,1)-.5f);
            float y = a[1]*v + b[1]*u + jitter*(ShieldGeometry.hash(seed+k,2)-.5f);
            float z = a[2]*v + b[2]*u + jitter*(ShieldGeometry.hash(seed+k,3)-.5f);
            float length = r * norm3(x,y,z);
            float bx = cx + x*length, by = cy + y*length, bz = cz + z*length;
            sparkLine(px,py,pz,bx,by,bz,alpha,scale*(.009f+.007f*ShieldGeometry.hash(seed,k)));
            if (k == 4 || k == 8) {
                float size = .145f*scale;
                addSprite(CAM_X+bx,CAM_Y+by,CAM_Z+bz,size,size,.37f,.33f,1,.66f*alpha,false);
                if (k == 4 || (seed & 1) == 0) {
                    float dx = x + .16f*(b[0]-a[0]) + .48f*(ShieldGeometry.hash(seed+k,4)-.5f);
                    float dy = y + .16f*(b[1]-a[1]) + .48f*(ShieldGeometry.hash(seed+k,5)-.5f);
                    float dz = z + .16f*(b[2]-a[2]) + .48f*(ShieldGeometry.hash(seed+k,6)-.5f);
                    float len = r*norm3(dx,dy,dz);
                    float mx = cx + (dx*len+x*length)*.52f, my = cy + (dy*len+y*length)*.52f, mz = cz + (dz*len+z*length)*.52f;
                    sparkLine(bx,by,bz,mx,my,mz,alpha*.83f,.008f*scale);
                    sparkLine(mx,my,mz,cx+dx*len,cy+dy*len,cz+dz*len,alpha*.57f,.004f*scale);
                }
            }
            px = bx; py = by; pz = bz;
        }
    }

    private static void sparkLine(float ax, float ay, float az, float bx, float by, float bz, float alpha, float width) {
        float x = ay*bz-az*by, y = az*bx-ax*bz, z = ax*by-ay*bx;
        float inv = norm3(x,y,z);
        ES0[0] = ES1[0] = x*inv;
        ES0[1] = ES1[1] = y*inv;
        ES0[2] = ES1[2] = z*inv;
        ribbon(ax,ay,az,bx,by,bz,width*3.8f, .26f,.18f,1,alpha*.37f, .16f,.4f,1,alpha*.37f);
        ribbon(ax,ay,az,bx,by,bz,width, .76f,.96f,1,alpha, .76f,.96f,1,alpha);
    }


    // Some shader packs use a flat vertex colour per triangle. Sample a diameter
    // of the atlas glow instead, so both triangles share the same soft falloff.
    private static void stripVertex(float x, float y, float z, float across,
                                    float r, float g, float b, float alpha) {
        SPRITES.add9(x,y,z,(16 + 10*across)/128f,16f/96f,r,g,b,alpha);
    }

    private static void flameVertex(Ctx c, double x, double y, double z, double dx, double dz,
                                    double h, float u, double bend, float across, float middle, float alpha) {
        x -= dx*bend;
        y += h*u;
        z -= dz*bend;
        stripVertex((float)(c.worldX(x,y,z)-CAM_X), (float)(c.worldY(x,y,z)-CAM_Y),
                (float)(c.worldZ(x,y,z)-CAM_Z),across,1,.86f-.74f*middle,.22f*(1-middle),alpha);
    }

    private static void drawShell(ShieldFxClient.Instance inst, Minecraft mc, float partial, double now) {
        Entity e = inst.entity;
        double px, py, pz;
        float height;
        if (e != null && e.level() == mc.level) {
            px = Mth.lerp(partial, e.xo, e.getX());
            py = Mth.lerp(partial, e.yo, e.getY());
            pz = Mth.lerp(partial, e.zo, e.getZ());
            height = e.getBbHeight();
            inst.lastX = px;
            inst.lastY = py;
            inst.lastZ = pz;
            inst.lastHeight = height;
            PlayerPoseFrame.compute(e, partial, POSE_FRAME);
            inst.exX = POSE_FRAME[3]; inst.exY = POSE_FRAME[4]; inst.exZ = POSE_FRAME[5];
            inst.upX = POSE_FRAME[0]; inst.upY = POSE_FRAME[1]; inst.upZ = POSE_FRAME[2];
            inst.ezX = POSE_FRAME[6]; inst.ezY = POSE_FRAME[7]; inst.ezZ = POSE_FRAME[8];
        } else {
            if (Double.isNaN(inst.lastX)) return;
            px = inst.lastX;
            py = inst.lastY;
            pz = inst.lastZ;
            height = inst.lastHeight;
        }
        if (inst.breaking) {
            drawBreak(inst, px, py, pz, height, now);
            return;
        }
        if (inst.state == ShieldFxClient.State.NONE) return;
        double t = Math.max(0.0, (now - inst.stateStart) / 20.0);
        double fade = smooth(0.0, 0.32, t);
        if (fade <= 0.001) return;

        Ctx c = CTX;
        c.px = px;
        c.centerHeight = height * CENTRE_HEIGHT;
        c.py = py + c.centerHeight;
        c.pz = pz;
        c.exX = inst.exX; c.exY = inst.exY; c.exZ = inst.exZ;
        c.upX = inst.upX; c.upY = inst.upY; c.upZ = inst.upZ;
        c.ezX = inst.ezX; c.ezY = inst.ezY; c.ezZ = inst.ezZ;
        c.style = Math.max(0, inst.style);
        c.t = t;
        c.fade = fade;
        c.recharge = inst.state == ShieldFxClient.State.RECHARGE;

        double spin, tiltX, tiltZ;
        if (c.recharge) {
            spin = -0.55 * t + 0.7;
            tiltX = 0.42;
            tiltZ = 0.24 + 0.05 * Math.sin(t * 1.3);
        } else {
            spin = 0.24 * t + 0.7;
            tiltX = 0.42 + 0.07 * Math.sin(t * 0.55);
            tiltZ = 0.24;
        }
        c.cosY = (float) Math.cos(spin); c.sinY = (float) Math.sin(spin);
        c.cosX = (float) Math.cos(tiltX); c.sinX = (float) Math.sin(tiltX);
        c.cosZ = (float) Math.cos(tiltZ); c.sinZ = (float) Math.sin(tiltZ);

        double radius = baseRadius();
        if (c.recharge) radius *= 1.0 - 0.016 * (0.5 + 0.5 * Math.sin(TAU * t / 1.1));
        else radius *= 1.0 + 0.012 * Math.sin(TAU * t / 2.8);

        c.hitCount = 0;
        for (ShieldFxClient.Hit h : inst.hits) {
            double age = (now - h.start()) / 20.0;
            if (age < 0 || age >= ShieldFxClient.HIT_SECONDS || c.hitCount >= 4) continue;
            c.hx[c.hitCount] = h.dx();
            c.hy[c.hitCount] = h.dy();
            c.hz[c.hitCount] = h.dz();
            c.hAge[c.hitCount] = (float) age;
            c.hPower[c.hitCount] = h.power();
            radius += 0.07 * h.power() * Math.exp(-age / 0.07);
            c.hitCount++;
        }
        c.radius = radius;
        double dcx = CAM_X - c.px, dcy = CAM_Y - c.py, dcz = CAM_Z - c.pz;
        c.inside = dcx * dcx + dcy * dcy + dcz * dcz < (radius - 0.02) * (radius - 0.02);

        if (c.ground > 0) {
            layerOpacity = c.ground;
            addGroundGlow(c, 1.0);
        }
        if (c.shell > 0) {
            layerOpacity = c.shell;
            addFaces(c);
            addEdges(c);
            addNodes(c);
            addCellLights(c);
        }
        if (c.effects > 0) {
            layerOpacity = c.effects;
            if (c.recharge) addRechargeDust(c);
            else addIdleDust(c);
            addHitSprites(c);
        }
        if (c.action > 0) motion(c, inst, now);
    }

    // Curved strips are batched with the shell. World-space axes keep wakes aligned with motion.
    private static final Ctx HORIZONTAL = new Ctx();

    // Staggered, tapered blades on two inclined orbits. A burst briefly accelerates the vortex.
    private static void windBlades(Ctx c, double age) {
        double boost = net.minecraft.util.Mth.clamp(1-age, 0, 1);
        float opacity = (float)c.fade;
        for (int i=0; i<6; i++) {
            int sign = i%2==0 ? 1 : -1;
            double tilt = sign*.66 + .14*Math.sin(c.t*1.9);
            double sin = Math.sin(tilt), cos = Math.cos(tilt);
            double phase = TAU*i/6 + sign*(c.t*2.95 - boost*boost*1.9);
            double radius = c.radius*(1.055+.065*boost);
            for (int k=0; k<14; k++) {
                for (int corner=0; corner<4; corner++) {
                    double u = (k+(corner>=2 ? 1 : 0))/14.0;
                    double angle = phase + sign*u*1.12;
                    double width = .13*Math.sin(Math.PI*u)*u;
                    boolean rim = corner==0 || corner==3;
                    double d = radius - (rim ? 0 : width);
                    double z = Math.sin(angle)*d;
                    float a = (float)(opacity*.94*Math.pow((k+.5)/14,.72));
                    double x = d*Math.cos(angle);
                    stripVertex((float)(c.worldX(x,z*sin,z*cos)-CAM_X),
                            (float)(c.worldY(x,z*sin,z*cos)-CAM_Y), (float)(c.worldZ(x,z*sin,z*cos)-CAM_Z),
                            rim ? 0 : 1, 1,.77f,1,a);
                }
            }
            double head = phase + sign*1.12;
            double z = radius*Math.sin(head);
            addSprite(c.worldX(radius*Math.cos(head),z*sin,z*cos),
                    c.worldY(radius*Math.cos(head),z*sin,z*cos),
                    c.worldZ(radius*Math.cos(head),z*sin,z*cos),.06f,.06f,1,.84f,1,.8f*opacity,true);
        }
    }

    private static void bubbles(Ctx c) {
        float opacity = (float)c.fade;
        for (int i=0; i<24; i++) {
            double u = fract(c.t*(.26+.14*ShieldGeometry.hash(i,48))+ShieldGeometry.hash(i,39));
            double h = u*1.72-.86;
            double angle = TAU*ShieldGeometry.hash(i,23)+.15*Math.sin(c.t*3+i);
            double d = c.radius*Math.sqrt(1-h*h)+.04;
            float size = .045f+.064f*ShieldGeometry.hash(i,84);
            particle(SPRITES,Motif.BUBBLE,c.worldX(d*Math.cos(angle),h*c.radius,d*Math.sin(angle)),
                    c.worldY(d*Math.cos(angle),h*c.radius,d*Math.sin(angle)),
                    c.worldZ(d*Math.cos(angle),h*c.radius,d*Math.sin(angle)),size,size,0,
                    .58f,1,.86f,opacity*(float)Math.sin(u*Math.PI));
        }
    }

    private static final Ctx BURST_FRAME = new Ctx();

    // Align the dash sweep and storm rings to the impulse at launch.
    private static Ctx burstFrame(Vec3 axis) {
        if (axis.lengthSqr() < .001) return HORIZONTAL;
        Ctx frame = BURST_FRAME;
        Vec3 right = Math.abs(axis.z) < .99 ? axis.cross(new Vec3(0,0,1)) : axis.cross(new Vec3(1,0,0));
        right = right.normalize();
        Vec3 forward = right.cross(axis);
        frame.exX = (float)right.x; frame.exY = (float)right.y; frame.exZ = (float)right.z;
        frame.upX = (float)axis.x; frame.upY = (float)axis.y; frame.upZ = (float)axis.z;
        frame.ezX = (float)forward.x; frame.ezY = (float)forward.y; frame.ezZ = (float)forward.z;
        return frame;
    }

    private static void motion(Ctx c, ShieldFxClient.Instance inst, double now) {
        layerOpacity = c.action;
        double age = (now - inst.burstAt) / 14;
        if (age >= 0 && age < 1) {
            var o = inst.origin;
            double radius = inst.burstRadius * (1 - (1-age)*(1-age));
            float alpha = (float)((1-age)*.86);
            Ctx frame = burstFrame(inst.burstAxis);
            addRing(frame, o.x,o.y,o.z, radius,.065, .65f,1,1,alpha,64);
            addRing(frame, o.x+frame.upX*.12,o.y+frame.upY*.12,o.z+frame.upZ*.12,
                    radius*.8,.15, .35f,.48f,1,alpha*.55f,64);
            for (int i=0; i<42; i++) {
                double angle = TAU*i/42 + age;
                double x = radius*Math.cos(angle), y = age*(1+i%4), z = radius*Math.sin(angle);
                particle(SPRITES,i%3 == 0 ? Motif.CURL : Motif.CROSS,
                        o.x+frame.worldX(x,y,z), o.y+frame.worldY(x,y,z), o.z+frame.worldZ(x,y,z),
                        .11f,.13f,(float)angle,.67f,.96f,1,alpha);
            }
        }
        boolean active = now < inst.until;
        if (c.effects > 0) {
            layerOpacity = c.effects;
            if (ShieldSpecialization.contains(c.style, ShieldSpecialization.STORM)) windBlades(c, age);
            if (ShieldSpecialization.contains(c.style, ShieldSpecialization.TIDE)) bubbles(c);
        }
        if (!active && (c.effects <= 0 || !ShieldSpecialization.contains(c.style, ShieldSpecialization.TIDE))) return;
        if (active) layerOpacity = c.action;
        boolean tide = !active || inst.move == com.ruivo.energyshield.network.ShieldFxNet.SURGE;
        boolean dash = active && !tide;
        Vec3 axis = active ? inst.axis : new Vec3(c.upX,c.upY,c.upZ);
        Vec3 u = active ? axis.cross(Math.abs(axis.y) > .95 ? new Vec3(1,0,0) : new Vec3(0,1,0)).normalize()
                : new Vec3(c.exX,c.exY,c.exZ);
        Vec3 v = axis.cross(u);
        float alpha = (float)(c.fade * (active ? Math.min(1, (inst.until-now)/2) : .45));
        if (alpha < .004) return;
        RIGHT.set(1,0,0).rotate(CAM_ROT);
        UP.set(0,1,0).rotate(CAM_ROT);
        int arms = dash ? 8 : 3;
        int segments = dash ? 8 : 30;
        for (int k=0; k<arms; k++) {
            // Dash strips travel along the axis, so their width must be tangential.
            double angle = TAU*k/arms;
            Vec3 across = dash ? v.scale(Math.cos(angle)).subtract(u.scale(Math.sin(angle))) : axis;
            float x0=0,y0=0,z0=0,w0=0,a0=0;
            for (int i=0; i<=segments; i++) {
                double f = (double)i/segments;
                double a = TAU*k/arms + (dash ? .1*f : now*(active ? .41 : .027) + f*(active ? 7 : 2.65));
                double along = active ? .8 - f*(dash ? 3.8 : 4.6) :
                        .12*Math.sin(3*a + now*.055) + .21*(k-1) - .25;
                double radius = active ? .55 + .52*f : Math.sqrt(Math.max(.01,c.radius*c.radius-along*along))+.045;
                double dx = Math.cos(a)*radius, dy = Math.sin(a)*radius;
                double x = c.px + along*axis.x + dx*u.x + dy*v.x;
                double y = c.py + along*axis.y + dx*u.y + dy*v.y;
                double z = c.pz + along*axis.z + dx*u.z + dy*v.z;
                float h = (float)Math.sin(Math.PI*f);
                float w = h*(dash ? .045f : tide ? .066f : .048f);
                float r = dash ? 1 : tide ? .06f : .54f;
                float g = dash ? .62f : tide ? .93f : .77f;
                float b = dash ? .14f : 1;
                float xx=(float)(x-CAM_X), yy=(float)(y-CAM_Y), zz=(float)(z-CAM_Z);
                if (i > 0) {
                    float aMid = (a0+h*alpha)*.5f;
                    float wx = (float)across.x, wy = (float)across.y, wz = (float)across.z;
                    stripVertex(x0-w0*wx,y0-w0*wy,z0-w0*wz,-1,r,g,b,aMid);
                    stripVertex(x0+w0*wx,y0+w0*wy,z0+w0*wz, 1,r,g,b,aMid);
                    stripVertex(xx+w*wx,yy+w*wy,zz+w*wz, 1,r,g,b,aMid);
                    stripVertex(xx-w*wx,yy-w*wy,zz-w*wz,-1,r,g,b,aMid);
                }
                if (dash) {
                    if ((i+k)%4 == 0) addSprite(x,y,z,.055f,.055f,r,g,b,h*alpha,true);
                } else if (i > 0 && (i+k)%4 == 0) {
                    // Point the bright end along the wake, including when the camera rolls.
                    float dxCam = x0-xx, dyCam = y0-yy, dzCam = z0-zz;
                    float angleCam = (float)Math.atan2(-RIGHT.dot(dxCam,dyCam,dzCam),UP.dot(dxCam,dyCam,dzCam));
                    particle(SPRITES,active ? Motif.COMET : Motif.STAR,x,y,z,.075f,active ? .17f : .075f,
                            angleCam,r,g,b,h*alpha);
                }
                x0=xx; y0=yy; z0=zz; w0=w; a0=h*alpha;
            }
        }
    }

    // ------------------------------------------------------------------ 旋转、菲涅尔与受击

    private static void rotate(Ctx c, float lx, float ly, float lz, float[] out) {
        float x1 = lx * c.cosY + lz * c.sinY;
        float z1 = -lx * c.sinY + lz * c.cosY;
        float y2 = ly * c.cosX - z1 * c.sinX;
        float z2 = ly * c.sinX + z1 * c.cosX;
        float dx = x1 * c.cosZ - y2 * c.sinZ;
        float dy = x1 * c.sinZ + y2 * c.cosZ;
        out[0] = dx * c.exX + dy * c.upX + z2 * c.ezX;
        out[1] = dx * c.exY + dy * c.upY + z2 * c.ezY;
        out[2] = dx * c.exZ + dy * c.upZ + z2 * c.ezZ;
    }

    /** 把身体局部坐标直接转到世界方向（不再叠加装饰旋转），供尘埃等圆形分布使用。 */
    private static void toWorld(Ctx c, float lx, float ly, float lz, float[] out) {
        out[0] = lx * c.exX + ly * c.upX + lz * c.ezX;
        out[1] = lx * c.exY + ly * c.upY + lz * c.ezY;
        out[2] = lx * c.exZ + ly * c.upZ + lz * c.ezZ;
    }

    /** 菲涅尔项，0 表示正对视线，1 表示贴着轮廓；同时把顶点到相机的距离写入 c.dist。 */
    private static double fresnel(Ctx c, float wx, float wy, float wz) {
        double vx = CAM_X - (c.px + wx * c.radius);
        double vy = CAM_Y - (c.py + wy * c.radius);
        double vz = CAM_Z - (c.pz + wz * c.radius);
        double vl = Math.sqrt(vx * vx + vy * vy + vz * vz);
        c.dist = vl;
        double facing = vl < 1e-6 ? 1.0 : Math.abs(wx * vx + wy * vy + wz * vz) / vl;
        return Math.pow(1.0 - Math.min(1.0, facing), 2.15);
    }

    /**
     * 汇总所有正在播放的受击冲击：c.hitAdd 为透明度增量，c.hitWarm 为染色比例，
     * c.hitR/G/B 为染色目标（起始暖金，随时间冷却回青蓝）。
     */
    private static void hitBoost(Ctx c, float wx, float wy, float wz) {
        c.hitAdd = 0.0;
        c.hitWarm = 0.0;
        c.hitR = 1.0; c.hitG = 0.90; c.hitB = 0.68;
        double sum = 0.0, sr = 0.0, sg = 0.0, sb = 0.0, warm = 0.0;
        for (int h = 0; h < c.hitCount; h++) {
            double ht = c.hAge[h];
            if (ht < 0 || ht >= ShieldFxClient.HIT_SECONDS) continue;
            double left = 1.0 - ht / ShieldFxClient.HIT_SECONDS;
            boolean vertical = c.hy[h] < -0.9f && Math.abs(c.hx[h]) < 0.05f && Math.abs(c.hz[h]) < 0.05f;
            double ring, hot;
            double flash = Math.exp(-ht / 0.16) * c.hPower[h] * 0.5;
            if (vertical) {
                // 无来源默认受击：冲击环沿身体上方向自脚侧升到头侧，站立时与世界竖直一致。
                double upDot = wx * c.upX + wy * c.upY + wz * c.upZ;
                double frontY = -0.95 + 2.05 * Math.min(1.0, ht / ShieldFxClient.HIT_SECONDS);
                double dyw = upDot - frontY;
                ring = Math.exp(-(dyw * dyw) / (0.24 * 0.24)) * c.hPower[h] * (0.45 + 0.55 * left);
                double hdy = upDot + 0.55;
                hot = Math.exp(-(hdy * hdy) / 0.09) * Math.exp(-ht / 0.13) * c.hPower[h];
            } else {
                double dt = wx * c.hx[h] + wy * c.hy[h] + wz * c.hz[h];
                double ang = Math.acos(net.minecraft.util.Mth.clamp(dt, -1.0, 1.0));
                double front = ht * 4.6;
                double dr = (ang - front) / 0.22;
                ring = Math.exp(-dr * dr) * c.hPower[h] * (0.35 + 0.65 * left);
                hot = Math.exp(-ang * ang / 0.14) * Math.exp(-ht / 0.13) * c.hPower[h];
            }
            double cool = Math.min(1.0, ht / 0.42);
            double ringR = 1.0 - 0.58 * cool, ringG = 0.78 + 0.07 * cool, ringB = 0.32 + 0.68 * cool;
            double wHot = hot * 1.8 + flash * 0.95;
            double wRing = ring * 1.2;
            c.hitAdd += wRing + wHot * 0.95 + flash * 0.25;
            sr += 1.0 * wHot + ringR * wRing;
            sg += 0.90 * wHot + ringG * wRing;
            sb += 0.70 * wHot + ringB * wRing;
            sum += wHot + wRing;
            warm += Math.min(1.0, hot * 1.15 + ring * 0.95 * (1.0 - 0.55 * cool) + flash * 0.75);
        }
        if (sum > 1e-5) {
            c.hitR = sr / sum;
            c.hitG = sg / sum;
            c.hitB = sb / sum;
        }
        c.hitAdd *= c.effects;
        c.hitWarm = Math.min(1.0, warm) * c.effects;
    }

    private static double waveBand(Ctx c, float ly) {
        double wave = -1.10 + 2.20 * fract(c.t / 1.1);
        double dy = ly - wave;
        double band = Math.exp(-(dy * dy) / (0.16 * 0.16));
        double dy2 = dy + 0.30;
        double band2 = Math.exp(-(dy2 * dy2) / (0.10 * 0.10)) * 0.45;
        return Math.min(1.0, band + band2) * c.effects;
    }

    private static double waveAdd(Ctx c, float ly) {
        if (!c.recharge) return 0.0;
        double wave = -1.10 + 2.20 * fract(c.t / 1.1);
        double dy = ly - wave;
        double band = Math.exp(-(dy * dy) / (0.16 * 0.16));
        double dy2 = dy + 0.30;
        double band2 = Math.exp(-(dy2 * dy2) / (0.10 * 0.10)) * 0.45;
        double trail = Math.exp(-(dy * dy) / (0.42 * 0.42)) * 0.28;
        return (band + band2 + trail) * c.effects;
    }

    // ------------------------------------------------------------------ 面片与棱线着色

    /**
     * FILL 或 EDGE 顶点的颜色与透明度，结果写入 c.r、c.g、c.b、c.a。
     * warm 用于棱线的暖色电路描边（0 到 1）。
     */
    private static void shade(Ctx c, float lx, float ly, float lz, float wx, float wy, float wz, int kind, float warm) {
        double fres = fresnel(c, wx, wy, wz);
        hitBoost(c, wx, wy, wz);
        double act = c.recharge ? 0.88 + 0.12 * Math.sin(TAU * c.t / 1.1) : 0.80 + 0.20 * Math.sin(TAU * c.t / 2.8);
        double edgeA = (0.20 + 0.74 * fres) * act;
        double faceA = (0.04 + 0.30 * fres) * act;
        double lift = 0.26 * fres;

        double r, g, b, alpha;
        if (kind == KIND_FILL) {
            r = 0.07 + (1.0 - 0.07) * lift * 0.55;
            g = 0.47 + (1.0 - 0.47) * lift * 0.55;
            b = 0.85 + (1.0 - 0.85) * lift * 0.55;
            alpha = faceA;
        } else {
            r = 0.22; g = 0.80; b = 1.0;
            r += (0.72 - r) * lift; g += (0.98 - g) * lift; b += (1.0 - b) * lift;
            if (warm > 0f) {
                // 参考 circuitRims 的暖白 #FFF0AE，沿部分棱线缓慢流动。
                double wm = Math.min(1.0, warm * 0.80);
                r += (1.0 - r) * wm; g += (0.82 - g) * wm; b += (0.44 - b) * wm;
                edgeA += 0.20 * warm;
            }
            alpha = edgeA;
        }

        if (c.recharge) {
            double wm = waveBand(c, ly);
            double add = waveAdd(c, ly) * (kind == KIND_FILL ? 0.22 : 0.72);
            alpha += add;
            // 扫描带是奶金色，与青蓝壳面形成参考特效里的冷暖对比。
            r += (1.0 - r) * wm; g += (0.93 - g) * wm; b += (0.70 - b) * wm;
        }

        if (c.style == 2) {
            r *= .38;
            g = kind == KIND_FILL ? .42 + lift : .92;
            b = kind == KIND_FILL ? .91 : .82 + lift;
        } else if (c.style == 4) {
            r = .35 + .38 * fres;
            g = kind == KIND_FILL ? .4 + lift : .9;
            b = 1;
        } else if (c.style == 1 && kind != KIND_FILL) {
            r = 1; g = .60 + lift; b = .16 + lift;
        }
        if (c.hitAdd > 1e-4) {
            alpha += c.hitAdd * (kind == KIND_FILL ? 0.62 : 1.0);
            double hm = c.hitWarm;
            r += (c.hitR - r) * hm;
            g += (c.hitG - g) * hm;
            b += (c.hitB - b) * hm;
        }

        c.r = (float) net.minecraft.util.Mth.clamp(r, 0.0, 1.0);
        c.g = (float) net.minecraft.util.Mth.clamp(g, 0.0, 1.0);
        c.b = (float) net.minecraft.util.Mth.clamp(b, 0.0, 1.0);
        c.a = (float) net.minecraft.util.Mth.clamp(alpha * c.fade * nearFade(c.dist), 0.0, 1.0);
    }

    private static void addBall(Floats list, Ctx c, float wx, float wy, float wz, float r, float g, float b, float a) {
        list.add7((float) (c.px + wx * c.radius - CAM_X), (float) (c.py + wy * c.radius - CAM_Y), (float) (c.pz + wz * c.radius - CAM_Z),
                r, g, b, a);
    }

    // ------------------------------------------------------------------ 面片

    private static final float[] MID_W = new float[18], COR_W = new float[18];
    private static final float[] MID_C = new float[24], COR_C = new float[24];
    private static final float[] W1 = new float[3], W2 = new float[3], W3 = new float[3];

    private static float norm3(float x, float y, float z) {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        return len < 1e-8f ? 0f : 1f / len;
    }

    private static void addFaces(Ctx c) {
        for (ShieldGeometry.Face f : GEO.faces) {
            int k = f.sides;
            float nx = f.normal[0], ny = f.normal[1], nz = f.normal[2];
            rotate(c, nx, ny, nz, W1);
            float wcx = W1[0], wcy = W1[1], wcz = W1[2];
            shade(c, nx, ny, nz, wcx, wcy, wcz, KIND_FILL, 0f);
            float cr = c.r, cg = c.g, cb = c.b, ca = c.a;

            for (int i = 0; i < k; i++) {
                float lx = f.corners[i * 3], ly = f.corners[i * 3 + 1], lz = f.corners[i * 3 + 2];
                rotate(c, lx, ly, lz, W2);
                float wx = W2[0], wy = W2[1], wz = W2[2];
                COR_W[i * 3] = wx; COR_W[i * 3 + 1] = wy; COR_W[i * 3 + 2] = wz;
                shade(c, lx, ly, lz, wx, wy, wz, KIND_FILL, 0f);
                COR_C[i * 4] = c.r; COR_C[i * 4 + 1] = c.g; COR_C[i * 4 + 2] = c.b; COR_C[i * 4 + 3] = c.a;

                float lm = norm3(nx + lx, ny + ly, nz + lz);
                float mlx = (nx + lx) * lm, mly = (ny + ly) * lm, mlz = (nz + lz) * lm;
                float wm = norm3(wcx + wx, wcy + wy, wcz + wz);
                float wmx = (wcx + wx) * wm, wmy = (wcy + wy) * wm, wmz = (wcz + wz) * wm;
                MID_W[i * 3] = wmx; MID_W[i * 3 + 1] = wmy; MID_W[i * 3 + 2] = wmz;
                shade(c, mlx, mly, mlz, wmx, wmy, wmz, KIND_FILL, 0f);
                MID_C[i * 4] = c.r; MID_C[i * 4 + 1] = c.g; MID_C[i * 4 + 2] = c.b; MID_C[i * 4 + 3] = c.a;
            }

            for (int i = 0; i < k; i++) {
                int j = (i + 1) % k;
                addBall(TRIS, c, wcx, wcy, wcz, cr, cg, cb, ca);
                addBall(TRIS, c, MID_W[i * 3], MID_W[i * 3 + 1], MID_W[i * 3 + 2], MID_C[i * 4], MID_C[i * 4 + 1], MID_C[i * 4 + 2], MID_C[i * 4 + 3]);
                addBall(TRIS, c, MID_W[j * 3], MID_W[j * 3 + 1], MID_W[j * 3 + 2], MID_C[j * 4], MID_C[j * 4 + 1], MID_C[j * 4 + 2], MID_C[j * 4 + 3]);
                addBall(QUADS, c, MID_W[i * 3], MID_W[i * 3 + 1], MID_W[i * 3 + 2], MID_C[i * 4], MID_C[i * 4 + 1], MID_C[i * 4 + 2], MID_C[i * 4 + 3]);
                addBall(QUADS, c, COR_W[i * 3], COR_W[i * 3 + 1], COR_W[i * 3 + 2], COR_C[i * 4], COR_C[i * 4 + 1], COR_C[i * 4 + 2], COR_C[i * 4 + 3]);
                addBall(QUADS, c, COR_W[j * 3], COR_W[j * 3 + 1], COR_W[j * 3 + 2], COR_C[j * 4], COR_C[j * 4 + 1], COR_C[j * 4 + 2], COR_C[j * 4 + 3]);
                addBall(QUADS, c, MID_W[j * 3], MID_W[j * 3 + 1], MID_W[j * 3 + 2], MID_C[j * 4], MID_C[j * 4 + 1], MID_C[j * 4 + 2], MID_C[j * 4 + 3]);
            }
        }
    }

    // ------------------------------------------------------------------ 棱线

    private static final float[] EL0 = new float[3], EL1 = new float[3], EW0 = new float[3], EW1 = new float[3];
    private static final float[] ES0 = new float[3], ES1 = new float[3];

    private static void lerpUnit(float[] a, float[] b, float t, float[] out) {
        float x = a[0] + (b[0] - a[0]) * t, y = a[1] + (b[1] - a[1]) * t, z = a[2] + (b[2] - a[2]) * t;
        float inv = norm3(x, y, z);
        out[0] = x * inv; out[1] = y * inv; out[2] = z * inv;
    }

    private static void addEdges(Ctx c) {
        double pulseT = TAU * c.t / (c.recharge ? 1.4 : 2.2);
        for (ShieldGeometry.Edge e : GEO.edges) {
            rotate(c, e.a[0], e.a[1], e.a[2], W1);
            rotate(c, e.b[0], e.b[1], e.b[2], W2);
            // 约三成棱线带暖色电路描边，像参考特效的 circuitRims 一样沿晶格缓慢明暗。
            float warm = e.seed > 0.60f ? (float) (0.35 + 0.65 * (0.5 + 0.5 * Math.sin(pulseT + e.seed * 43.0))) : 0f;
            for (int s = 0; s < EDGE_SEG; s++) {
                float t0 = s / (float) EDGE_SEG, t1 = (s + 1) / (float) EDGE_SEG;
                lerpUnit(e.a, e.b, t0, EL0);
                lerpUnit(e.a, e.b, t1, EL1);
                lerpUnit(W1, W2, t0, EW0);
                lerpUnit(W1, W2, t1, EW1);
                float ax = (float) (c.px + EW0[0] * c.radius - CAM_X);
                float ay = (float) (c.py + EW0[1] * c.radius - CAM_Y);
                float az = (float) (c.pz + EW0[2] * c.radius - CAM_Z);
                float bx = (float) (c.px + EW1[0] * c.radius - CAM_X);
                float by = (float) (c.py + EW1[1] * c.radius - CAM_Y);
                float bz = (float) (c.pz + EW1[2] * c.radius - CAM_Z);
                float tx = bx - ax, ty = by - ay, tz = bz - az;
                float ti = norm3(tx, ty, tz);
                tx *= ti; ty *= ti; tz *= ti;
                float s0x = ty * EW0[2] - tz * EW0[1], s0y = tz * EW0[0] - tx * EW0[2], s0z = tx * EW0[1] - ty * EW0[0];
                float s0i = norm3(s0x, s0y, s0z);
                ES0[0] = s0x * s0i; ES0[1] = s0y * s0i; ES0[2] = s0z * s0i;
                float s1x = ty * EW1[2] - tz * EW1[1], s1y = tz * EW1[0] - tx * EW1[2], s1z = tx * EW1[1] - ty * EW1[0];
                float s1i = norm3(s1x, s1y, s1z);
                ES1[0] = s1x * s1i; ES1[1] = s1y * s1i; ES1[2] = s1z * s1i;

                shade(c, EL0[0], EL0[1], EL0[2], EW0[0], EW0[1], EW0[2], KIND_EDGE, warm);
                float r0 = c.r, g0 = c.g, b0 = c.b, a0 = c.a;
                shade(c, EL1[0], EL1[1], EL1[2], EW1[0], EW1[1], EW1[2], KIND_EDGE, warm);
                float r1 = c.r, g1 = c.g, b1 = c.b, a1 = c.a;
                if (a0 < 0.004f && a1 < 0.004f) continue;

                ribbon(ax, ay, az, bx, by, bz, 0.0085f, r0, g0, b0, a0, r1, g1, b1, a1);
                ribbon(ax, ay, az, bx, by, bz, 0.026f, r0, g0, b0, a0 * 0.26f, r1, g1, b1, a1 * 0.26f);
            }
        }
    }

    private static void ribbon(float ax, float ay, float az, float bx, float by, float bz, float width,
                               float r0, float g0, float b0, float a0, float r1, float g1, float b1, float a1) {
        float w0x = ES0[0] * width, w0y = ES0[1] * width, w0z = ES0[2] * width;
        float w1x = ES1[0] * width, w1y = ES1[1] * width, w1z = ES1[2] * width;
        QUADS.add7(ax - w0x, ay - w0y, az - w0z, r0, g0, b0, a0);
        QUADS.add7(ax + w0x, ay + w0y, az + w0z, r0, g0, b0, a0);
        QUADS.add7(bx + w1x, by + w1y, bz + w1z, r1, g1, b1, a1);
        QUADS.add7(bx - w1x, by - w1y, bz - w1z, r1, g1, b1, a1);
    }

    // ------------------------------------------------------------------ 节点与光晕

    private static void addNodes(Ctx c) {
        double act = c.recharge ? 0.90 + 0.10 * Math.sin(TAU * c.t / 1.1) : 0.80 + 0.20 * Math.sin(TAU * c.t / 2.8);
        for (ShieldGeometry.Node nd : GEO.nodes) {
            float[] p = nd.p;
            rotate(c, p[0], p[1], p[2], W3);
            double fres = fresnel(c, W3[0], W3[1], W3[2]);
            hitBoost(c, W3[0], W3[1], W3[2]);
            double tw = 0.55 + 0.45 * Math.sin(TAU * c.t / (1.7 + nd.seed * 0.9) + nd.seed * 37.0);
            double baseA = (0.26 + 0.60 * fres) * act * tw;
            if (c.recharge) baseA += waveAdd(c, p[1]) * 0.42;
            double alpha = Math.min(1.0, (baseA + c.hitAdd * 1.25) * c.fade * nearFade(c.dist));
            if (alpha < 0.02) continue;
            // 参考 carbonNodes 的奶白到橙金渐变：约七成节点取暖色，其余保持青白。
            float r, g, b;
            boolean warmNode = nd.seed >= 0.22f;
            if (warmNode) {
                double mix = 0.40 + 0.45 * (0.5 + 0.5 * Math.sin(TAU * c.t / (2.0 + nd.seed * 1.6) + nd.seed * 19.0));
                if (c.recharge) mix = Math.min(1.0, mix + 0.25);
                r = 1.0f;
                g = (float) (0.98 - 0.40 * mix);
                b = (float) (0.80 - 0.70 * mix);
            } else {
                r = 0.62f; g = 0.94f; b = 1.0f;
            }
            if (c.hitWarm > 1e-3) {
                double hm = c.hitWarm;
                r += (float) ((c.hitR - r) * hm);
                g += (float) ((c.hitG - g) * hm);
                b += (float) ((c.hitB - b) * hm);
            }
            double wx = c.px + W3[0] * c.radius, wy = c.py + W3[1] * c.radius, wz = c.pz + W3[2] * c.radius;
            float half = (float) ((c.recharge ? 0.060 : 0.068) * (0.75 + 0.5 * nd.seed));
            addSprite(wx, wy, wz, half, half, r, g, b, (float) alpha, false);
        }
    }

    /** 参考 cellLight：约 14 个大而柔的光晕，在蓝与橙之间缓慢偏色。 */
    private static void addCellLights(Ctx c) {
        // 第一人称时相机在球内，大尺寸柔光贴近镜头会铺满屏幕，故只从球外绘制。
        if (c.inside) return;
        double act = c.recharge ? 0.95 + 0.15 * Math.sin(TAU * c.t / 1.1) : 0.82 + 0.18 * Math.sin(TAU * c.t / 2.8);
        for (int i = 0; i < GEO.nodes.length; i += 6) {
            ShieldGeometry.Node nd = GEO.nodes[i];
            float[] p = nd.p;
            rotate(c, p[0], p[1], p[2], W3);
            double fres = fresnel(c, W3[0], W3[1], W3[2]);
            double pulse = 0.5 + 0.5 * Math.sin(TAU * c.t / (3.1 + nd.seed * 1.8) + nd.seed * 23.0);
            double mix = 0.22 + 0.56 * pulse;
            if (c.recharge) mix = Math.min(1.0, mix + 0.18);
            float r = (float) (0.06 + (1.0 - 0.06) * mix);
            float g = (float) (0.50 + (0.62 - 0.50) * mix);
            float b = (float) (1.0 + (0.16 - 1.0) * mix);
            double a = (0.055 + 0.070 * (1.0 - pulse)) * act * (0.55 + 0.45 * fres);
            double wx = c.px + W3[0] * c.radius * 0.97, wy = c.py + W3[1] * c.radius * 0.97, wz = c.pz + W3[2] * c.radius * 0.97;
            float half = (float) (c.radius * (0.26 + 0.05 * pulse));
            addSprite(wx, wy, wz, half, half, r, g, b, (float) (a * c.fade), false);
        }
    }

    // ------------------------------------------------------------------ 尘埃与光环

    private static void addIdleDust(Ctx c) {
        int count = 26;
        double act = 0.80 + 0.20 * Math.sin(TAU * c.t / 2.8);
        for (int i = 0; i < count; i++) {
            float h1 = ShieldGeometry.hash(i, 201), h2 = ShieldGeometry.hash(i, 202);
            float h3 = ShieldGeometry.hash(i, 203), h4 = ShieldGeometry.hash(i, 204);
            double life = 2.6 + 1.8 * h1;
            double ph = fract(c.t / life + h2);
            double theta = TAU * h3 + c.t * (0.12 + 0.10 * h4);
            double y = -0.9 + 1.8 * h4;
            double ring = Math.sqrt(Math.max(0.0, 1.0 - y * y));
            double rr = c.radius * (0.84 + 0.24 * ph);
            float lx = (float) (Math.cos(theta) * ring * rr);
            float ly = (float) (y * rr + (ph - 0.5) * 0.32);
            float lz = (float) (Math.sin(theta) * ring * rr);
            toWorld(c, lx, ly, lz, DUST_W);
            double wx = c.px + DUST_W[0];
            double wy = c.py + DUST_W[1];
            double wz = c.pz + DUST_W[2];
            double a = Math.pow(Math.sin(Math.PI * ph), 1.4) * 0.48 * act * c.fade;
            float half = (float) (0.022 + 0.024 * h1);
            boolean gold = h4 > 0.70f;
            float r = gold ? 1.0f : 0.475f, g = gold ? 0.81f : 0.96f, b = gold ? 0.46f : 1.0f;
            addSprite(wx, wy, wz, half, half, r, g, b, (float) a, (i & 3) == 0);
        }
    }

    private static void addRechargeDust(Ctx c) {
        int count = 38;
        double life = 0.9;
        for (int i = 0; i < count; i++) {
            double ph = fract(c.t / life + (double) i / count);
            float h1 = ShieldGeometry.hash(i, 301), h2 = ShieldGeometry.hash(i, 302), h3 = ShieldGeometry.hash(i, 303);
            double cosP = 2.0 * h1 - 1.0;
            double sinP = Math.sqrt(Math.max(0.0, 1.0 - cosP * cosP));
            double th = TAU * h2 + c.t * 1.1 + ph * 2.2;
            double dx = sinP * Math.cos(th), dy = cosP, dz = sinP * Math.sin(th);
            double rad = c.radius * (1.55 - Math.pow(ph, 0.82) * 1.47);
            toWorld(c, (float) (dx * rad), (float) (dy * rad), (float) (dz * rad), DUST_W);
            double wx = c.px + DUST_W[0];
            double wy = c.py + DUST_W[1];
            double wz = c.pz + DUST_W[2];
            double fadeIn = Math.min(1.0, ph / 0.12);
            double a = fadeIn * Math.pow(1.0 - ph, 0.7) * 1.0 * c.fade;
            float half = (float) (0.072 * (1.0 - 0.42 * ph));
            boolean gold = h3 > 0.50;
            float r = gold ? 1.0f : 0.48f, g = gold ? 0.82f : 0.96f, b = gold ? 0.48f : 1.0f;
            addSprite(wx, wy, wz, half, half, r, g, b, (float) a, (i & 3) == 1);
        }
    }

    private static final Ctx RING_FRAME = new Ctx();
    private static final Quaternionf RING_ROT = new Quaternionf();

    // Local X and Z set tilt. Y then turns that tilted plane around the body axis.
    private static void addGroundGlow(Ctx c, double strength) {
        double pulse = c.recharge ? 1.5 : .88 + .12 * Math.sin(TAU * c.t / 2.8);
        float a = (float)(strength * pulse * c.fade);
        if (a <= .004f) return;
        Ctx ring = RING_FRAME;
        RING_ROT.identity()
                .rotateY((float)Math.toRadians(ClientConfig.RING_Y.get()))
                .rotateZ((float)Math.toRadians(ClientConfig.RING_Z.get()))
                .rotateX((float)Math.toRadians(ClientConfig.RING_X.get()));
        TMP.set(1,0,0).rotate(RING_ROT);
        toWorld(c, TMP.x, TMP.y, TMP.z, DUST_W);
        ring.exX = DUST_W[0]; ring.exY = DUST_W[1]; ring.exZ = DUST_W[2];
        TMP.set(0,0,1).rotate(RING_ROT);
        toWorld(c, TMP.x, TMP.y, TMP.z, DUST_W);
        ring.ezX = DUST_W[0]; ring.ezY = DUST_W[1]; ring.ezZ = DUST_W[2];

        // Keep a crouching player's ring just above the floor. In flight it follows the feet.
        double feet = c.upY > .99 ? Math.min(.95, Math.max(0, c.centerHeight - .02)) : .95;
        double h = ClientConfig.RING_HEIGHT.get() - feet;
        double x = c.px + c.upX*h, y = c.py + c.upY*h, z = c.pz + c.upZ*h;
        double r = ClientConfig.RING_SCALE.get();
        // Uniform alpha per band, as in the original ground reflection. Offset the
        // layers along the tilted plane's normal, independent of the shell radius.
        TMP.set(0,1,0).rotate(RING_ROT);
        toWorld(c,TMP.x,TMP.y,TMP.z,DUST_W);
        double dx = DUST_W[0]*.002, dy = DUST_W[1]*.002, dz = DUST_W[2]*.002;
        addRing(ring,x,y,z,r*.52,r*.52,.16f,.62f,1,a*.10f,36);
        addRing(ring,x+dx,y+dy,z+dz,r*.82,r*.34,.22f,.76f,1,a*.085f,40);
        addRing(ring,x+2*dx,y+2*dy,z+2*dz,r*1.02,r*.055,.42f,.92f,1,a*.20f,44);
        addRing(ring,x+3*dx,y+3*dy,z+3*dz,r*.72,r*.035,1,.70f,.30f,a*.12f,40);
    }

    // ------------------------------------------------------------------ 受击粒子与碎片

    private static void addHitSprites(Ctx c) {
        for (int hi = 0; hi < c.hitCount; hi++) {
            double ht = c.hAge[hi];
            if (ht < 0 || ht >= ShieldFxClient.HIT_SECONDS) continue;
            float dx = c.hx[hi], dy = c.hy[hi], dz = c.hz[hi];
            double power = c.hPower[hi];
            boolean vertical = dy < -0.9f && Math.abs(dx) < 0.05f && Math.abs(dz) < 0.05f;
            double ix, iy, iz;
            if (vertical) {
                // 核心落在脚一侧，站立时约在脚面上方，躺平或滑翔时跟着身体转。
                double off = c.radius * 0.395;
                ix = c.px - c.upX * off;
                iy = c.py - c.upY * off;
                iz = c.pz - c.upZ * off;
            } else {
                ix = c.px + dx * c.radius * 0.97;
                iy = c.py + dy * c.radius * 0.97;
                iz = c.pz + dz * c.radius * 0.97;
            }
            // 第一人称时镜头贴着球面，核心光团按比例缩小，避免铺满视野。
            float sp = c.inside ? 0.38f : 1f;

            // 冲击核心：暖白光团，参考 impactCore 的 #FFFCE6 到 #65EEFF。
            if (ht < 0.34) {
                double k = 1.0 - ht / 0.34;
                double half = (0.62 + 0.52 * power) * (0.72 + 0.28 * k) * sp;
                addSprite(ix, iy, iz, (float) half, (float) half, 1.0f, 0.98f, 0.86f, (float) Math.min(1.0, power * Math.pow(k, 1.2) * 1.3), false);
            }
            // 橙色外晕
            if (ht < 0.52) {
                double k = 1.0 - ht / 0.52;
                double half = (0.95 + 0.65 * power) * (0.8 + 0.35 * (1.0 - k)) * sp;
                addSprite(ix, iy, iz, (float) half, (float) half, 1.0f, 0.62f, 0.20f, (float) Math.min(0.85, power * 0.52 * Math.pow(k, 1.6)), false);
            }

            float ux = Math.abs(dy) < 0.9f ? 0f : 1f, uy = Math.abs(dy) < 0.9f ? 1f : 0f, uz = 0f;
            float t1x = uy * dz - uz * dy, t1y = uz * dx - ux * dz, t1z = ux * dy - uy * dx;
            float t1i = norm3(t1x, t1y, t1z);
            t1x *= t1i; t1y *= t1i; t1z *= t1i;
            float t2x = dy * t1z - dz * t1y, t2y = dz * t1x - dx * t1z, t2z = dx * t1y - dy * t1x;

            // 飞散碎片：参考 impactShards，从青白迅速转成暖金。
            for (int i = 0; i < 12; i++) {
                double delay = 0.03 * ShieldGeometry.hash(i, 411);
                double life = 0.42 + 0.26 * ShieldGeometry.hash(i, 412);
                double u = ht - delay;
                if (u < 0 || u > life) continue;
                double wx, wy, wz;
                if (vertical) {
                    double ang0 = ShieldGeometry.hash(i, 413) * TAU;
                    double dirX = Math.cos(ang0), dirZ = Math.sin(ang0);
                    double speed = 1.2 + 1.8 * ShieldGeometry.hash(i, 415);
                    double lift = 1.4 + 1.5 * ShieldGeometry.hash(i, 414);
                    double radial = c.radius * 0.35 + speed * u;
                    double base = c.radius * 0.50;
                    double rdx = c.exX * dirX + c.ezX * dirZ;
                    double rdy = c.exY * dirX + c.ezY * dirZ;
                    double rdz = c.exZ * dirX + c.ezZ * dirZ;
                    wx = c.px - c.upX * base + rdx * radial + c.upX * (lift * u);
                    wy = c.py - c.upY * base + rdy * radial + c.upY * (lift * u) - 1.3 * u * u;
                    wz = c.pz - c.upZ * base + rdz * radial + c.upZ * (lift * u);
                } else {
                    double a = ShieldGeometry.hash(i, 413) * 1.5 - 0.75, b2 = ShieldGeometry.hash(i, 414) * 1.5 - 0.75;
                    double inv = 1.0 / Math.sqrt(1.0 + a * a + b2 * b2);
                    double sx = (dx + t1x * a + t2x * b2) * inv, sy = (dy + t1y * a + t2y * b2) * inv, sz = (dz + t1z * a + t2z * b2) * inv;
                    double speed = 2.0 + 2.3 * ShieldGeometry.hash(i, 415);
                    double vx = sx * speed + dx * 0.8, vy = sy * speed + dy * 0.8, vz = sz * speed + dz * 0.8;
                    wx = c.px + sx * c.radius * 0.98 + vx * u;
                    wy = c.py + sy * c.radius * 0.98 + vy * u - 1.3 * u * u;
                    wz = c.pz + sz * c.radius * 0.98 + vz * u;
                }
                double left = 1.0 - u / life;
                float alpha = (float) Math.min(1.0, power * Math.pow(left, 1.1) * 1.15);
                float hw = (float) ((0.062 + 0.045 * ShieldGeometry.hash(i, 416)) * (1.0 - 0.35 * u / life));
                float hh = hw * (0.20f + 0.12f * ShieldGeometry.hash(i, 417));
                float ang = (float) (ShieldGeometry.hash(i, 418) * TAU + u * 7.0);
                double gold = Math.min(1.0, u / 0.14 + ShieldGeometry.hash(i, 419) * 0.35);
                float r = (float) (0.80 + 0.20 * gold), g = (float) (0.97 - 0.25 * gold), b = (float) (1.0 - 0.80 * gold);
                particle(SHARDS,(i & 1) == 0 ? Motif.FLAKE : Motif.CRYSTAL,
                        wx,wy,wz,hw,hh*2.6f,ang,r,g,b,alpha);
            }

            // 冲击尘：参考 shockDust 的白青到青蓝，混入暖金。
            int count = 26;
            for (int i = 0; i < count; i++) {
                double delay = 0.05 * ShieldGeometry.hash(i, 401);
                double life = 0.34 + 0.32 * ShieldGeometry.hash(i, 402);
                double u = ht - delay;
                if (u < 0 || u > life) continue;
                double wx, wy, wz;
                if (vertical) {
                    double ang0 = ShieldGeometry.hash(i, 403) * TAU;
                    double dirX = Math.cos(ang0), dirZ = Math.sin(ang0);
                    double speed = 0.8 + 1.8 * ShieldGeometry.hash(i, 405);
                    double lift = 1.0 + 2.0 * ShieldGeometry.hash(i, 406);
                    double radial = c.radius * 0.3 + speed * u;
                    double base = c.radius * 0.541;
                    double rdx = c.exX * dirX + c.ezX * dirZ;
                    double rdy = c.exY * dirX + c.ezY * dirZ;
                    double rdz = c.exZ * dirX + c.ezZ * dirZ;
                    wx = c.px - c.upX * base + rdx * radial + c.upX * (lift * u);
                    wy = c.py - c.upY * base + rdy * radial + c.upY * (lift * u) - 2.1 * u * u;
                    wz = c.pz - c.upZ * base + rdz * radial + c.upZ * (lift * u);
                } else {
                    double a = ShieldGeometry.hash(i, 403) * 1.6 - 0.8, b2 = ShieldGeometry.hash(i, 404) * 1.6 - 0.8;
                    double inv = 1.0 / Math.sqrt(1.0 + a * a + b2 * b2);
                    double sx = (dx + t1x * a + t2x * b2) * inv, sy = (dy + t1y * a + t2y * b2) * inv, sz = (dz + t1z * a + t2z * b2) * inv;
                    double speed = 1.0 + 2.4 * ShieldGeometry.hash(i, 405);
                    double jx = (ShieldGeometry.hash(i, 406) - 0.5) * 1.6, jy = (ShieldGeometry.hash(i, 407) - 0.5) * 1.6;
                    double vx = sx * speed + t1x * jx + t2x * jy;
                    double vy = sy * speed + t1y * jx + t2y * jy;
                    double vz = sz * speed + t1z * jx + t2z * jy;
                    wx = c.px + sx * c.radius + vx * u;
                    wy = c.py + sy * c.radius + vy * u - 2.1 * u * u;
                    wz = c.pz + sz * c.radius + vz * u;
                }
                double left = 1.0 - u / life;
                float alpha = (float) Math.min(1.0, power * Math.pow(left, 1.3) * 1.05);
                float half = (float) ((0.036 + 0.030 * ShieldGeometry.hash(i, 408)) * (1.0 - 0.35 * u / life));
                double warmMix = Math.min(1.0, 1.0 - u / life * 0.9);
                float r = (float) (0.55 + 0.45 * warmMix), g = (float) (0.90 - 0.06 * warmMix), b = (float) (1.0 - 0.52 * warmMix);
                addSprite(wx, wy, wz, half, half, r, g, b, alpha, (i & 1) == 0);
            }
        }
    }

    // ------------------------------------------------------------------ 消失

    private static final float[] BR_WC = new float[3], BR_CORNERS = new float[18];

    private static void rotatePose(float cosY, float sinY, float cosX, float sinX, float cosZ, float sinZ,
                                   float exX, float exY, float exZ, float upX, float upY, float upZ,
                                   float ezX, float ezY, float ezZ, float lx, float ly, float lz, float[] out) {
        float x1 = lx * cosY + lz * sinY;
        float z1 = -lx * sinY + lz * cosY;
        float y2 = ly * cosX - z1 * sinX;
        float z2 = ly * sinX + z1 * cosX;
        float dx = x1 * cosZ - y2 * sinZ;
        float dy = x1 * sinZ + y2 * cosZ;
        out[0] = dx * exX + dy * upX + z2 * ezX;
        out[1] = dx * exY + dy * upY + z2 * ezY;
        out[2] = dx * exZ + dy * upZ + z2 * ezZ;
    }

    private static void drawBreak(ShieldFxClient.Instance inst, double px, double py, double pz, float height, double now) {
        double bt = (now - inst.breakStart) / 20.0;
        if (bt < 0 || bt > ShieldFxClient.BREAK_SECONDS) return;
        double cx = px, cy = py + height * CENTRE_HEIGHT, cz = pz;
        float cosY = (float) Math.cos(1.15), sinY = (float) Math.sin(1.15);
        float cosX = (float) Math.cos(0.42), sinX = (float) Math.sin(0.42);
        float cosZ = (float) Math.cos(0.24), sinZ = (float) Math.sin(0.24);
        double bdx = CAM_X - cx, bdy = CAM_Y - cy, bdz = CAM_Z - cz;
        boolean inside = bdx * bdx + bdy * bdy + bdz * bdz < baseRadius() * baseRadius();
        float sp = inside ? 0.40f : 1f;

        // 光环随碎裂淡出，方向沿用碎裂瞬间记录的身体坐标系。
        Ctx g = CTX;
        g.px = cx; g.py = cy; g.pz = cz;
        g.radius = baseRadius();
        g.centerHeight = height * CENTRE_HEIGHT;
        g.t = 0;
        g.fade = 1.0;
        g.recharge = false;
        g.exX = inst.exX; g.exY = inst.exY; g.exZ = inst.exZ;
        g.upX = inst.upX; g.upY = inst.upY; g.upZ = inst.upZ;
        g.ezX = inst.ezX; g.ezY = inst.ezY; g.ezZ = inst.ezZ;
        layerOpacity = g.ground;
        if (bt < 0.55 && g.ground > 0) addGroundGlow(g, 1.0 - bt / 0.55);
        layerOpacity = g.effects;
        if (g.effects <= 0) return;

        // 碎片：每个五边形或六边形面片按各自的延迟脱离，先呈青白再转暖金，受重力下坠。
        for (ShieldGeometry.Face f : GEO.faces) {
            int k = f.sides;
            double d0 = 0.005 + 0.075 * f.s1;
            double u = bt - d0;
            rotatePose(cosY, sinY, cosX, sinX, cosZ, sinZ,
                    inst.exX, inst.exY, inst.exZ, inst.upX, inst.upY, inst.upZ, inst.ezX, inst.ezY, inst.ezZ,
                    f.normal[0], f.normal[1], f.normal[2], BR_WC);
            for (int i = 0; i < k; i++) {
                rotatePose(cosY, sinY, cosX, sinX, cosZ, sinZ,
                        inst.exX, inst.exY, inst.exZ, inst.upX, inst.upY, inst.upZ, inst.ezX, inst.ezY, inst.ezZ,
                        f.corners[i * 3], f.corners[i * 3 + 1], f.corners[i * 3 + 2], W1);
                BR_CORNERS[i * 3] = W1[0];
                BR_CORNERS[i * 3 + 1] = W1[1];
                BR_CORNERS[i * 3 + 2] = W1[2];
            }
            if (u < 0) {
                double scale = baseRadius() * (1.0 + 0.10 * Math.min(1.0, bt / 0.10));
                float a = (float) (0.72 + 0.14 * Math.min(1.0, bt / 0.08));
                addShard(cx, cy, cz, BR_WC, BR_CORNERS, k, scale, 0, 0, 0, 0.72f, 0.95f, 1.0f, a, a * 0.62f);
                continue;
            }
            double life = 0.75 + 0.25 * f.s2;
            if (u > life) continue;
            double speed = 0.8 + 1.8 * f.s2;
            double vx = BR_WC[0] * speed + inst.breakDx * 0.7;
            double vy = BR_WC[1] * speed + inst.breakDy * 0.7;
            double vz = BR_WC[2] * speed + inst.breakDz * 0.7;
            double ox = vx * u, oy = vy * u - 1.55 * u * u, oz = vz * u;
            double scale = baseRadius() * (1.0 + 0.10 * Math.min(1.0, u / 0.12)) * (1.0 - 0.30 * Math.min(1.0, u / life));
            double warm = Math.min(1.0, u / 0.20);
            float r = (float) (0.55 + 0.45 * warm), g2 = (float) (0.95 - 0.27 * warm), b = (float) (1.0 - 0.80 * warm);
            double fade = Math.pow(1.0 - u / life, 1.1);
            addShard(cx, cy, cz, BR_WC, BR_CORNERS, k, scale, ox, oy, oz, r, g2, b, (float) (0.82 * fade), (float) (0.50 * fade));
            if (f.s3 > 0.55 && u < 0.45) {
                double s = 1.0 - u / 0.45;
                addSprite(cx + BR_WC[0] * (scale + 0.05) + ox, cy + BR_WC[1] * (scale + 0.05) + oy, cz + BR_WC[2] * (scale + 0.05) + oz,
                        (float) (0.11 * s + 0.03), (float) (0.11 * s + 0.03), r, g2, b, (float) (0.7 * s), false);
            }
        }

        // 冲击环：青蓝主环加一圈稍晚的暖金细环，环面垂直于身体上方向（参考 shockFront #13BFFF 到 #BDFFFF）。
        if (bt < 0.80) {
            double k = 1.0 - bt / 0.80;
            addRing(g, cx - inst.upX * 0.18, cy - inst.upY * 0.18, cz - inst.upZ * 0.18,
                    baseRadius() * 0.80 + 3.3 * bt, 0.06 + 0.17 * bt, 0.45f, 0.92f, 1.0f, (float) (Math.pow(k, 1.6) * 0.75), 44);
        }
        if (bt > 0.06 && bt < 0.70) {
            double b2 = bt - 0.06;
            double k = 1.0 - b2 / 0.64;
            addRing(g, cx - inst.upX * 0.17, cy - inst.upY * 0.17, cz - inst.upZ * 0.17,
                    baseRadius() * 0.72 + 2.9 * b2, 0.035 + 0.07 * b2, 1.0f, 0.72f, 0.32f, (float) (Math.pow(k, 1.7) * 0.55), 40);
        }
        // 中心闪光：暖白主闪加橙色外晕
        if (bt < 0.34) {
            double k = 1.0 - bt / 0.34;
            float half = (float) (0.85 + 1.3 * bt) * sp;
            addSprite(cx, cy, cz, half, half, 0.88f, 0.97f, 1.0f, (float) (Math.pow(k, 1.5) * 0.78), false);
        }
        if (bt < 0.50) {
            double k = 1.0 - bt / 0.50;
            float half = (float) (1.2 + 1.8 * bt) * sp;
            addSprite(cx, cy, cz, half, half, 1.0f, 0.62f, 0.22f, (float) (Math.pow(k, 1.8) * 0.50), false);
        }
        // 迸射的火花：青蓝与暖金各半，分布在身体坐标系里
        int count = 46;
        for (int i = 0; i < count; i++) {
            double delay = 0.05 * ShieldGeometry.hash(i, 501);
            double life = 0.5 + 0.55 * ShieldGeometry.hash(i, 502);
            double u = bt - delay;
            if (u < 0 || u > life) continue;
            double cosP = 2.0 * ShieldGeometry.hash(i, 503) - 1.0;
            double sinP = Math.sqrt(Math.max(0.0, 1.0 - cosP * cosP));
            double th = TAU * ShieldGeometry.hash(i, 504);
            double lx = sinP * Math.cos(th), ly = cosP, lz = sinP * Math.sin(th);
            double dx = lx * inst.exX + ly * inst.upX + lz * inst.ezX;
            double dy = lx * inst.exY + ly * inst.upY + lz * inst.ezY;
            double dz = lx * inst.exZ + ly * inst.upZ + lz * inst.ezZ;
            double speed = 1.1 + 2.7 * ShieldGeometry.hash(i, 505);
            double bias = Math.max(0.0, dx * inst.breakDx + dy * inst.breakDy + dz * inst.breakDz) * 0.8;
            double vx = dx * (speed + bias) + inst.breakDx * 0.5;
            double vy = dy * (speed + bias) + inst.breakDy * 0.5;
            double vz = dz * (speed + bias) + inst.breakDz * 0.5;
            double wx = cx + dx * baseRadius() * 0.95 + vx * u;
            double wy = cy + dy * baseRadius() * 0.95 + vy * u - 1.5 * u * u;
            double wz = cz + dz * baseRadius() * 0.95 + vz * u;
            double left = 1.0 - u / life;
            float alpha = (float) (Math.pow(left, 1.3) * 0.95);
            float half = (float) ((0.042 + 0.045 * ShieldGeometry.hash(i, 506)) * (1.0 - 0.3 * u / life));
            float hue = ShieldGeometry.hash(i, 507);
            float r = 0.50f + 0.50f * hue, g2 = 0.92f - 0.08f * hue, b = 1.0f - 0.52f * hue;
            addSprite(wx, wy, wz, half, half, r, g2, b, alpha, (i & 1) == 0);
        }
        // 消散粒子：参考 dissolveBits，青蓝到暖金，从壳面沿身体上方向缓缓飘散。
        int bits = 72;
        for (int i = 0; i < bits; i++) {
            double delay = 0.06 * ShieldGeometry.hash(i, 511);
            double life = 0.75 + 0.45 * ShieldGeometry.hash(i, 512);
            double u = bt - delay;
            if (u < 0 || u > life) continue;
            double cosP = 2.0 * ShieldGeometry.hash(i, 513) - 1.0;
            double sinP = Math.sqrt(Math.max(0.0, 1.0 - cosP * cosP));
            double th = TAU * ShieldGeometry.hash(i, 514);
            double lx = sinP * Math.cos(th), ly = cosP, lz = sinP * Math.sin(th);
            double dx = lx * inst.exX + ly * inst.upX + lz * inst.ezX;
            double dy = lx * inst.exY + ly * inst.upY + lz * inst.ezY;
            double dz = lx * inst.exZ + ly * inst.upZ + lz * inst.ezZ;
            double out = 0.35 + 0.95 * ShieldGeometry.hash(i, 515);
            double rise = 0.35 + 0.75 * ShieldGeometry.hash(i, 516);
            double swirl = Math.sin(u * 2.4 + ShieldGeometry.hash(i, 517) * 6.0) * 0.16;
            // 局部切向 (-lz, 0, lx) 转到世界坐标
            double tx = -lz * inst.exX + lx * inst.ezX;
            double ty = -lz * inst.exY + lx * inst.ezY;
            double tz = -lz * inst.exZ + lx * inst.ezZ;
            double wx = cx + dx * (baseRadius() * 0.96 + out * u) + swirl * tx + inst.upX * rise * u;
            double wy = cy + dy * (baseRadius() * 0.96 + out * u * 0.5) + swirl * ty + inst.upY * rise * u;
            double wz = cz + dz * (baseRadius() * 0.96 + out * u) + swirl * tz + inst.upZ * rise * u;
            double k = u / life;
            double env = Math.min(1.0, k / 0.15) * Math.pow(1.0 - k, 0.9);
            float alpha = (float) (env * 0.95);
            float half = (float) ((0.040 + 0.026 * ShieldGeometry.hash(i, 518)) * (1.0 - 0.35 * k));
            float pull = ShieldGeometry.hash(i, 519);
            float r = 0.48f + 0.52f * pull, g2 = 0.95f - 0.14f * pull, b = 1.0f - 0.68f * pull;
            addSprite(wx, wy, wz, half, half, r, g2, b, alpha, (i % 3) == 0);
        }
    }

    private static void addShard(double cx, double cy, double cz, float[] wc, float[] corners, int sides, double scale,
                                 double ox, double oy, double oz, float r, float g, float b, float aCentre, float aRim) {
        float ccx = (float) (cx + wc[0] * scale + ox - CAM_X);
        float ccy = (float) (cy + wc[1] * scale + oy - CAM_Y);
        float ccz = (float) (cz + wc[2] * scale + oz - CAM_Z);
        float nf = (float) nearFade(Math.sqrt((double) ccx * ccx + (double) ccy * ccy + (double) ccz * ccz));
        if (nf <= 0.004f) return;
        aCentre *= nf;
        aRim *= nf;
        for (int i = 0; i < sides; i++) {
            int j = (i + 1) % sides;
            FRAGS.add7(ccx, ccy, ccz, r, g, b, aCentre);
            FRAGS.add7((float) (cx + corners[i * 3] * scale + ox - CAM_X), (float) (cy + corners[i * 3 + 1] * scale + oy - CAM_Y),
                    (float) (cz + corners[i * 3 + 2] * scale + oz - CAM_Z), r, g, b, aRim);
            FRAGS.add7((float) (cx + corners[j * 3] * scale + ox - CAM_X), (float) (cy + corners[j * 3 + 1] * scale + oy - CAM_Y),
                    (float) (cz + corners[j * 3 + 2] * scale + oz - CAM_Z), r, g, b, aRim);
        }
    }

    /** 垂直于身体上方向的圆环或圆盘，平面由身体坐标系的右方向与前方向张成。 */
    private static void addRing(Ctx c, double cx, double cy, double cz, double radius, double width,
                                float r, float g, float b, float alpha, int segments) {
        if (alpha <= 0.004f) return;
        double bx = cx - CAM_X, by = cy - CAM_Y, bz = cz - CAM_Z;
        float inner = (float) Math.max(0.0, radius - width), outer = (float) (radius + width);
        if (outer <= 0f) return;
        for (int i = 0; i < segments; i++) {
            double a0 = TAU * i / segments, a1 = TAU * (i + 1) / segments;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            double d0x = c0 * c.exX + s0 * c.ezX, d0y = c0 * c.exY + s0 * c.ezY, d0z = c0 * c.exZ + s0 * c.ezZ;
            double d1x = c1 * c.exX + s1 * c.ezX, d1y = c1 * c.exY + s1 * c.ezY, d1z = c1 * c.exZ + s1 * c.ezZ;
            QUADS.add7((float) (bx + d0x * inner), (float) (by + d0y * inner), (float) (bz + d0z * inner), r, g, b, alpha);
            QUADS.add7((float) (bx + d0x * outer), (float) (by + d0y * outer), (float) (bz + d0z * outer), r, g, b, alpha);
            QUADS.add7((float) (bx + d1x * outer), (float) (by + d1y * outer), (float) (bz + d1z * outer), r, g, b, alpha);
            QUADS.add7((float) (bx + d1x * inner), (float) (by + d1y * inner), (float) (bz + d1z * inner), r, g, b, alpha);
        }
    }

    // ------------------------------------------------------------------ 贴图粒子与碎片四边形

    // The four columns and three rows match shield_particles.png, top to bottom.
    private enum Motif {
        GLOW, STAR, CROSS, DIAMOND,
        CRYSTAL, FLAKE, COMET, BUBBLE,
        SNOW, EMBER, SPARK, CURL
    }

    private static void addSprite(double wx, double wy, double wz, float halfW, float halfH,
                                  float r, float g, float b, float a, boolean spark) {
        particle(SPRITES, spark ? Motif.STAR : Motif.GLOW, wx,wy,wz,halfW,halfH,0,r,g,b,a);
    }

    private static void addCrystal(double wx, double wy, double wz, float halfW, float halfH, float angle,
                                   float r, float g, float b, float a) {
        particle(SHARDS,Motif.CRYSTAL,wx,wy,wz,halfW,halfH,angle,r,g,b,a);
    }

    private static void particle(Floats batch, Motif motif, double wx, double wy, double wz,
                                 float halfW, float halfH, float angle, float r, float g, float b, float a) {
        if (a <= .004f) return;
        float rx = (float)(wx - CAM_X), ry = (float)(wy - CAM_Y), rz = (float)(wz - CAM_Z);
        float fade = (float)(a * nearFade(Math.sqrt(rx*rx + ry*ry + rz*rz)));
        if (fade <= .004f) return;
        int col = motif.ordinal() % 4, row = motif.ordinal() / 4;
        float cos = Mth.cos(angle), sin = Mth.sin(angle);
        for (int k = 0; k < 4; k++) {
            float x = CORNER[k][0] * halfW, y = CORNER[k][1] * halfH;
            TMP.set(x*cos - y*sin, x*sin + y*cos, 0).rotate(CAM_ROT).add(rx,ry,rz);
            float u = (col + (k < 2 ? 0 : 1)) * .25f;
            float v = (row + (k == 1 || k == 2 ? 0 : 1)) / 3f;
            batch.add9(TMP.x,TMP.y,TMP.z,u,v,r,g,b,fade);
        }
    }

    // ------------------------------------------------------------------ 小工具

    /** 贴近相机的几何淡出：第三人称相机在数格外不受影响，第一人称时贴脸的部分让开。 */
    private static double nearFade(double dist) {
        return smooth(0.72, 1.20, dist);
    }

    private static double fract(double x) {
        return x - Math.floor(x);
    }

    private static double smooth(double edge0, double edge1, double x) {
        double t = net.minecraft.util.Mth.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }
}
