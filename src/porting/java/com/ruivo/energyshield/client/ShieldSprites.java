package com.ruivo.energyshield.client;

import com.mojang.serialization.MapCodec;
import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.renderer.texture.atlas.SpriteSourceType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent;

/** Rebuild all six animated sprites from the active pack's base strip on atlas reload. */
final class ShieldSprites implements SpriteSource {
    private static SpriteSourceType type;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, path);
    }

    static void register(RegisterSpriteSourceTypesEvent event) {
        type = new SpriteSourceType(MapCodec.unit(new ShieldSprites()));
        event.register(id("variants"), type);
    }

    static void properties(FMLClientSetupEvent event) {
        event.enqueueWork(() -> ItemProperties.register(EnergyShieldMod.SHIELD.get(), id("specialization"),
                (stack, world, entity, seed) -> ShieldSpecialization.resolve(stack).model));
    }

    @Override public SpriteSourceType type() { return type; }

    @Override public void run(ResourceManager manager, Output output) {
        var base = manager.getResource(id("textures/item/energy_shield_base.png"));
        if (base.isEmpty()) return;
        for (var palette : ShieldSpecialization.values()) {
            if (palette == ShieldSpecialization.NORMAL) continue;
            var target = id("item/specialization/" + palette.id);
            if (manager.getResource(TEXTURE_ID_CONVERTER.idToFile(target)).isPresent()) continue;
            output.add(target, loader -> {
                var sprite = loader.loadSprite(target, base.get());
                if (sprite == null) return null;
                var image = sprite.getOriginalImage();
                for (int y = 0; y < image.getHeight(); y++) {
                    for (int x = 0; x < image.getWidth(); x++) {
                        int abgr = image.getPixelRGBA(x, y);
                        if ((abgr >>> 24) == 0) continue;
                        int rgb = gradient(palette, abgr);
                        image.setPixelRGBA(x, y, (abgr & 0xff000000) | (Integer.reverseBytes(rgb) >>> 8));
                    }
                }
                return sprite;
            });
        }
    }

    // Preserve the base animation's warm/cool regions independently from pixel brightness.
    private static int gradient(ShieldSpecialization palette, int abgr) {
        int r = abgr & 255, g = (abgr >>> 8) & 255, b = (abgr >>> 16) & 255;
        int warm = switch (palette) {
            case IMPACT -> 0xFF7309;
            case TIDE -> 0x00F578;
            case FLAME -> 0xFF1C25;
            case STORM -> 0xF152FF;
            case LIGHTNING -> 0x2250FF;
            case FROST -> 0xF5FFFF;
            default -> palette.accent;
        };
        int cool = switch (palette) {
            case IMPACT -> 0xFFF546;
            case TIDE -> 0x008CFF;
            case FLAME -> 0xFFB20D;
            case STORM -> 0x6231FF;
            case LIGHTNING -> 0x00EEFF;
            case FROST -> 0x42B6FF;
            default -> palette.base;
        };
        float side = Math.clamp(.5f + (r-b)/210f, 0f, 1f);
        int hue = mix(cool, warm, side*side*(3-2*side));
        int peak = Math.max(r, Math.max(g,b));
        float brightness = Math.clamp((peak-30)/195f, 0f, 1f);
        int shaded = mix(0x080B22, hue, brightness);
        float gleam = Math.clamp((Math.min(r,Math.min(g,b))-85)/165f, 0f, 1f);
        return mix(shaded, 0xFFFFFF, gleam);
    }

    private static int mix(int a, int b, float t) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int start = (a >> shift) & 255;
            result |= Math.round(start + (((b >> shift) & 255) - start) * t) << shift;
        }
        return result;
    }
}
