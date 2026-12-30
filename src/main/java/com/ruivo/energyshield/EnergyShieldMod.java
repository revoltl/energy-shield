package com.ruivo.energyshield;

import com.ruivo.energyshield.client.ShieldClient;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import com.ruivo.energyshield.network.ShieldFxNet;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

@Mod(EnergyShieldMod.MOD_ID)
public final class EnergyShieldMod {
    public static final String MOD_ID = "energy_shield";
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MOD_ID);
    public static final RegistryObject<ShieldItem> SHIELD = ITEMS.register(MOD_ID,
            () -> new ShieldItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public EnergyShieldMod(FMLJavaModLoadingContext context) {
        var bus = context.getModEventBus();
        ITEMS.register(bus);
        ShieldFxNet.register();
        bus.addListener(ShieldEvents::configReload);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, ShieldEvents::attack);
        MinecraftForge.EVENT_BUS.addListener(SpecialMoves::tick);
        MinecraftForge.EVENT_BUS.addListener(ElementalShields::tickChill);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ElementalShields::preventAttack);
        MinecraftForge.EVENT_BUS.addListener(SpecialMoves::knockback);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, ShieldEvents::incoming);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOW, ShieldEvents::impact);
        MinecraftForge.EVENT_BUS.addListener(ShieldEvents::login);
        MinecraftForge.EVENT_BUS.addListener(ShieldEvents::tracking);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, ShieldEvents::lethal);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.HIGH, ShieldEvents::death);
        MinecraftForge.EVENT_BUS.addListener(ShieldEvents::logout);
        MinecraftForge.EVENT_BUS.addListener(ShieldEvents::serverStopped);
        var tabs = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);
        tabs.register("shields", () -> CreativeModeTab.builder()
                .title(Component.translatable("item.energy_shield.energy_shield"))
                .icon(() -> SHIELD.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(SHIELD.get());
                    for (var type : ShieldSpecialization.values()) {
                        if (type != ShieldSpecialization.NORMAL) output.accept(type.example());
                    }
                }).build());
        tabs.register(bus);
        context.registerConfig(ModConfig.Type.COMMON, ShieldConfig.SPEC, ShieldConfig.FILE_NAME);
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ShieldClient.init(context, bus));
    }
}
