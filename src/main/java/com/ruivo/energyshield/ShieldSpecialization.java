package com.ruivo.energyshield;

import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

/** Model numbers also identify the ordered specializations on a fused stack. */
public enum ShieldSpecialization {
    IMPACT("impact", Enchantments.PUNCH, 1, 0xFFDF36, 0x853B06, 0xFFAA00, 0xFFDF28, 0xFFFAC4),
    TIDE("tide", Enchantments.RIPTIDE, 2, 0x24F99A, 0x003D42, 0x00A579, 0x19F19B, 0xACFFDB),
    FLAME("flame", Enchantments.FIRE_ASPECT, 3, 0xFF503C, 0x61051B, 0xED1422, 0xFF4510, 0xFFCD4D),
    STORM("storm", Enchantments.WIND_BURST, 4, 0xD787FF, 0x420585, 0x8D28F8, 0xD46AFF, 0xF9D9FF),
    LIGHTNING("lightning", Enchantments.CHANNELING, 5, 0x498BFF, 0x0B1398, 0x1434E7, 0x216AFF, 0x8DEBFF),
    FROST("frost", Enchantments.FROST_WALKER, 6, 0xDAFAFF, 0x3098C6, 0x96ECFF, 0xD9FAFF, 0xFFFFFF),
    NORMAL("energy_shield", null, 0, 0xFF9E3D, 0, 0, 0, 0);

    public static final int ENERGY_COLOR = 0x33D6FF;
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

    public int level(ItemStack stack) {
        return this == NORMAL ? 0 : ShieldStats.level(stack, key);
    }

    // Six 3-bit model numbers, leftmost first in the low bits. Single shields keep their old ID.
    public static final String ORDER_TAG = "energy_shield_order";

    public static boolean contains(int order, ShieldSpecialization type) {
        for (; order > 0; order >>>= 3) if ((order & 7) == type.model) return true;
        return false;
    }

    public static int size(int order) {
        return (34 - Integer.numberOfLeadingZeros(order)) / 3;
    }

    static int append(int left, int right) {
        for (; right > 0; right >>>= 3) {
            var type = fromModel(right & 7);
            if (type != NORMAL && !contains(left, type)) left |= type.model << (3 * size(left));
        }
        return left;
    }

    /** Enchantments are authoritative. Ignore stale tags and append command-added types deterministically. */
    public static int order(ItemStack stack) {
        int available = 0;
        for (var type : ORDER) if (type.level(stack) > 0) available = append(available, type.model);
        if (available < 8) return available;
        int result = 0;
        for (int saved = ShieldData.tag(stack).getInt(ORDER_TAG); saved > 0; saved >>>= 3) {
            var type = fromModel(saved & 7);
            if (contains(available, type)) result = append(result, type.model);
        }
        return append(result, available);
    }

    public static ShieldSpecialization resolve(ItemStack stack) {
        return fromModel(order(stack) & 7);
    }

    public static String subtype(ItemStack stack) {
        int order = order(stack);
        return order < 8 ? fromModel(order).id : "fusion_" + order;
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
