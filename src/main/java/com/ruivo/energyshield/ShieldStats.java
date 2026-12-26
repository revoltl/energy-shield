package com.ruivo.energyshield;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * 附魔与配置共同决定的护盾数值。读取物品自带的附魔组件，不依赖注册表查询，
 * 服务端结算与客户端提示都可以直接调用。
 */
public final class ShieldStats {
    private ShieldStats() {}

    public static int level(ItemStack stack, net.minecraft.resources.ResourceKey<Enchantment> key) {
        ItemEnchantments enchants = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (var entry : enchants.entrySet()) {
            if (entry.getKey().is(key)) return entry.getIntValue();
        }
        return 0;
    }

    /** 本模组的饰品可以接受的原版附魔白名单。 */
    public static boolean supports(Holder<Enchantment> enchantment) {
        return enchantment.is(Enchantments.PUNCH) || enchantment.is(Enchantments.RIPTIDE)
                || enchantment.is(Enchantments.FIRE_ASPECT) || enchantment.is(Enchantments.WIND_BURST)
                || enchantment.is(Enchantments.CHANNELING) || enchantment.is(Enchantments.FROST_WALKER)
                || enchantment.is(Enchantments.UNBREAKING) || enchantment.is(Enchantments.PROTECTION)
                || enchantment.is(Enchantments.FIRE_PROTECTION) || enchantment.is(Enchantments.BLAST_PROTECTION)
                || enchantment.is(Enchantments.PROJECTILE_PROTECTION) || enchantment.is(Enchantments.FEATHER_FALLING)
                || enchantment.is(Enchantments.EFFICIENCY) || enchantment.is(Enchantments.THORNS)
                || enchantment.is(Enchantments.BINDING_CURSE);
    }

    /** 有效护盾上限：护盾上限 ^ (1 + 耐久等级 × 指数增量)。 */
    public static double capacity(ItemStack stack) {
        return capacityWith(stack, ShieldConfig.CAPACITY.get(), ShieldConfig.UNBREAKING_EXPONENT_PER_LEVEL.get());
    }

    /**
     * 物品提示使用的有效上限。多人游戏中以服务端下发的规则快照为准，
     * 尚未收到快照时直接用本地配置。
     */
    public static double displayCapacity(ItemStack stack) {
        if (SyncedRules.present()) {
            return capacityWith(stack, SyncedRules.capacity(), SyncedRules.unbreakingExponent());
        }
        return capacity(stack);
    }

    private static double capacityWith(ItemStack stack, double base, double exponentPerLevel) {
        int lvl = level(stack, Enchantments.UNBREAKING);
        if (lvl <= 0) return base;
        double exponent = 1.0 + lvl * exponentPerLevel;
        return Math.pow(base, exponent);
    }

    public static double charge(ItemStack stack) {
        return ShieldData.charge(stack, capacity(stack));
    }

    /**
     * 保护系减耗比例：普通保护按自己的系数对所有伤害生效；
     * 火焰、爆炸、弹射物保护与摔落缓冲属于特化保护，只在对应伤害类型上按特化系数计入。
     * 返回值可以超过 1，此时扣盾为负，差额转为回复护盾。
     */
    public static double protectionReduction(ItemStack stack, DamageSource source) {
        double general = level(stack, Enchantments.PROTECTION) * ShieldConfig.PROTECTION_PER_LEVEL.get();
        int special = 0;
        if (source.is(DamageTypeTags.IS_FIRE)) special += level(stack, Enchantments.FIRE_PROTECTION);
        if (source.is(DamageTypeTags.IS_EXPLOSION)) special += level(stack, Enchantments.BLAST_PROTECTION);
        if (source.is(DamageTypeTags.IS_PROJECTILE)) special += level(stack, Enchantments.PROJECTILE_PROTECTION);
        if (source.is(DamageTypeTags.IS_FALL)) special += level(stack, Enchantments.FEATHER_FALLING);
        return general + special * ShieldConfig.SPECIALIZED_PROTECTION_PER_LEVEL.get();
    }

    /** 伤害扣盾系数 = 1 - 保护系减耗比例，可以为负。 */
    public static double protectionMultiplier(ItemStack stack, DamageSource source) {
        return 1.0 - protectionReduction(stack, source);
    }

    public static double reflectBaseCost(ItemStack stack) {
        return switch (ShieldConfig.REFLECT_COST_MODE.get()) {
            case FLAT -> ShieldConfig.REFLECT_FLAT_COST.get();
            case PERCENT -> capacity(stack) * ShieldConfig.REFLECT_PERCENT_COST.get() / 100.0;
        };
    }

    /** 弹射物保护属于特化保护，每级按特化系数减少反弹消耗，也可以降到负数转为回复。 */
    public static double reflectCostMultiplier(ItemStack stack) {
        return 1.0 - level(stack, Enchantments.PROJECTILE_PROTECTION) * ShieldConfig.SPECIALIZED_PROTECTION_PER_LEVEL.get();
    }

    /** 效率对基础恢复量的倍率：1 + 效率等级 × 系数。 */
    public static double efficiencyMultiplier(ItemStack stack) {
        return 1.0 + level(stack, Enchantments.EFFICIENCY) * ShieldConfig.EFFICIENCY_BONUS_PER_LEVEL.get();
    }

    public static double thornsRatio(ItemStack stack) {
        return level(stack, Enchantments.THORNS) * ShieldConfig.THORNS_REFLECT_PER_LEVEL.get();
    }

    public static boolean bound(ItemStack stack) {
        return level(stack, Enchantments.BINDING_CURSE) > 0;
    }

    public static Component tooltipChargeText(ItemStack stack) {
        double max = displayCapacity(stack);
        double value = ShieldData.charge(stack, max);
        return Component.translatable("tooltip.energy_shield.charge", (long) Math.ceil(value),
                (long) Math.ceil(max)).withStyle(value > 0 ? ChatFormatting.AQUA : ChatFormatting.RED);
    }
}
