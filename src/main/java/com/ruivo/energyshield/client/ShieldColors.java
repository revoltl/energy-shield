package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/** One continuously interpolated palette for the entire fused shell, ring and item. */
record ShieldColors(int low, int mid, int high) {
    static int model(ItemStack stack) {
        int order = ShieldSpecialization.order(stack);
        return order < 8 ? order : 7;
    }

    static void register(RegisterColorHandlersEvent.Item event) {
        event.register((stack, layer) -> {
            if (layer != 1) return -1;
            int order = ShieldSpecialization.order(stack);
            if (order < 8) return -1;
            var world = Minecraft.getInstance().level;
            var colors = sample(order, world == null ? net.minecraft.Util.getMillis() / 50.0 : world.getGameTime());
            return 0xff000000 | blend(colors.mid, colors.high, .23f);
        }, EnergyShieldMod.SHIELD.get());
    }

    static ShieldColors sample(int order, double now) {
        int count = ShieldSpecialization.size(order);
        var first = ShieldSpecialization.fromModel(order & 7);
        if (count <= 1) return new ShieldColors(first.base, first.accent, first.highlight);
        int period = ClientConfig.SPEC.isLoaded() ? ClientConfig.COLOR_PERIOD.get() : 120;
        float phase = (float)((now % period) / period);
        if (count == 6) {
            return new ShieldColors(Mth.hsvToRgb(phase, .95f, .65f), Mth.hsvToRgb(phase, .83f, 1f),
                    Mth.hsvToRgb(phase, .28f, 1f));
        }
        float position = phase * count;
        int index = (int)position;
        var a = ShieldSpecialization.fromModel(order >>> (3 * index) & 7);
        var b = ShieldSpecialization.fromModel(order >>> (3 * ((index + 1) % count)) & 7);
        float t = position - index;
        t = t * t * (3 - 2 * t);
        return new ShieldColors(blend(a.base, b.base, t), blend(a.accent, b.accent, t), blend(a.highlight, b.highlight, t));
    }

    private static int blend(int a, int b, float t) {
        int rgb = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int x = a >> shift & 255, y = b >> shift & 255;
            rgb |= Math.round(x + (y - x) * t) << shift;
        }
        return rgb;
    }
}
