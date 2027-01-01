package com.ruivo.energyshield.network;

import com.ruivo.energyshield.SyncedRules;
import com.ruivo.energyshield.client.ShieldFxClient;

/** 收到服务端的护盾特效消息后交给客户端表现层（单独一个类，服务端不会加载它）。 */
final class ShieldFxNetClient {
    private ShieldFxNetClient() {}

    static void apply(ShieldFxNet.Msg msg) {
        if (msg.kind() == ShieldFxNet.FUSION_LIMIT) {
            SyncedRules.applyFusionLimit((int)msg.power());
            return;
        }
        ShieldFxClient.handle(msg);
    }

    static void activate(net.minecraft.world.item.ItemStack stack) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player != null) mc.gameRenderer.displayItemActivation(stack);
    }

    static void applyRules(ShieldFxNet.Rules rules) {
        SyncedRules.apply(rules.capacity(), rules.unbreakingExponent());
    }
}
