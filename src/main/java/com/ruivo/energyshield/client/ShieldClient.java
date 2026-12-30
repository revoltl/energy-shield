package com.ruivo.energyshield.client;

import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.ConfigScreenHandler;
import com.ruivo.energyshield.SyncedRules;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ShieldClient {
    public static void init(ModLoadingContext context, IEventBus bus) {
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(ShieldConfigScreen::new));
        bus.addListener(ShieldClient::setup);
        MinecraftForge.EVENT_BUS.addListener(ShieldClient::onTick);
        MinecraftForge.EVENT_BUS.addListener(ShieldRenderer::onRender);
        MinecraftForge.EVENT_BUS.addListener(MoveInput::rotate);
        MinecraftForge.EVENT_BUS.addListener(MoveInput::jump);
        MinecraftForge.EVENT_BUS.addListener(ShieldClient::onLogout);
    }

    private static void onTick(ClientTickEvent event) {
        if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        ShieldFxClient.tick();
        MoveInput.tick();
    }

    private static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        MoveInput.reset();
        SyncedRules.clear();
        ShieldFxClient.clear();
    }

    private static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(EnergyShieldMod.SHIELD.get(),
                ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "specialization"),
                (stack, world, entity, seed) -> ShieldSpecialization.resolve(stack).model));
    }
}
