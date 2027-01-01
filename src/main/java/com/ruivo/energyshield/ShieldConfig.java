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


    public static final Growth IMPACT_DISTANCE;
    public static final Growth IMPACT_DAMAGE;
    public static final Growth IMPACT_KNOCKBACK;
    public static final ModConfigSpec.DoubleValue IMPACT_GLIDE_FACTOR;
    public static final ModConfigSpec.IntValue IMPACT_REFUND;

    public static final Growth TIDE_DISTANCE;
    public static final Growth TIDE_SPEED;
    public static final Growth TIDE_DAMAGE;
    public static final ModConfigSpec.IntValue TIDE_INTERVAL;
    public static final ModConfigSpec.DoubleValue TIDE_GLIDE_FACTOR;

    public static final Count STORM_JUMPS;
    public static final Growth STORM_LIFT;
    public static final Growth STORM_BOOST;
    public static final ModConfigSpec.DoubleValue STORM_DROP;
    public static final Growth STORM_DAMAGE;
    public static final ModConfigSpec.DoubleValue STORM_FALL_FACTOR;
    public static final ModConfigSpec.DoubleValue STORM_GLIDE_FACTOR;
    public static final Growth STORM_DAMAGE_CAP;
    public static final ModConfigSpec.DoubleValue STORM_BOUNCE;
    public static final Growth STORM_RADIUS;
    public static final Growth STORM_KNOCKBACK;
    public static final ModConfigSpec.IntValue STORM_INTERVAL;

    public static final ModConfigSpec.IntValue FLAME_CAPACITY;
    public static final ModConfigSpec.DoubleValue FLAME_MULTIPLIER;
    public static final ModConfigSpec.IntValue FLAME_DELAY;
    public static final ModConfigSpec.IntValue FLAME_INTERVAL;
    public static final ModConfigSpec.DoubleValue FLAME_DECAY;
    public static final Count FLAME_BURN;
    public static final Growth FLAME_DAMAGE;
    public static final Growth FLAME_RADIUS;

    public static final ModConfigSpec.IntValue LIGHTNING_CAPACITY;
    public static final Growth LIGHTNING_DAMAGE;
    public static final Growth LIGHTNING_BURST;
    public static final Growth LIGHTNING_RADIUS;
    public static final ModConfigSpec.IntValue LIGHTNING_HOPS;
    public static final ModConfigSpec.IntValue LIGHTNING_INTERVAL;
    public static final ModConfigSpec.DoubleValue LIGHTNING_GAIN;
    public static final ModConfigSpec.DoubleValue LIGHTNING_REFLECT;

    public static final Count FROST_GAIN;
    public static final ModConfigSpec.IntValue FROST_DELAY;
    public static final ModConfigSpec.IntValue FROST_DECAY;
    public static final Count FROST_SLOW;
    public static final ModConfigSpec.IntValue FROST_SLOW_CAP;
    public static final ModConfigSpec.IntValue FROST_DURATION;
    public static final Count FROST_FREEZE;
    public static final Growth FROST_DAMAGE;
    public static final ModConfigSpec.IntValue FROST_INTERVAL;
    public static final ModConfigSpec.IntValue FROST_DAMAGE_TIME;
    public static final Growth FROST_BURST;
    public static final Growth FROST_RADIUS;

    public static final java.util.List<String> SPECIALIZATIONS = java.util.List.of(
            "impact", "tide", "storm", "flame", "lightning", "frost");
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

        IMPACT_DISTANCE = new Growth(decimal("impactDistanceBase", 2.0, 0, 128, "基础冲刺距离（格）"),
                decimal("impactDistancePerLevel", 2.0, 0, 128, "每级冲刺距离（格）"), 128);
        IMPACT_DAMAGE = new Growth(decimal("impactDamageBase", 1.0, 0, 10000, "基础冲撞伤害"),
                decimal("impactDamagePerLevel", 3.0, 0, 10000, "每级冲撞伤害"), 10000);
        IMPACT_KNOCKBACK = new Growth(decimal("impactKnockbackBase", 0.3, 0, 8, "基础冲撞击退"),
                decimal("impactKnockbackPerLevel", 0.3, 0, 8, "每级冲撞击退"), 8);
        IMPACT_GLIDE_FACTOR = decimal("impactGlideFactor", 0.75, 0, 8, "鞘翅加速倍率");
        IMPACT_REFUND = whole("impactRefund", 10, 0, 72000, "首次命中返还冷却（刻）");

        TIDE_DISTANCE = new Growth(decimal("tideDistanceBase", 4.0, 0, 128, "基础雨中激流距离（格）"),
                decimal("tideDistancePerLevel", 4.0, 0, 128, "每级雨中激流距离（格）"), 128);
        TIDE_SPEED = new Growth(decimal("tideSpeedBase", 0.3, 0, 8, "基础游泳速度（格每刻）"),
                decimal("tideSpeedPerLevel", 0.3, 0, 8, "每级游泳速度（格每刻）"), 8);
        TIDE_DAMAGE = new Growth(decimal("tideDamageBase", 6.0, 0, 10000, "基础激流碰撞伤害"),
                decimal("tideDamagePerLevel", 0.0, 0, 10000, "每级激流碰撞伤害"), 10000);
        TIDE_INTERVAL = whole("tideInterval", 12, 1, 1200, "游泳重复命中间隔（刻）");
        TIDE_GLIDE_FACTOR = decimal("tideGlideFactor", 0.75, 0, 8, "鞘翅加速倍率");

        STORM_JUMPS = new Count(whole("stormJumpsBase", 0, 0, 256, "基础额外跳跃次数"),
                whole("stormJumpsPerLevel", 1, 0, 256, "每级额外跳跃次数"), 256);
        STORM_LIFT = new Growth(decimal("stormLiftBase", 0.45, 0, 8, "基础跳跃力度"),
                decimal("stormLiftPerLevel", 0.06, 0, 8, "每级跳跃力度"), 8);
        STORM_BOOST = new Growth(decimal("stormBoostBase", 0.6, 0, 8, "基础鞘翅加速力度"),
                decimal("stormBoostPerLevel", 0.2, 0, 8, "每级鞘翅加速力度"), 8);
        STORM_DROP = decimal("stormDrop", 1.5, 0, 256, "踩踏触发高度（格）");
        STORM_DAMAGE = new Growth(decimal("stormDamageBase", 2.0, 0, 10000, "基础踩踏起始伤害"),
                decimal("stormDamagePerLevel", 2.0, 0, 10000, "每级踩踏起始伤害"), 10000);
        STORM_FALL_FACTOR = decimal("stormFallFactor", 0.25, 0, 100, "摔落伤害系数");
        STORM_GLIDE_FACTOR = decimal("stormGlideFactor", 2.0, 0, 100, "滑翔撞击伤害系数");
        STORM_DAMAGE_CAP = new Growth(decimal("stormDamageCapBase", 8.0, 0, 10000, "基础踩踏伤害上限"),
                decimal("stormDamageCapPerLevel", 8.0, 0, 10000, "每级踩踏伤害上限"), 10000);
        STORM_BOUNCE = decimal("stormBounce", 1.0, 0, 16, "弹起高度倍率");
        STORM_RADIUS = new Growth(decimal("stormRadiusBase", 2.0, 0, 24, "基础击退半径（格）"),
                decimal("stormRadiusPerLevel", 1.0, 0, 24, "每级击退半径（格）"), 24);
        STORM_KNOCKBACK = new Growth(decimal("stormKnockbackBase", 0.7, 0, 8, "基础范围击退力度"),
                decimal("stormKnockbackPerLevel", 0.2, 0, 8, "每级范围击退力度"), 8);
        STORM_INTERVAL = whole("stormInterval", 7, 0, 1200, "踩踏冷却（刻）");

        FLAME_CAPACITY = whole("flameCapacity", 12, 1, 100000, "蓄能需求");
        FLAME_MULTIPLIER = decimal("flameMultiplier", 2.0, 0, 100, "火焰伤害蓄能倍率");
        FLAME_DELAY = whole("flameDelay", 100, 0, 72000, "热量衰减延迟（刻）");
        FLAME_INTERVAL = whole("flameInterval", 10, 1, 72000, "热量衰减间隔（刻）");
        FLAME_DECAY = decimal("flameDecay", 1.0, 0, 100000, "每次衰减热量");
        FLAME_BURN = new Count(whole("flameBurnBase", 40, 0, 72000, "基础点燃时间（刻）"),
                whole("flameBurnPerLevel", 40, 0, 72000, "每级点燃时间（刻）"), 72000);
        FLAME_DAMAGE = new Growth(decimal("flameDamageBase", 6.0, 0, 10000, "基础爆发伤害"),
                decimal("flameDamagePerLevel", 3.0, 0, 10000, "每级爆发伤害"), 10000);
        FLAME_RADIUS = new Growth(decimal("flameRadiusBase", 3.0, 0, 24, "基础爆发半径（格）"),
                decimal("flameRadiusPerLevel", 1.0, 0, 24, "每级爆发半径（格）"), 24);

        LIGHTNING_CAPACITY = whole("lightningCapacity", 12, 1, 100000, "蓄能需求");
        LIGHTNING_DAMAGE = new Growth(decimal("lightningDamageBase", 3.0, 0, 10000, "基础雷击反击伤害"),
                decimal("lightningDamagePerLevel", 2.0, 0, 10000, "每级雷击反击伤害"), 10000);
        LIGHTNING_BURST = new Growth(decimal("lightningBurstBase", 4.0, 0, 10000, "基础光环伤害"),
                decimal("lightningBurstPerLevel", 2.0, 0, 10000, "每级光环伤害"), 10000);
        LIGHTNING_RADIUS = new Growth(decimal("lightningRadiusBase", 4.0, 0, 24, "基础光环及传递半径（格）"),
                decimal("lightningRadiusPerLevel", 1.0, 0, 24, "每级光环及传递半径（格）"), 24);
        LIGHTNING_HOPS = whole("lightningHops", 3, 1, 8, "连锁次数（含首次）");
        LIGHTNING_INTERVAL = whole("lightningInterval", 10, 1, 72000, "雷雨蓄能间隔（刻）");
        LIGHTNING_GAIN = decimal("lightningGain", 1.0, 0, 100000, "雷雨每次蓄能");
        LIGHTNING_REFLECT = decimal("lightningReflect", 6.0, 0, 100000, "弹射物反弹蓄能");

        FROST_GAIN = new Count(whole("frostGainBase", 30, 0, 100, "基础寒意积累"),
                whole("frostGainPerLevel", 10, 0, 100, "每级寒意积累"), 100);
        FROST_DELAY = whole("frostDelay", 80, 0, 72000, "寒意衰减延迟（刻）");
        FROST_DECAY = whole("frostDecay", 1, 1, 100, "每刻衰减寒意");
        FROST_SLOW = new Count(whole("frostSlowBase", 0, 0, 16, "基础缓慢等级"),
                whole("frostSlowPerLevel", 1, 0, 16, "每级缓慢等级"), 16);
        FROST_SLOW_CAP = whole("frostSlowCap", 4, 0, 16, "缓慢等级上限");
        FROST_DURATION = whole("frostDuration", 40, 0, 72000, "缓慢持续时间（刻）");
        FROST_FREEZE = new Count(whole("frostFreezeBase", 60, 0, 72000, "基础冰封时间（刻）"),
                whole("frostFreezePerLevel", 30, 0, 72000, "每级冰封时间（刻）"), 72000);
        FROST_DAMAGE = new Growth(decimal("frostDamageBase", 0.0, 0, 10000, "基础每次霜冻伤害"),
                decimal("frostDamagePerLevel", 0.5, 0, 10000, "每级每次霜冻伤害"), 10000);
        FROST_INTERVAL = whole("frostInterval", 20, 1, 72000, "霜冻伤害间隔（刻）");
        FROST_DAMAGE_TIME = whole("frostDamageTime", 40, 0, 72000, "霜冻伤害持续时间（刻）");
        FROST_BURST = new Growth(decimal("frostBurstBase", 1.0, 0, 10000, "基础破盾伤害"),
                decimal("frostBurstPerLevel", 1.0, 0, 10000, "每级破盾伤害"), 10000);
        FROST_RADIUS = new Growth(decimal("frostRadiusBase", 3.0, 0, 24, "基础破盾半径（格）"),
                decimal("frostRadiusPerLevel", 1.0, 0, 24, "每级破盾半径（格）"), 24);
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

    /** Growth uses the actual enchantment level. Cap the result as well as each input. */
    public record Growth(ModConfigSpec.DoubleValue base, ModConfigSpec.DoubleValue perLevel, double cap) {
        public double at(int level) {
            return Math.min(cap, base.get() + perLevel.get() * level);
        }
    }

    public record Count(ModConfigSpec.IntValue base, ModConfigSpec.IntValue perLevel, int cap) {
        public int at(int level) {
            return (int)Math.min(cap, base.get() + (long)perLevel.get() * level);
        }
    }

    private static ModConfigSpec.IntValue whole(String key, int value, int min, int max, String comment) {
        return B.comment(comment).translation("energy_shield.configuration." + key).defineInRange(key, value, min, max);
    }

    private static ModConfigSpec.DoubleValue decimal(String key, double value, double min, double max, String comment) {
        return B.comment(comment).translation("energy_shield.configuration." + key).defineInRange(key, value, min, max);
    }

    private ShieldConfig() {}
}
