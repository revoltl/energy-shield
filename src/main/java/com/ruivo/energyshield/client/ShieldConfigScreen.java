package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import com.ruivo.energyshield.ShieldConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import java.util.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.util.Mth;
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
    private static final int TOP = 34, STEP = 24;
    private int page = -1, offset, indexOffset, maxOffset;
    private boolean dragging;
    private Button done, back;
    private record Page(String title, ForgeConfigSpec spec, List<ConfigValue<?>> entries) {}
    private record Row(Component label, AbstractWidget widget, int line) {}

    ShieldConfigScreen(Screen parent) {
        super(Component.translatable(KEY + "title"));
        this.parent = parent;
    }

    private List<ConfigValue<?>> entries(String name) {
        var values = ShieldConfig.SPEC.getValues().<UnmodifiableConfig>get(name);
        List<ConfigValue<?>> entries = new ArrayList<>();
        for (var value : values.valueMap().values()) {
            if (value instanceof ConfigValue<?> entry) entries.add(entry);
        }
        return entries;
    }

    @Override protected void init() {
        pages.clear();
        rows.clear();
        dragging = false;
        for (var section : ClientConfig.SECTIONS) {
            pages.add(new Page(KEY + section.title(), ClientConfig.SPEC, section.values()));
        }
        // A remote server owns its gameplay settings.
        if (minecraft.getCurrentServer() == null) {
            for (String group : List.of("basic", "recovery", "projectile", "enchant", "fusion")) {
                pages.add(new Page(KEY + group, ShieldConfig.SPEC, entries(group)));
            }
            var abilities = entries("mobility");
            for (String group : ShieldConfig.SPECIALIZATIONS) {
                var options = abilities.stream().filter(v -> v.getPath().get(1).startsWith(group)).toList();
                pages.add(new Page("item.energy_shield." + group, ShieldConfig.SPEC, options));
            }
        }
        if (page >= pages.size()) page = -1;
        int center = width / 2, bottom = height - 27;
        int lines;
        back = null;
        if (page < 0) {
            int line = 0, column = 0;
            for (int i = 0; i < pages.size(); i++) {
                Page section = pages.get(i);
                if (i == pages.size() - ShieldConfig.SPECIALIZATIONS.size()) {
                    if (column != 0) line++;
                    column = 0;
                    rows.add(new Row(Component.translatable(KEY + "mobility"), null, line++));
                }
                int index = i;
                Button category = Button.builder(Component.translatable(section.title()), b -> {
                    indexOffset = offset;
                    offset = 0;
                    page = index;
                    rebuildWidgets();
                }).bounds(center - 148 + column * 150, 0, 146, 20).build();
                rows.add(new Row(null, addRenderableWidget(category), line));
                if (++column == 2) { line++; column = 0; }
            }
            lines = line + column;
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> minecraft.setScreen(parent))
                    .bounds(center - 148, bottom, 146, 20).build());
        } else {
            Page current = pages.get(page);
            controls(current, center);
            lines = rows.size();
            addRenderableWidget(Button.builder(Component.translatable(KEY + "resetPage"), b -> {
                for (var entry : current.entries()) {
                    draft.put(entry, entry.getDefault());
                    invalid.remove(entry);
                }
                rebuildWidgets();
            }).bounds(center - 148, bottom, 100, 20).build());
            back = addRenderableWidget(Button.builder(Component.translatable(KEY + "backIndex"), b -> onClose())
                    .bounds(center - 44, bottom, 94, 20).build());
        }
        int w = page < 0 ? 146 : 94;
        done = addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save())
                .bounds(center + 148 - w, bottom, w, 20).build());
        validateDraft();
        maxOffset = Math.max(0, lines - visibleLines());
        scrollTo(offset);
    }

    private void validateDraft() {
        done.active = invalid.isEmpty();
        if (back != null) back.active = done.active;
    }

    private void controls(Page current, int center) {
        for (var entry : current.entries()) {
            ValueSpec rule = current.spec().getSpec().get(entry.getPath());
            String key = rule.getTranslationKey();
            var label = Component.translatable(key);
            var tip = Component.translatable(key + ".tooltip");

            var value = draft.getOrDefault(entry, entry.get());
            int x = center + 22;
            if (value instanceof Number) {
                var range = rule.getRange();
                tip.append(" [" + range.getMin() + ", " + range.getMax() + "]");
                var box = new EditBox(font, x, 0, 126, 20, label);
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
                    validateDraft();
                });
                rows.add(new Row(label, addRenderableWidget(box), rows.size()));
            } else {
                var toggle = addRenderableWidget(Button.builder(display(value), b -> {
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
                }).bounds(x, 0, 126, 20).tooltip(Tooltip.create(tip)).build());
                rows.add(new Row(label, toggle, rows.size()));
            }
        }
    }

    private int visibleLines() { return Math.max(1, (height - TOP - 29) / STEP); }

    private void scrollTo(int line) {
        offset = Mth.clamp(line, 0, maxOffset);
        for (Row row : rows) {
            if (row.widget() == null) continue;
            var widget = row.widget();
            widget.setY(TOP + STEP * (row.line() - offset));
            widget.visible = row.line() >= offset && row.line() < offset + visibleLines();
            if (!widget.visible && getFocused() == widget) setFocused(null);
        }
    }

    @Override public boolean mouseScrolled(double x, double y, double amount) {
        if (maxOffset == 0 || amount == 0) return super.mouseScrolled(x, y, amount);
        scrollTo(offset + (amount < 0 ? 1 : -1));
        return true;
    }

    private int barHeight() {
        return Math.max(10, visibleLines() * STEP * visibleLines() / (visibleLines() + maxOffset));
    }

    private void dragTo(double y) {
        double travel = visibleLines() * STEP - barHeight();
        scrollTo((int)Math.round((y - TOP - barHeight() / 2.0) * maxOffset / travel));
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (maxOffset > 0 && button == 0 && Math.abs(x - (width / 2 + 154)) <= 5
                && y >= TOP && y < TOP + STEP * visibleLines()) {
            dragging = true;
            dragTo(y);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!dragging) return super.mouseDragged(x, y, button, dx, dy);
        dragTo(y);
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        dragging = false;
        return super.mouseReleased(x, y, button);
    }

    private Component display(Object value) {
        if (value instanceof Boolean flag) return flag ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
        if (value instanceof ClientConfig.DisplayMode mode) return mode.getTranslatedName();
        if (value instanceof ShieldConfig.RegenMode mode) return mode.getTranslatedName();
        return ((ShieldConfig.ReflectCostMode) value).getTranslatedName();
    }

    private void save() {
        if (!invalid.isEmpty()) return;
        for (var config : ConfigTracker.INSTANCE.fileMap().values()) {
            if (!(config.<ForgeConfigSpec>getSpec() instanceof ForgeConfigSpec spec)) continue;
            if (spec != ClientConfig.SPEC && spec != ShieldConfig.SPEC) continue;
            boolean changed = false;
            // Write nested edits as a batch, then invalidate Forge's cached values once.
            for (Page group : pages) {
                if (group.spec() != spec) continue;
                for (var entry : group.entries()) {
                    if (!draft.containsKey(entry) || Objects.equals(entry.get(), draft.get(entry))) continue;
                    var path = entry.getPath();
                    com.electronwill.nightconfig.core.Config data = config.getConfigData();
                    for (int i = 0; i < path.size() - 1; i++) data = data.get(path.get(i));
                    data.valueMap().put(path.get(path.size() - 1), draft.get(entry));
                    changed = true;
                }
            }
            if (changed) {
                spec.save();
                spec.afterReload();
                if (spec == ShieldConfig.SPEC) com.ruivo.energyshield.ShieldEvents.syncRules();
            }
        }
        minecraft.setScreen(parent);
    }

    @Override public void onClose() {
        if (page < 0) minecraft.setScreen(parent);
        else {
            // Escape discards incomplete input, preserving the last valid draft.
            invalid.clear();
            page = -1;
            offset = indexOffset;
            rebuildWidgets();
        }
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        renderBackground(g);
        var heading = page < 0 ? title : Component.translatable(pages.get(page).title());
        g.drawCenteredString(font, heading, width / 2, (TOP - 8) / 2, 0xffbb55);
        for (Row row : rows) {
            if (row.line() < offset || row.line() >= offset + visibleLines() || row.label() == null) continue;
            int y = TOP + STEP * (row.line() - offset) + 6;
            if (row.widget() == null) g.drawCenteredString(font, row.label(), width / 2, y, 0xffbb55);
            else g.drawString(font, font.substrByWidth(row.label(), 166).getString(), width / 2 - 148, y, 0xffffff);
        }
        if (maxOffset > 0) {
            int x = width / 2 + 152, h = visibleLines() * STEP;
            int y = TOP + (h - barHeight()) * offset / maxOffset;
            g.fill(x, TOP, x + 4, TOP + h, 0x99000000);
            g.fill(x, y, x + 4, y + barHeight(), 0xffbbbbbb);
        }
        super.render(g, mouseX, mouseY, delta);
    }
}
