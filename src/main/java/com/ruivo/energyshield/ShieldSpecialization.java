package com.ruivo.energyshield;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Declaration order is the stable priority for command-made stacks. Never rewrite their components. */
public enum ShieldSpecialization {
    IMPACT("impact", Enchantments.PUNCH, 1, 0xFFDF36, 0x853B06, 0xFFAA00, 0xFFDF28, 0xFFFAC4),
    TIDE("tide", Enchantments.RIPTIDE, 2, 0x24F99A, 0x003D42, 0x00A579, 0x19F19B, 0xACFFDB),
    FLAME("flame", Enchantments.FIRE_ASPECT, 3, 0xFF503C, 0x61051B, 0xED1422, 0xFF4510, 0xFFCD4D),
    STORM("storm", Enchantments.WIND_BURST, 4, 0xD787FF, 0x420585, 0x8D28F8, 0xD46AFF, 0xF9D9FF),
    LIGHTNING("lightning", Enchantments.CHANNELING, 5, 0x498BFF, 0x0B1398, 0x1434E7, 0x216AFF, 0x8DEBFF),
    FROST("frost", Enchantments.FROST_WALKER, 6, 0xDAFAFF, 0x3098C6, 0x96ECFF, 0xD9FAFF, 0xFFFFFF),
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
