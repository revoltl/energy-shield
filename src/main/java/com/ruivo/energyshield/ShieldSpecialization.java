package com.ruivo.energyshield;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Declaration order is the stable priority for command-made stacks. Never rewrite their components. */
public enum ShieldSpecialization {
    IMPACT("impact", Enchantments.PUNCH, 1),
    TIDE("tide", Enchantments.RIPTIDE, 2),
    FLAME("flame", Enchantments.FIRE_ASPECT, 3),
    STORM("storm", Enchantments.WIND_BURST, 4),
    LIGHTNING("lightning", Enchantments.CHANNELING, 5),
    FROST("frost", Enchantments.FROST_WALKER, 6),
    NORMAL("energy_shield", null, 0);

    private static final ShieldSpecialization[] ORDER = values();
    public final String id;
    public final ResourceKey<Enchantment> key;
    public final int model;

    ShieldSpecialization(String id, ResourceKey<Enchantment> key, int model) {
        this.id = id;
        this.key = key;
        this.model = model;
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
