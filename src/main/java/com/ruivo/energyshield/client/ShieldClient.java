package com.ruivo.energyshield.client;

import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

public final class ShieldClient {
    public static void init(ModLoadingContext context, IEventBus bus) {
        context.registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
                () -> new ConfigScreenHandler.ConfigScreenFactory(ShieldConfigScreen::new));
        bus.addListener(ShieldClient::setup);
    }

    private static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(EnergyShieldMod.SHIELD.get(),
                ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "specialization"),
                (stack, world, entity, seed) -> ShieldSpecialization.resolve(stack).model));
    }
}
