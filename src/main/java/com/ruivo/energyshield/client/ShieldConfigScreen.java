package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import com.ruivo.energyshield.ShieldConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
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
            if (type != ModConfig.Type.CLIENT && !context.keylist().contains("mobility")) return element;
            if (element != null) controls.put(key, element);
            return null;
        });
        this.controls = controls;
    }

    @Override
    protected Element createSection(String key, UnmodifiableConfig spec, UnmodifiableConfig values) {
        if (!key.equals("mobility")) return super.createSection(key, spec, values);
        // Keep the existing TOML section so upgrading does not reset cooldowns.
        var tooltip = getTooltipComponent(key, null);
        var button = Button.builder(Component.translatable(getTranslationKey(key) + ".button"), b ->
                minecraft.setScreen(sectionCache.computeIfAbsent(key, k ->
                        new ConfigurationSectionScreen(context, this, spec.valueMap(), key, values.entrySet(),
                                getTranslationComponent(key)) {
                            @Override protected Collection<? extends Element> createSyntheticValues() {
                                var rows = new ArrayList<Element>();
                                for (String group : ShieldConfig.SPECIALIZATIONS) {
                                    rows.add(heading("item.energy_shield." + group));
                                    for (var entry : controls.entrySet()) {
                                        if (entry.getKey().startsWith(group)) rows.add(entry.getValue());
                                    }
                                }
                                controls.clear();
                                return rows;
                            }
                        }))).tooltip(Tooltip.create(tooltip)).width(Button.DEFAULT_WIDTH).build();
        return new Element(getTranslationComponent(key), tooltip, button, false);
    }

    private Element heading(String key) {
        var label = Component.translatable(key).withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD);
        return new Element(label, Component.empty(), new StringWidget(Component.empty(), font), false);
    }

    @Override
    protected Collection<? extends Element> createSyntheticValues() {
        if (context.modSpec() != ClientConfig.SPEC) return java.util.List.of();
        var rows = new ArrayList<Element>();
        for (var section : ClientConfig.SECTIONS) {
            rows.add(heading("energy_shield.configuration." + section.title()));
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
