package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.client.gui.ConfigurationScreen.ConfigurationSectionScreen;

/** Reorder the native widgets without moving saved values to different TOML sections. */
final class ShieldConfigScreen extends ConfigurationSectionScreen {
    private final Map<String, Element> controls;

    ShieldConfigScreen(Screen parent, ModConfig.Type type, ModConfig config, Component title) {
        this(parent, type, config, title, new LinkedHashMap<>());
    }

    private ShieldConfigScreen(Screen parent, ModConfig.Type type, ModConfig config, Component title,
                               Map<String, Element> controls) {
        super(parent, type, config, title, (context, key, element) -> {
            if (element != null) controls.put(key, element);
            return null;
        });
        this.controls = controls;
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        var rows = new ArrayList<Element>();
        for (var section : ClientConfig.SECTIONS) {
            var heading = Component.translatable("energy_shield.configuration." + section.title())
                    .withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
            rows.add(new Element(heading, Component.empty(), new StringWidget(Component.empty(), font), false));
            for (var value : section.values()) {
                var widget = controls.remove(value.getPath().getFirst());
                if (widget != null) rows.add(widget);
            }
        }
        rows.addAll(controls.values());
        controls.clear();
        return rows;
    }
}
