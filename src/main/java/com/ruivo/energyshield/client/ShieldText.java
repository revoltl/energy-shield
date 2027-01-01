package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/** Resolve names in the active client language before assigning visible characters their colors. */
public final class ShieldText {
    private ShieldText() {}

    public static Component name(int order) {
        var result = Component.empty();
        while (order >= 8) {
            var current = ShieldSpecialization.fromModel(order & 7);
            order >>>= 3;
            var next = ShieldSpecialization.fromModel(order & 7);
            // The first letter of each specialization is its exact color stop.
            append(result, "prefix.energy_shield." + current.id, current.nameColor, next.nameColor, false);
        }
        var last = ShieldSpecialization.fromModel(order);
        int start = order == 0 ? ShieldSpecialization.ENERGY_COLOR : last.nameColor;
        append(result, "item.energy_shield." + last.id, start, ShieldSpecialization.NORMAL.nameColor, true);
        return result;
    }

    private static void append(MutableComponent result, String key, int from, int to, boolean last) {
        String text = Component.translatable(key).getString();
        int length = text.codePointCount(0, text.length());
        int steps = Math.max(1, last ? length - 1 : length);
        for (int i = 0, pos = 0; pos < text.length(); i++) {
            int end = pos + Character.charCount(text.codePointAt(pos));
            int color = lerpColor(from, to, (double)i / steps);
            result.append(Component.literal(text.substring(pos, end))
                    .withStyle(Style.EMPTY.withColor(TextColor.fromRgb(color))));
            pos = end;
        }
    }

    static int lerpColor(int from, int to, double t) {
        t = net.minecraft.util.Mth.clamp(t, 0.0, 1.0);
        int r = (int) Math.round(((from >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = (int) Math.round(((from >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = (int) Math.round((from & 255) * (1 - t) + (to & 255) * t);
        return r << 16 | g << 8 | b;
    }
}
