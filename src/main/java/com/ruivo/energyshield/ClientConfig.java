package com.ruivo.energyshield;

import java.util.List;
import net.neoforged.neoforge.common.ModConfigSpec;

/** 客户端配置：护盾特效的显示与尺寸，每一名玩家本地生效。 */
public final class ClientConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public enum DisplayMode implements net.neoforged.neoforge.common.TranslatableEnum {
        ALWAYS, ON_HIT, HIDDEN;

        public net.minecraft.network.chat.Component getTranslatedName() {
            return net.minecraft.network.chat.Component.translatable("energy_shield.configuration.displayMode."
                    + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    public static final ModConfigSpec.EnumValue<DisplayMode> DISPLAY_MODE = B.comment("护盾显示模式。受击模式仍保留主动技能的瞬时特效。")
            .translation("energy_shield.configuration.displayMode").defineEnum("displayMode", DisplayMode.ALWAYS);
    public static final ModConfigSpec.IntValue HIT_DURATION = B.comment("最后一次受击后持续显示的游戏刻数。")
            .translation("energy_shield.configuration.hitDurationTicks").defineInRange("hitDurationTicks", 200, 0, 72000);
    public static final ModConfigSpec.IntValue FADE_DURATION = B.comment("受击显示结束后的淡出时间，0 为立即隐藏。")
            .translation("energy_shield.configuration.fadeDurationTicks").defineInRange("fadeDurationTicks", 10, 0, 1200);
    public static final ModConfigSpec.DoubleValue SHELL_OPACITY = opacity("shieldOpacity");
    public static final ModConfigSpec.DoubleValue RING_OPACITY = opacity("ringOpacity");
    public static final ModConfigSpec.DoubleValue EFFECT_OPACITY = opacity("effectOpacity");
    public static final ModConfigSpec.IntValue COLOR_PERIOD = B.comment("混合护盾完成一次颜色循环的游戏刻数。")
            .translation("energy_shield.configuration.colorPeriodTicks").defineInRange("colorPeriodTicks", 120, 1, 72000);

    private static ModConfigSpec.DoubleValue opacity(String key) {
        return B.translation("energy_shield.configuration." + key).defineInRange(key, 100.0, 0.0, 100.0);
    }

    public static final ModConfigSpec.BooleanValue SHOW_EFFECTS = B.comment("是否绘制护盾特效，关闭后仍然正常结算伤害与数值。")
            .translation("energy_shield.configuration.showEffects")
            .define("showEffects", true);
    public static final ModConfigSpec.BooleanValue SHOW_STATUS = B.comment("是否在快捷栏上方显示护盾数值。")
            .translation("energy_shield.configuration.showStatus")
            .define("showStatus", true);
    public static final ModConfigSpec.DoubleValue SHIELD_SCALE = B.comment("护盾球半径的倍率，1.0 为 1 格。")
            .translation("energy_shield.configuration.shieldScale")
            .defineInRange("shieldScale", 1.5, 0.4, 4.0);

    public static final ModConfigSpec.BooleanValue SHOW_GROUND_RING = B.comment("所有视角下显示护盾的光环和地面柔光。")
            .translation("energy_shield.configuration.showGroundRing")
            .define("showGroundRing", true);
    public static final ModConfigSpec.DoubleValue RING_SCALE = B.comment("光环半径以格为单位，独立于护盾大小。")
            .translation("energy_shield.configuration.ringScale")
            .defineInRange("ringScale", 1.5, 0.1, 6.0);
    public static final ModConfigSpec.DoubleValue RING_HEIGHT = B.comment("沿身体向上移动的格数。0 在脚下，站立时 0.95 经过球心。")
            .translation("energy_shield.configuration.ringHeightOffset")
            .defineInRange("ringHeightOffset", 0.0, -4.0, 4.0);
    public static final ModConfigSpec.DoubleValue RING_X = B.comment("绕身体左右轴旋转，调整光环的前后倾斜。")
            .translation("energy_shield.configuration.ringTiltX")
            .defineInRange("ringTiltX", 0.0, -180.0, 180.0);
    public static final ModConfigSpec.DoubleValue RING_Y = B.comment("倾斜后绕身体竖轴旋转。水平圆环单独调节此项时外观不变。")
            .translation("energy_shield.configuration.ringRotationY")
            .defineInRange("ringRotationY", 0.0, -180.0, 180.0);
    public static final ModConfigSpec.DoubleValue RING_Z = B.comment("绕身体前后轴旋转，调整光环的左右倾斜。")
            .translation("energy_shield.configuration.ringTiltZ")
            .defineInRange("ringTiltZ", 0.0, -180.0, 180.0);

    public static final ModConfigSpec.BooleanValue HIDE_FIRST_PERSON = B.comment("第一人称时不显示自己的护盾和护盾特效，保留数值提示和音效。")
            .translation("energy_shield.configuration.hideFirstPerson")
            .define("hideFirstPerson", false);
    public static final ModConfigSpec.DoubleValue FIRST_PERSON_OPACITY = B.comment("第一人称时自身护盾球面、晶格和节点的可见度（%）。")
            .translation("energy_shield.configuration.firstPersonOpacity")
            .defineInRange("firstPersonOpacity", 100.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue FIRST_PERSON_RING_OPACITY = B.comment("第一人称时自身光环的可见度（%）。")
            .translation("energy_shield.configuration.firstPersonRingOpacity")
            .defineInRange("firstPersonRingOpacity", 100.0, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue FIRST_PERSON_EFFECT_OPACITY = B.comment("第一人称时自身护盾特效的可见度（%）。")
            .translation("energy_shield.configuration.firstPersonEffectOpacity")
            .defineInRange("firstPersonEffectOpacity", 100.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue SOUND_VOLUME = B.comment("护盾相关音效的音量（%）。0 为静音，只影响本机。")
            .translation("energy_shield.configuration.soundVolume")
            .defineInRange("soundVolume", 100.0, 0.0, 100.0);

    public static final ModConfigSpec SPEC = B.build();

    // Keep the existing flat TOML keys. Both UIs use this order even for older configs.
    public record Section(String title, List<ModConfigSpec.ConfigValue<?>> values) {}
    public static final List<Section> SECTIONS = List.of(
            new Section("displayGroup", List.of(SHOW_EFFECTS, SHOW_STATUS, DISPLAY_MODE, HIT_DURATION, FADE_DURATION, SHIELD_SCALE, COLOR_PERIOD)),
            new Section("opacityGroup", List.of(SHELL_OPACITY, RING_OPACITY, EFFECT_OPACITY)),
            new Section("ringGroup", List.of(SHOW_GROUND_RING, RING_SCALE, RING_HEIGHT, RING_X, RING_Y, RING_Z)),
            new Section("cameraGroup", List.of(HIDE_FIRST_PERSON, FIRST_PERSON_OPACITY, FIRST_PERSON_RING_OPACITY, FIRST_PERSON_EFFECT_OPACITY)),
            new Section("audioGroup", List.of(SOUND_VOLUME)));

    private ClientConfig() {}
}
