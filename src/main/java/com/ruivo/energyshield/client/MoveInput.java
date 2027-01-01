package com.ruivo.energyshield.client;

import com.ruivo.energyshield.SpecialMoves;
import com.ruivo.energyshield.network.ShieldFxNet;
import net.minecraft.client.Minecraft;
import com.ruivo.energyshield.ShieldSpecialization;
import net.neoforged.neoforge.network.PacketDistributor;

final class MoveInput {
    private static int held;
    private static boolean jumpHeld = true;
    private static final int[] taps = new int[4];

    static void reset() {
        held = 0;
        jumpHeld = true;
        java.util.Arrays.fill(taps, 0);
    }

    static int style(net.minecraft.world.entity.player.Player p) {
        return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(p)
                .flatMap(inv -> inv.findFirstCurio(s -> s.is(com.ruivo.energyshield.EnergyShieldMod.SHIELD.get())))
                .map(slot -> ShieldSpecialization.order(slot.stack())).orElse(0);
    }

    static void rotate(net.neoforged.neoforge.client.event.RenderPlayerEvent.Pre event) {
        var p = event.getEntity();
        var inst = ShieldFxClient.INSTANCES.get(p.getId());
        if (inst == null || inst.breaking || inst.move != ShieldFxNet.SURGE || p.isAutoSpinAttack() || p.isFallFlying()) return;
        double t = p.level().getGameTime() + event.getPartialTick();
        if (t >= inst.until) return;
        var pose = event.getPoseStack();
        var axis = inst.axis;
        double h = p.getBbHeight() * .5;
        pose.translate(0, h, 0);
        pose.mulPose(new org.joml.Quaternionf().rotationAxis((float)(t * 1.05),
                (float)axis.x, (float)axis.y, (float)axis.z));
        if (!p.isSwimming()) {
            pose.mulPose(new org.joml.Quaternionf().rotationTo(0, 1, 0,
                    (float)axis.x, (float)axis.y, (float)axis.z));
        }
        pose.translate(0, -h, 0);
    }

    // Read the edge before vanilla moves the player off the ground.
    static void jump(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {
        var mc = Minecraft.getInstance();
        if (event.getEntity() != mc.player || mc.player == null) return;
        boolean down = mc.options.keyJump.isDown();
        if (down && !jumpHeld && mc.screen == null && mc.isWindowActive()
                && !mc.player.onGround() && (mc.player.isFallFlying() || !SpecialMoves.hasWings(mc.player))
                && ShieldSpecialization.contains(style(mc.player), ShieldSpecialization.STORM)) {
            PacketDistributor.sendToServer(new ShieldFxNet.Dash(ShieldFxNet.AIR_JUMP));
        }
        jumpHeld = down;
    }

    static void tick() {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null || !mc.isWindowActive() || !mc.player.isAlive()) {
            reset();
            return;
        }
        var o = mc.options;
        int keys = (o.keyUp.isDown() ? 1 : 0) | (o.keyDown.isDown() ? 2 : 0)
                | (o.keyLeft.isDown() ? 4 : 0) | (o.keyRight.isDown() ? 8 : 0);
        boolean trigger = false;
        for (int i = 0; i < 4; i++) {
            if ((keys & ~held & (1 << i)) != 0) {
                if (taps[i] > 0) {
                    trigger = true;
                    taps[i] = 0;
                } else taps[i] = 7;
            } else if (taps[i] > 0) taps[i]--;
        }
        held = keys;
        if (trigger) {
            int order = style(mc.player);
            if (ShieldSpecialization.contains(order, ShieldSpecialization.IMPACT)
                    || ShieldSpecialization.contains(order, ShieldSpecialization.TIDE)) PacketDistributor.sendToServer(new ShieldFxNet.Dash(keys));
        }
    }
}
