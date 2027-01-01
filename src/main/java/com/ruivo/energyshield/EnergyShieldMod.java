package com.ruivo.energyshield;

import com.ruivo.energyshield.client.ShieldClient;
import com.ruivo.energyshield.network.ShieldFxNet;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(EnergyShieldMod.MOD_ID)
public final class EnergyShieldMod {
    public static final String MOD_ID = "energy_shield";
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredItem<ShieldItem> SHIELD = ITEMS.register("energy_shield",
            () -> new ShieldItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));

    public EnergyShieldMod(IEventBus modBus, ModContainer container) {
        ShieldFxNet.register(modBus);
        ITEMS.register(modBus);
        var tabs = DeferredRegister.create(net.minecraft.core.registries.Registries.CREATIVE_MODE_TAB, MOD_ID);
        tabs.register("shields", () -> net.minecraft.world.item.CreativeModeTab.builder()
                .title(net.minecraft.network.chat.Component.translatable("item.energy_shield.energy_shield"))
                .icon(() -> SHIELD.get().getDefaultInstance())
                .displayItems((parameters, output) -> {
                    output.accept(SHIELD.get());
                    for (var type : ShieldSpecialization.values()) {
                        if (type != ShieldSpecialization.NORMAL) output.accept(type.example(parameters.holders()));
                    }
                }).build());
        tabs.register(modBus);
        NeoForge.EVENT_BUS.addListener(ShieldFusion::update);
        NeoForge.EVENT_BUS.addListener(SpecialMoves::tick);
        NeoForge.EVENT_BUS.addListener(ElementalShields::tickChill);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ElementalShields::preventAttack);
        NeoForge.EVENT_BUS.addListener(SpecialMoves::knockback);
        container.registerConfig(ModConfig.Type.COMMON, ShieldConfig.SPEC, ShieldConfig.FILE_NAME);
        container.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        modBus.addListener(EnergyShieldMod::creative);
        modBus.addListener(ShieldEvents::configReload);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ShieldEvents::incoming);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, ShieldEvents::impact);
        NeoForge.EVENT_BUS.addListener(ShieldEvents::login);
        NeoForge.EVENT_BUS.addListener(ShieldEvents::tracking);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ShieldEvents::lethal);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, ShieldEvents::death);
        NeoForge.EVENT_BUS.addListener(ShieldEvents::logout);
        NeoForge.EVENT_BUS.addListener(ShieldEvents::serverStopped);
        if (FMLEnvironment.dist.isClient()) ShieldClient.init(modBus, container);
    }

    private static void creative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(SHIELD.get());
    }
}
