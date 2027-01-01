package com.ruivo.energyshield.client;

import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.SyncedRules;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

/** 客户端入口：配置页面注册、每刻状态推进与护盾特效绘制。只在客户端加载。 */
public final class ShieldClient {
    private ShieldClient() {}

    public static void init(IEventBus modBus, ModContainer container) {
        modBus.addListener(ShieldSprites::register);
        modBus.addListener(ShieldColors::register);
        modBus.addListener(ShieldSprites::properties);
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) ->
                new ConfigurationScreen(mod, parent, (screen, type, config, title) ->
                        config.getSpec() == com.ruivo.energyshield.ClientConfig.SPEC
                                ? new ShieldConfigScreen(screen, type, config, title)
                                : new ConfigurationScreen.ConfigurationSectionScreen(screen, type, config, title)));
        NeoForge.EVENT_BUS.addListener(ShieldClient::onTick);
        NeoForge.EVENT_BUS.addListener(ShieldRenderer::onRender);
        NeoForge.EVENT_BUS.addListener(MoveInput::rotate);
        NeoForge.EVENT_BUS.addListener(MoveInput::jump);
        NeoForge.EVENT_BUS.addListener(ShieldClient::onLogout);
    }

    private static void onTick(ClientTickEvent.Post event) {
        ShieldFxClient.tick();
        MoveInput.tick();
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MoveInput.reset();
        SyncedRules.clear();
        ShieldFxClient.clear();
    }
}
