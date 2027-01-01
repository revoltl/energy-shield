package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import com.ruivo.energyshield.network.ShieldFxNet;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * 客户端每个实体的护盾特效记录。服务端只发送状态切换、受击和破碎事件，
 * 中间过程全部在这里按游戏刻推测绘制；音效也在收到这些事件时本地播放。
 */
public final class ShieldFxClient {
    static final double HIT_SECONDS = 0.72;
    static final double BREAK_SECONDS = 1.30;

    enum State { NONE, IDLE, RECHARGE }

    record Hit(float dx, float dy, float dz, float power, double start) {}

    static final class Instance {
        final int entityId;
        int style = -1;
        float heat, charge;
        double lastHit = Double.NEGATIVE_INFINITY;
        boolean shattered;

        float visibility(double now) {
            return switch (ClientConfig.DISPLAY_MODE.get()) {
                case ALWAYS -> 1f;
                case HIDDEN -> 0f;
                case ON_HIT -> {
                    if (breaking && shattered) yield 1f;
                    double age = now - lastHit - ClientConfig.HIT_DURATION.get();
                    if (age < 0) yield 1f;
                    int fade = ClientConfig.FADE_DURATION.get();
                    yield fade == 0 ? 0f : (float)Math.max(0, 1 - age / fade);
                }
            };
        }

        boolean moving(double now) {
            return now < until || now - dashAt < 7 || now - burstAt < 14;
        }

        byte move;
        double until, dashAt = Double.NEGATIVE_INFINITY, burstAt = -1000, burstRadius, dischargeUntil;
        net.minecraft.world.phys.Vec3 axis = net.minecraft.world.phys.Vec3.ZERO;
        net.minecraft.world.phys.Vec3 dashAxis = net.minecraft.world.phys.Vec3.ZERO;
        net.minecraft.world.phys.Vec3 burstAxis = net.minecraft.world.phys.Vec3.ZERO;
        net.minecraft.world.phys.Vec3 origin = net.minecraft.world.phys.Vec3.ZERO;
        State state = State.NONE;
        double stateStart;
        boolean breaking;
        double breakStart;
        float breakDx = 0f, breakDy = 0.3f, breakDz = 1f;
        final List<Hit> hits = new ArrayList<>();
        Entity entity;
        double lastX = Double.NaN, lastY, lastZ;
        float lastHeight = 1.8f;
        /** 最近一次计算的身体坐标系：右方向、上方向、前方向，默认站立时与世界坐标一致。 */
        float exX = 1f, exY = 0f, exZ = 0f;
        float upX = 0f, upY = 1f, upZ = 0f;
        float ezX = 0f, ezY = 0f, ezZ = 1f;
        int missingTicks;
        /** 最近一次 STATUS 给出的护盾比例，用于恢复脉冲的音高。 */
        double chargeRatio = 1.0;
        long lastPulseTick = Long.MIN_VALUE;

        Instance(int entityId) {
            this.entityId = entityId;
        }
    }

    static final Map<Integer, Instance> INSTANCES = new LinkedHashMap<>();

    record Burst(int owner, net.minecraft.world.phys.Vec3 center, float radius, double start, boolean electric) {}
    record Arc(int owner, net.minecraft.world.phys.Vec3 start, net.minecraft.world.phys.Vec3 end, double time) {}
    record Frost(float amount, double until) {}
    static final List<Burst> BURSTS = new ArrayList<>();
    static final List<Arc> ARCS = new ArrayList<>();
    static final Map<Integer,Frost> FROST = new LinkedHashMap<>();

    private ShieldFxClient() {}

    static boolean ownFirstPerson(Minecraft mc, int entityId) {
        return mc.player != null && entityId == mc.player.getId() && mc.options.getCameraType().isFirstPerson();
    }

    static boolean hidden(Minecraft mc, int entityId) {
        return ClientConfig.DISPLAY_MODE.get() == ClientConfig.DisplayMode.HIDDEN
                || ownFirstPerson(mc, entityId) && ClientConfig.HIDE_FIRST_PERSON.get();
    }

    static float effectOpacity(Minecraft mc, int entityId) {
        if (hidden(mc, entityId)) return 0f;
        float opacity = (float)(ClientConfig.EFFECT_OPACITY.get() * .01);
        return ownFirstPerson(mc, entityId) ? opacity * (float)(ClientConfig.FIRST_PERSON_EFFECT_OPACITY.get() * .01) : opacity;
    }

    /** 服务端消息已切到客户端主线程，可以直接修改记录。 */
    public static void handle(ShieldFxNet.Msg msg) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        double now = mc.level.getGameTime();
        int id = msg.entityId();
        switch (msg.kind()) {
            case ShieldFxNet.METER -> {
                var inst = INSTANCES.get(id);
                if (inst != null) {
                    inst.heat = msg.x();
                    inst.charge = msg.power();
                }
            }
            case ShieldFxNet.CHILL -> {
                if (msg.power() <= 0) FROST.remove(id);
                else FROST.put(id, new Frost(msg.power(), now + (msg.x() > 0 ? msg.x() : 12)));
            }
            case ShieldFxNet.NOVA, ShieldFxNet.ELECTRIC_NOVA, ShieldFxNet.ARC -> {
                var e = mc.level.getEntity(id);
                if (e == null || hidden(mc,id) || !ClientConfig.SHOW_EFFECTS.get()) return;
                var center = e.getBoundingBox().getCenter();
                if (msg.kind() == ShieldFxNet.ARC) {
                    ARCS.add(new Arc(id, center, center.add(msg.x(),msg.y(),msg.z()), now));
                } else {
                    boolean electric = msg.kind() == ShieldFxNet.ELECTRIC_NOVA;
                    BURSTS.add(new Burst(id, center, msg.power(), now, electric));
                    Instance inst = INSTANCES.get(id);
                    if (electric && inst != null) inst.dischargeUntil = now + 8;
                }
            }
            case ShieldFxNet.SAVE -> {
                Entity wearer = mc.level.getEntity(id);
                if (wearer == null) return;
                if (ClientConfig.SHOW_EFFECTS.get() && !hidden(mc, id))
                    mc.particleEngine.createTrackingEmitter(wearer, net.minecraft.core.particles.ParticleTypes.TOTEM_OF_UNDYING, 30);
                mc.level.playLocalSound(wearer.getX(), wearer.getY(), wearer.getZ(),
                        net.minecraft.sounds.SoundEvents.TOTEM_USE, wearer.getSoundSource(),
                        ClientConfig.SOUND_VOLUME.get().floatValue() / 100f, 1, false);
            }
            case ShieldFxNet.COLLISION -> {
                Entity wearer = mc.level.getEntity(id);
                if (wearer == null || !ClientConfig.SHOW_EFFECTS.get() || hidden(mc, id)) return;
                var center = wearer.position().add(msg.x(), msg.y(), msg.z());
                var random = mc.level.random;
                int particles = Math.round(16 * effectOpacity(mc, id));
                for (int i = 0; i < particles; i++) {
                    mc.level.addParticle(net.minecraft.core.particles.ParticleTypes.CRIT, center.x, center.y, center.z,
                            random.nextGaussian()*.22, random.nextGaussian()*.22, random.nextGaussian()*.22);
                }
            }
            case ShieldFxNet.DASH_VELOCITY -> {
                if (mc.player != null && mc.player.getId() == id) {
                    mc.player.setDeltaMovement(msg.x(), mc.player.getDeltaMovement().y, msg.z());
                }
            }
            case ShieldFxNet.JUMP_VELOCITY -> {
                if (mc.player != null && mc.player.getId() == id) {
                    var velocity = mc.player.getDeltaMovement();
                    mc.player.setDeltaMovement(velocity.x, msg.y(), velocity.z);
                    mc.player.resetFallDistance();
                }
            }
            case ShieldFxNet.SURGE, ShieldFxNet.DASH, ShieldFxNet.STOMP, ShieldFxNet.STORM_BOOST -> {
                if (msg.power() <= 0) {
                    Instance current = INSTANCES.get(id);
                    if (current != null) current.until = 0;
                    return;
                }
                if (!INSTANCES.containsKey(id)) enterLoop(mc, id, State.IDLE, now);
                Instance inst = INSTANCES.get(id);
                var v = new net.minecraft.world.phys.Vec3(msg.x(), msg.y(), msg.z());
                boolean boost = msg.kind() == ShieldFxNet.STORM_BOOST;
                if (boost || msg.kind() == ShieldFxNet.STOMP) {
                    Entity e = mc.level.getEntity(id);
                    if (e == null) return;
                    inst.burstAxis = boost ? v.normalize() : net.minecraft.world.phys.Vec3.ZERO;
                    inst.origin = boost ? e.getBoundingBox().getCenter().subtract(inst.burstAxis.scale(.8))
                            : e.position().add(v);
                    inst.burstAt = now;
                    inst.burstRadius = msg.power();
                } else {
                    inst.move = msg.kind();
                    if (inst.move == ShieldFxNet.DASH) {
                        inst.dashAt = now;
                        inst.dashAxis = v;
                    }
                    inst.axis = v;
                    inst.until = now + msg.power();
                }
            }
            case ShieldFxNet.SNAPSHOT -> {
                INSTANCES.remove(id);
                enterLoop(mc,id,msg.y()>0 ? State.RECHARGE : State.IDLE,now);
                var inst = INSTANCES.get(id);
                inst.chargeRatio = msg.x();
                inst.style = (int)msg.z();
            }
            case ShieldFxNet.STATUS -> {
                Instance tracked = INSTANCES.get(id);
                if (tracked != null && msg.y() > 0f) {
                    tracked.chargeRatio = Mth.clamp(msg.x() / msg.y(), 0.0, 1.0);
                }
                if (mc.player != null && id == mc.player.getId()) {
                    ShieldHud.update(msg.x(), msg.y());
                }
            }
            case ShieldFxNet.IDLE -> {
                Instance before = INSTANCES.get(id);
                boolean refilled = before != null && before.state == State.RECHARGE && !before.breaking;
                boolean alreadyIdle = before != null && before.state == State.IDLE && !before.breaking;
                enterLoop(mc, id, State.IDLE, now);
                if (refilled) ShieldSounds.full(id);
                else if (!alreadyIdle) ShieldSounds.activation(id);
            }
            case ShieldFxNet.RECHARGE -> {
                Instance before = INSTANCES.get(id);
                boolean alreadyRecharging = before != null && before.state == State.RECHARGE && !before.breaking;
                enterLoop(mc, id, State.RECHARGE, now);
                if (!alreadyRecharging) ShieldSounds.rechargeStart(id);
            }
            case ShieldFxNet.HIT, ShieldFxNet.HEAL, ShieldFxNet.RAM -> {
                Instance inst = INSTANCES.get(id);
                if (inst == null || inst.breaking || inst.state == State.NONE) return;
                if (msg.kind() != ShieldFxNet.RAM) inst.lastHit = now;
                inst.hits.removeIf(h -> now - h.start > HIT_SECONDS * 20.0 + 2.0);
                float power = Math.max(0.1f, msg.power());
                if (inst.hits.size() < 4) {
                    inst.hits.add(new Hit(msg.x(), msg.y(), msg.z(), power, now));
                }
                if (msg.kind() == ShieldFxNet.HEAL) ShieldSounds.heal(id, power);
                else ShieldSounds.hit(id, power);
            }
            case ShieldFxNet.THORNS -> ShieldSounds.thorns(id);
            case ShieldFxNet.BREAK, ShieldFxNet.FADE -> {
                startBreak(mc, id, msg, now);
                if (msg.kind() == ShieldFxNet.FADE) ShieldSounds.fade(id);
                else ShieldSounds.shatter(id);
            }
            case ShieldFxNet.OFF -> INSTANCES.remove(id);
            default -> { }
        }
    }

    private static void enterLoop(Minecraft mc, int id, State state, double now) {
        Instance inst = INSTANCES.get(id);
        if (inst == null) {
            inst = new Instance(id);
            snapshot(mc, inst);
            INSTANCES.put(id, inst);
        }
        if (inst.state != state || inst.breaking) {
            inst.stateStart = now;
            inst.lastPulseTick = Long.MIN_VALUE;
        }
        inst.state = state;
        inst.breaking = false;
        inst.missingTicks = 0;
    }

    private static void startBreak(Minecraft mc, int id, ShieldFxNet.Msg msg, double now) {
        Instance inst = INSTANCES.get(id);
        if (inst == null) {
            inst = new Instance(id);
            snapshot(mc, inst);
            INSTANCES.put(id, inst);
        }
        inst.state = State.NONE;
        inst.breaking = true;
        inst.shattered = msg.kind() == ShieldFxNet.BREAK;
        inst.breakStart = now;
        inst.hits.clear();
        float len = (float) Math.sqrt(msg.x() * msg.x() + msg.y() * msg.y() + msg.z() * msg.z());
        if (len > 1e-4f) {
            inst.breakDx = msg.x() / len;
            inst.breakDy = msg.y() / len;
            inst.breakDz = msg.z() / len;
        } else {
            float fb = 1f / (float) Math.sqrt(1f + 0.09f);
            inst.breakDx = 0f;
            inst.breakDy = 0.3f * fb;
            inst.breakDz = fb;
        }
    }

    private static void snapshot(Minecraft mc, Instance inst) {
        Entity e = mc.level == null ? null : mc.level.getEntity(inst.entityId);
        if (e == null) return;
        inst.entity = e;
        inst.lastX = e.getX();
        inst.lastY = e.getY();
        inst.lastZ = e.getZ();
        inst.lastHeight = e.getBbHeight();
    }

    static void tick() {
        ShieldHud.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        long tick = mc.level.getGameTime();
        BURSTS.removeIf(b -> tick-b.start() >= 14);
        ARCS.removeIf(a -> tick-a.time() >= 7);
        FROST.values().removeIf(f -> tick >= f.until());
        double now = tick;
        Iterator<Instance> it = INSTANCES.values().iterator();
        while (it.hasNext()) {
            Instance inst = it.next();
            Entity e = mc.level.getEntity(inst.entityId);
            if (e != null && !e.isRemoved()) {
                inst.entity = e;
                if (e instanceof net.minecraft.world.entity.player.Player p && (tick % 5 == 0 || inst.style < 0)) {
                    inst.style = MoveInput.style(p);
                }
                inst.missingTicks = 0;
            } else {
                inst.entity = null;
                inst.missingTicks++;
            }
            inst.hits.removeIf(h -> now - h.start > HIT_SECONDS * 20.0 + 2.0);
            // 恢复阶段每 0.5 秒结算时轻响一声紫水晶钟声，与回复节奏一致。
            if (!inst.breaking && inst.state == State.RECHARGE && tick % 10 == 0 && inst.lastPulseTick != tick) {
                inst.lastPulseTick = tick;
                ShieldSounds.rechargePulse(inst.entityId, inst.chargeRatio);
            }
            if (inst.breaking) {
                if (now - inst.breakStart > BREAK_SECONDS * 20.0 + 2.0) it.remove();
            } else if (inst.state == State.NONE) {
                it.remove();
            } else if (inst.missingTicks > 100) {
                it.remove();
            }
        }
    }

    static void clear() {
        INSTANCES.clear();
        BURSTS.clear();
        ARCS.clear();
        FROST.clear();
        ShieldHud.clear();
    }
}
