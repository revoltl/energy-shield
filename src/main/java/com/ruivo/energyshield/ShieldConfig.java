package com.ruivo.energyshield;

import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

/** 全局规则配置：护盾数值、恢复方式、反弹方式与附魔系数。界面标签由语言文件提供。 */
public final class ShieldConfig {
    public static final String FILE_NAME = "energy_shield-common.toml";
    public enum RegenMode implements TranslatableEnum {
        PERCENT, FLAT;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("energy_shield.configuration.regenMode." + name().toLowerCase(Locale.ROOT));
        }
    }

    public enum ReflectCostMode implements TranslatableEnum {
        FLAT, PERCENT;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("energy_shield.configuration.reflectCostMode." + name().toLowerCase(Locale.ROOT));
        }
    }

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    // 基础
    public static final ModConfigSpec.DoubleValue CAPACITY;
    public static final ModConfigSpec.DoubleValue ABSORPTION_PERCENT;
    public static final ModConfigSpec.IntValue INVULNERABILITY_TICKS;
    // 恢复
    public static final ModConfigSpec.EnumValue<RegenMode> REGEN_MODE;
    public static final ModConfigSpec.DoubleValue REGEN_PERCENT_PER_SECOND;
    public static final ModConfigSpec.DoubleValue REGEN_FLAT_PER_SECOND;
    public static final ModConfigSpec.BooleanValue ACCELERATION_ENABLED;
    public static final ModConfigSpec.DoubleValue ACCELERATION_START_PERCENT;
    public static final ModConfigSpec.DoubleValue ACCELERATION_RAMP_PER_SECOND;
    public static final ModConfigSpec.DoubleValue ACCELERATION_MAX_PERCENT;
    public static final ModConfigSpec.DoubleValue RECHARGE_DELAY_SECONDS;
    public static final ModConfigSpec.DoubleValue BREAK_DELAY_SECONDS;
    // 弹射物
    public static final ModConfigSpec.BooleanValue REFLECT_PROJECTILES;
    public static final ModConfigSpec.EnumValue<ReflectCostMode> REFLECT_COST_MODE;
    public static final ModConfigSpec.DoubleValue REFLECT_FLAT_COST;
    public static final ModConfigSpec.DoubleValue REFLECT_PERCENT_COST;
    // 附魔系数
    public static final ModConfigSpec.DoubleValue UNBREAKING_EXPONENT_PER_LEVEL;
    public static final ModConfigSpec.DoubleValue PROTECTION_PER_LEVEL;
    public static final ModConfigSpec.DoubleValue SPECIALIZED_PROTECTION_PER_LEVEL;
    public static final ModConfigSpec.DoubleValue EFFICIENCY_BONUS_PER_LEVEL;
    public static final ModConfigSpec.DoubleValue THORNS_REFLECT_PER_LEVEL;
    public static final ModConfigSpec.BooleanValue THORNS_ENERGY_COST_ENABLED;

    // 机动能力
    public static final ModConfigSpec.BooleanValue FUSION_ENABLED;
    public static final ModConfigSpec.IntValue FUSION_LIMIT;
    public static final ModConfigSpec.BooleanValue PREFER_TIDE;

    public static final ModConfigSpec.IntValue IMPACT_DASH_COOLDOWN_TICKS;
    public static final ModConfigSpec.IntValue IMPACT_GLIDE_COOLDOWN_TICKS;
    public static final ModConfigSpec.IntValue TIDE_SURGE_COOLDOWN_TICKS;
    public static final ModConfigSpec.IntValue TIDE_GLIDE_COOLDOWN_TICKS;
    public static final ModConfigSpec.IntValue STORM_GLIDE_COOLDOWN_TICKS;

    public static final ModConfigSpec SPEC;

    static {
        B.translation("energy_shield.configuration.basic").push("basic");
        CAPACITY = B.comment("未附魔时的护盾上限（点）。耐久附魔以它为底数按幂函数放大。")
                .translation("energy_shield.configuration.capacity")
                .defineInRange("capacity", 100.0, 1.0, 1000000.0);
        ABSORPTION_PERCENT = B.comment("护盾承担来袭伤害的比例（%）。剩余部分照常伤害本体。")
                .translation("energy_shield.configuration.absorptionPercent")
                .defineInRange("absorptionPercent", 100.0, 0.0, 100.0);
        INVULNERABILITY_TICKS = B.comment("护盾吸收伤害后给予佩戴者的无敌帧时长（游戏刻，20 刻为 1 秒）。0 表示没有无敌帧，可用来规避史莱姆等多段贴身伤害。")
                .translation("energy_shield.configuration.invulnerabilityTicks")
                .defineInRange("invulnerabilityTicks", 10, 0, 200);
        B.pop();

        B.translation("energy_shield.configuration.recovery").push("recovery");
        REGEN_MODE = B.comment("恢复方式：按有效上限的百分比，或按固定点数。")
                .translation("energy_shield.configuration.regenMode")
                .defineEnum("regenMode", RegenMode.PERCENT);
        REGEN_PERCENT_PER_SECOND = B.comment("每秒回复有效上限的百分比（%），仅在按百分比模式生效。")
                .translation("energy_shield.configuration.regenPercentPerSecond")
                .defineInRange("regenPercentPerSecond", 1.0, 0.0, 100000.0);
        REGEN_FLAT_PER_SECOND = B.comment("每秒回复的点数，仅在按固定点数模式生效。")
                .translation("energy_shield.configuration.regenFlatPerSecond")
                .defineInRange("regenFlatPerSecond", 1.0, 0.0, 1000000.0);
        ACCELERATION_ENABLED = B.comment("开启后回复速度从起始倍率逐步上升，受击或破盾后重新计算。")
                .translation("energy_shield.configuration.accelerationEnabled")
                .define("accelerationEnabled", true);
        ACCELERATION_START_PERCENT = B.comment("开始回复时的速度倍率（%）。")
                .translation("energy_shield.configuration.accelerationStartPercent")
                .defineInRange("accelerationStartPercent", 0.0, 0.0, 10000.0);
        ACCELERATION_RAMP_PER_SECOND = B.comment("连续回复时每秒提升的速度倍率（%）。")
                .translation("energy_shield.configuration.accelerationRampPerSecond")
                .defineInRange("accelerationRampPerSecond", 5.0, 0.0, 10000.0);
        ACCELERATION_MAX_PERCENT = B.comment("速度倍率的上限（%），高于 100 时回复会越来越快。")
                .translation("energy_shield.configuration.accelerationMaxPercent")
                .defineInRange("accelerationMaxPercent", 400.0, 0.0, 10000.0);
        RECHARGE_DELAY_SECONDS = B.comment("受击或消耗护盾后到开始回复的等待时间（秒）。")
                .translation("energy_shield.configuration.rechargeDelaySeconds")
                .defineInRange("rechargeDelaySeconds", 5.0, 0.0, 3600.0);
        BREAK_DELAY_SECONDS = B.comment("护盾耗尽后到开始回复的等待时间（秒），覆盖上一条。")
                .translation("energy_shield.configuration.breakDelaySeconds")
                .defineInRange("breakDelaySeconds", 10.0, 0.0, 3600.0);
        B.pop();

        B.translation("energy_shield.configuration.projectile").push("projectile");
        REFLECT_PROJECTILES = B.comment("反弹来袭的箭矢、火球与潜影贝导弹。")
                .translation("energy_shield.configuration.reflectProjectiles")
                .define("reflectProjectiles", true);
        REFLECT_COST_MODE = B.comment("反弹消耗的计算方式：固定点数，或有效上限的百分比。")
                .translation("energy_shield.configuration.reflectCostMode")
                .defineEnum("reflectCostMode", ReflectCostMode.FLAT);
        REFLECT_FLAT_COST = B.comment("每次反弹消耗的点数，仅在固定点数模式生效。")
                .translation("energy_shield.configuration.reflectFlatCost")
                .defineInRange("reflectFlatCost", 5.0, 0.0, 1000000.0);
        REFLECT_PERCENT_COST = B.comment("每次反弹消耗有效上限的百分比（%），仅在百分比模式生效。")
                .translation("energy_shield.configuration.reflectPercentCost")
                .defineInRange("reflectPercentCost", 5.0, 0.0, 100.0);
        B.pop();

        B.translation("energy_shield.configuration.enchant").push("enchant");
        UNBREAKING_EXPONENT_PER_LEVEL = B.comment("耐久每级增加的指数：有效上限 = 护盾上限 ^ (1 + 等级 × 该值)。")
                .translation("energy_shield.configuration.unbreakingExponentPerLevel")
                .defineInRange("unbreakingExponentPerLevel", 0.10, 0.0, 2.0);
        PROTECTION_PER_LEVEL = B.comment("普通保护每级减少的扣盾比例，对所有伤害生效。")
                .translation("energy_shield.configuration.protectionPerLevel")
                .defineInRange("protectionPerLevel", 0.05, 0.0, 1.0);
        SPECIALIZED_PROTECTION_PER_LEVEL = B.comment("特化保护（火焰保护、爆炸保护、弹射物保护、摔落缓冲）每级减少的扣盾比例，只在对口伤害类型上计入；与普通保护及彼此重叠时等级相加，结果低于 0 时按负扣盾回复护盾。")
                .translation("energy_shield.configuration.specializedProtectionPerLevel")
                .defineInRange("specializedProtectionPerLevel", 0.10, 0.0, 1.0);
        EFFICIENCY_BONUS_PER_LEVEL = B.comment("效率每级使基础恢复量乘以 (1 + 等级 × 该值)，百分比与固定点数两种恢复方式都生效。")
                .translation("energy_shield.configuration.efficiencyBonusPerLevel")
                .defineInRange("efficiencyBonusPerLevel", 0.10, 0.0, 10.0);
        THORNS_REFLECT_PER_LEVEL = B.comment("荆棘每级反弹被护盾吸收的近战伤害比例。")
                .translation("energy_shield.configuration.thornsReflectPerLevel")
                .defineInRange("thornsReflectPerLevel", 0.15, 0.0, 10.0);
        THORNS_ENERGY_COST_ENABLED = B.comment("开启后荆棘反弹会额外按反弹量消耗护盾。")
                .translation("energy_shield.configuration.thornsEnergyCostEnabled")
                .define("thornsEnergyCostEnabled", false);
        B.pop();

        B.translation("energy_shield.configuration.mobility").push("mobility");
        IMPACT_DASH_COOLDOWN_TICKS = cooldown("impactDashCooldownTicks", 10, "冲击护盾冲刺");
        IMPACT_GLIDE_COOLDOWN_TICKS = cooldown("impactGlideCooldownTicks", 10, "冲击护盾鞘翅加速");
        TIDE_SURGE_COOLDOWN_TICKS = cooldown("tideSurgeCooldownTicks", 10, "洋流护盾雨中激流");
        TIDE_GLIDE_COOLDOWN_TICKS = cooldown("tideGlideCooldownTicks", 10, "洋流护盾鞘翅加速");
        STORM_GLIDE_COOLDOWN_TICKS = cooldown("stormGlideCooldownTicks", 5, "风暴护盾鞘翅加速");
        B.pop();

        B.translation("energy_shield.configuration.fusion").push("fusion");
        FUSION_ENABLED = B.comment("允许在铁砧上组合不同特化，不影响普通护盾合并附魔。")
                .translation("energy_shield.configuration.fusionEnabled").define("fusionEnabled", false);
        FUSION_LIMIT = B.comment("限制新融合的不同特化数量，不影响已有附魔。")
                .translation("energy_shield.configuration.fusionLimit").defineInRange("fusionLimit", 6, 1, 6);
        PREFER_TIDE = B.comment("同时拥有冲击和激流时，露天雨中双击优先激流。")
                .translation("energy_shield.configuration.preferTide").define("preferTide", true);
        B.pop();

        SPEC = B.build();
    }

    private static ModConfigSpec.IntValue cooldown(String key, int ticks, String label) {
        return B.comment(label + "冷却时间（游戏刻，20 刻为 1 秒）。0 表示无额外冷却。")
                .translation("energy_shield.configuration." + key)
                .defineInRange(key, ticks, 0, 72000);
    }

    private ShieldConfig() {}
}
