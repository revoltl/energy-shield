package com.ruivo.energyshield;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Declaration order is the stable priority for command-made stacks. Never rewrite their components. */
public enum ShieldSpecialization {
    IMPACT("impact", Enchantments.PUNCH, 1, 0xFFAF32, 0x11344C, 0x16D9FF, 0xFFAF32, 0xFFFBCD),
    TIDE("tide", Enchantments.RIPTIDE, 2, 0x28FFDB, 0x062878, 0x0865CE, 0x10DDBB, 0xB4FFF9),
    FLAME("flame", Enchantments.FIRE_ASPECT, 3, 0xFF841B, 0x790E03, 0xFF3009, 0xFF991B, 0xFFF3A0),
    STORM("storm", Enchantments.WIND_BURST, 4, 0xA3B6FF, 0x252478, 0x494EFF, 0x09E5CB, 0xABFFF3),
    LIGHTNING("lightning", Enchantments.CHANNELING, 5, 0x649BFF, 0x14165F, 0x2246EA, 0x487DFF, 0xB1FAFF),
    FROST("frost", Enchantments.FROST_WALKER, 6, 0xB8F7FF, 0x236AFF, 0x65D7FF, 0xA1FFFF, 0xF4FFFF),
    NORMAL("energy_shield", null, 0, 0xFF9E3D, 0, 0, 0, 0);

    private static final ShieldSpecialization[] ORDER = values();
    public final String id;
    public final ResourceKey<Enchantment> key;
    public final int model;
    public final int nameColor, shadow, base, accent, highlight;

    public static ShieldSpecialization fromModel(int model) {
        return model >= 1 && model <= 6 ? ORDER[model - 1] : NORMAL;
    }

    ShieldSpecialization(String id, ResourceKey<Enchantment> key, int model, int nameColor, int shadow, int base, int accent, int highlight) {
        this.id = id;
        this.key = key;
        this.model = model;
        this.nameColor = nameColor;
        this.shadow = shadow;
        this.base = base;
        this.accent = accent;
        this.highlight = highlight;
    }

    public static ShieldSpecialization resolve(ItemStack stack) {
        for (var type : ORDER) {
            if (type != NORMAL && ShieldStats.level(stack, type.key) > 0) return type;
        }
        return NORMAL;
    }

    public static boolean special(Holder<Enchantment> enchantment) {
        for (var type : ORDER) if (type != NORMAL && enchantment.is(type.key)) return true;
        return false;
    }

    public ItemStack example(HolderLookup.Provider registries) {
        var stack = EnergyShieldMod.SHIELD.get().getDefaultInstance();
        if (this != NORMAL) {
            var h = registries.holderOrThrow(key);
            stack.enchant(h, h.value().getMaxLevel());
        }
        return stack;
    }
}
