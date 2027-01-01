package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import com.ruivo.energyshield.ShieldConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.ForgeConfigSpec.ConfigValue;
import net.minecraftforge.common.ForgeConfigSpec.ValueSpec;
import net.minecraftforge.fml.config.ConfigTracker;

/** Use the same schema for TOML validation and the client editor. */
final class ShieldConfigScreen extends Screen {
    private static final String KEY = "energy_shield.configuration.";
    private final Screen parent;
    private final List<Page> pages = new ArrayList<>();
    private final Map<ConfigValue<?>, Object> draft = new LinkedHashMap<>();
    private final Map<ConfigValue<?>, String> invalid = new HashMap<>();
    private final List<Row> rows = new ArrayList<>();
    private int page;
    private Button done;
    private record Page(String title, ForgeConfigSpec spec, List<ConfigValue<?>> entries) {}
    private record Row(Component label, int y) {}

    ShieldConfigScreen(Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    private void addPages(String name, ForgeConfigSpec spec, UnmodifiableConfig group, int count) {
        List<ConfigValue<?>> entries = new ArrayList<>();
        for (var value : group.valueMap().values()) {
            if (value instanceof ConfigValue<?> entry) entries.add(entry);
        }
        addPages(name, spec, entries, count);
    }

    private void addPages(String name, ForgeConfigSpec spec, List<ConfigValue<?>> entries, int count) {
        for (int i = 0; i < entries.size(); i += count) {
            pages.add(new Page(name, spec, entries.subList(i, Math.min(entries.size(), i + count))));
        }
    }

    @Override protected void init() {
        pages.clear();
        rows.clear();
        int count = Math.max(1, (height - 84) / 24);
        for (var section : ClientConfig.SECTIONS) {
            addPages(section.title(), ClientConfig.SPEC, section.values(), count);
        }
        // COMMON edits only change the local file. Never present them as remote server controls.
        if (minecraft.getCurrentServer() == null) {
            for (String group : List.of("basic", "recovery", "projectile", "enchant", "mobility", "fusion")) {
                addPages(group, ShieldConfig.SPEC, ShieldConfig.SPEC.getValues().<UnmodifiableConfig>get(group), count);
            }
        }
        page = Math.min(page, pages.size() - 1);
        Page current = pages.get(page);
        int center = width / 2;
        int y = 42;
        for (var entry : current.entries()) {
            ValueSpec rule = current.spec().getSpec().get(entry.getPath());
            String key = rule.getTranslationKey();
            var label = Component.translatable(key);
            var tip = Component.translatable(key + ".tooltip");
            rows.add(new Row(label, y));
            var value = draft.getOrDefault(entry, entry.get());
            int x = center + 22;
            if (value instanceof Number) {
                var range = rule.getRange();
                tip.append(" [" + range.getMin() + ", " + range.getMax() + "]");
                var box = new EditBox(font, x, y, 126, 20, label);
                box.setTooltip(Tooltip.create(tip));
                box.setValue(invalid.getOrDefault(entry, value.toString()));
                box.setTextColor(invalid.containsKey(entry) ? 0xff5555 : 0xffffff);
                box.setResponder(text -> {
                    try {
                        Object number;
                        if (value instanceof Integer) number = Integer.valueOf(text);
                        else number = Double.valueOf(text);
                        if (!Double.isFinite(((Number) number).doubleValue()) || !rule.test(number))
                            throw new NumberFormatException();
                        draft.put(entry, number);
                        invalid.remove(entry);
                        box.setTextColor(0xffffff);
                    } catch (NumberFormatException ex) {
                        invalid.put(entry, text);
                        box.setTextColor(0xff5555);
                    }
                    done.active = invalid.isEmpty();
                });
                addRenderableWidget(box);
            } else {
                addRenderableWidget(Button.builder(display(value), b -> {
                    Object old = draft.getOrDefault(entry, entry.get());
                    Object next;
                    if (old instanceof Boolean flag) next = !flag;
                    else {
                        Enum<?> e = (Enum<?>) old;
                        var options = e.getDeclaringClass().getEnumConstants();
                        next = options[(e.ordinal() + 1) % options.length];
                    }
                    draft.put(entry, next);
                    b.setMessage(display(next));
                }).bounds(x, y, 126, 20).tooltip(Tooltip.create(tip)).build());
            }
            y += 24;
        }
        button("<", center - 148, 30, () -> turn(-1));
        button(">", center + 118, 30, () -> turn(1));
        int bottom = height - 27;
        addRenderableWidget(Button.builder(Component.translatable(KEY + "resetPage"), b -> {
            for (var entry : current.entries()) {
                draft.put(entry, entry.getDefault());
                invalid.remove(entry);
            }
            rebuildWidgets();
        }).bounds(center - 148, bottom, 100, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(center - 44, bottom, 94, 20).build());
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save())
                .bounds(center + 54, bottom, 94, 20).build());
        done.active = invalid.isEmpty();
    }

    private void button(String text, int x, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> action.run()).bounds(x, 12, w, 20).build());
    }

    private void turn(int step) {
        page = Math.floorMod(page + step, pages.size());
        rebuildWidgets();
    }

    private Component display(Object value) {
        if (value instanceof Boolean flag) return flag ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
        if (value instanceof ClientConfig.DisplayMode mode) return mode.getTranslatedName();
        if (value instanceof ShieldConfig.RegenMode mode) return mode.getTranslatedName();
        return ((ShieldConfig.ReflectCostMode) value).getTranslatedName();
    }

    @SuppressWarnings("unchecked")
    private void save() {
        if (!invalid.isEmpty()) return;
        Map<String, Object> client = new LinkedHashMap<>();
        boolean commonChanged = false;
        for (var group : pages) for (var entry : group.entries()) {
            if (!draft.containsKey(entry) || Objects.equals(entry.get(), draft.get(entry))) continue;
            if (group.spec() == ClientConfig.SPEC) {
                client.put(entry.getPath().get(0), draft.get(entry));
            } else {
                ((ConfigValue<Object>) entry).set(draft.get(entry));
                commonChanged = true;
            }
        }
        if (!client.isEmpty()) {
            // Forge auto-saves every set. Apply the flat client keys in a single write
            // so the file watcher cannot reload a half-applied group of settings.
            var config = ConfigTracker.INSTANCE.fileMap().values().stream()
                    .filter(c -> c.<ForgeConfigSpec>getSpec() == ClientConfig.SPEC)
                    .findFirst().orElseThrow();
            config.getConfigData().valueMap().putAll(client);
            ClientConfig.SPEC.afterReload();
        }
        if (commonChanged) {
            ShieldConfig.SPEC.save();
            com.ruivo.energyshield.ShieldEvents.syncRules();
        }
        onClose();
    }

    @Override public void onClose() { minecraft.setScreen(parent); }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g);
        var heading = Component.translatable(KEY + pages.get(page).title())
                .append(Component.translatable(KEY + "pageNumber", page + 1, pages.size()));
        g.drawCenteredString(font, heading, width / 2, 18, 0xffdd99);
        for (var row : rows) {
            g.drawString(font, font.substrByWidth(row.label(), 166).getString(), width / 2 - 148, row.y() + 6, 0xffffff);
        }
        super.render(g, mouseX, mouseY, delta);
    }
}
