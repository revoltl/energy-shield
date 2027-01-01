package com.ruivo.energyshield;

import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

/** 客户端配置：护盾特效的显示与尺寸，每一名玩家本地生效。 */
public final class ClientConfig {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue SHOW_EFFECTS = B.comment("是否绘制护盾特效，关闭后仍然正常结算伤害与数值。")
            .translation("energy_shield.configuration.showEffects")
            .define("showEffects", true);
    public static final ForgeConfigSpec.BooleanValue SHOW_STATUS = B.comment("是否在快捷栏上方显示护盾数值。")
            .translation("energy_shield.configuration.showStatus")
            .define("showStatus", true);
    public static final ForgeConfigSpec.DoubleValue SHIELD_SCALE = B.comment("护盾球半径的倍率，1.0 为 1 格。")
            .translation("energy_shield.configuration.shieldScale")
            .defineInRange("shieldScale", 1.5, 0.4, 4.0);

    public static final ForgeConfigSpec.BooleanValue SHOW_GROUND_RING = B.comment("所有视角下显示护盾的光环和地面柔光。")
            .translation("energy_shield.configuration.showGroundRing")
            .define("showGroundRing", true);
    public static final ForgeConfigSpec.DoubleValue RING_SCALE = B.comment("光环半径以格为单位，独立于护盾大小。")
            .translation("energy_shield.configuration.ringScale")
            .defineInRange("ringScale", 1.5, 0.1, 6.0);
    public static final ForgeConfigSpec.DoubleValue RING_HEIGHT = B.comment("沿身体向上移动的格数。0 在脚下，站立时 0.95 经过球心。")
            .translation("energy_shield.configuration.ringHeightOffset")
            .defineInRange("ringHeightOffset", 0.0, -4.0, 4.0);
    public static final ForgeConfigSpec.DoubleValue RING_X = B.comment("绕身体左右轴旋转，调整光环的前后倾斜。")
            .translation("energy_shield.configuration.ringTiltX")
            .defineInRange("ringTiltX", 0.0, -180.0, 180.0);
    public static final ForgeConfigSpec.DoubleValue RING_Y = B.comment("倾斜后绕身体竖轴旋转。水平圆环单独调节此项时外观不变。")
            .translation("energy_shield.configuration.ringRotationY")
            .defineInRange("ringRotationY", 0.0, -180.0, 180.0);
    public static final ForgeConfigSpec.DoubleValue RING_Z = B.comment("绕身体前后轴旋转，调整光环的左右倾斜。")
            .translation("energy_shield.configuration.ringTiltZ")
            .defineInRange("ringTiltZ", 0.0, -180.0, 180.0);

    public static final ForgeConfigSpec.BooleanValue HIDE_FIRST_PERSON = B.comment("第一人称时不显示自己的护盾和护盾特效，保留数值提示和音效。")
            .translation("energy_shield.configuration.hideFirstPerson")
            .define("hideFirstPerson", false);
    public static final ForgeConfigSpec.DoubleValue FIRST_PERSON_OPACITY = B.comment("第一人称时自身护盾球面、晶格和节点的可见度（%）。")
            .translation("energy_shield.configuration.firstPersonOpacity")
            .defineInRange("firstPersonOpacity", 100.0, 0.0, 100.0);
    public static final ForgeConfigSpec.DoubleValue FIRST_PERSON_RING_OPACITY = B.comment("第一人称时自身光环的可见度（%）。")
            .translation("energy_shield.configuration.firstPersonRingOpacity")
            .defineInRange("firstPersonRingOpacity", 100.0, 0.0, 100.0);
    public static final ForgeConfigSpec.DoubleValue FIRST_PERSON_EFFECT_OPACITY = B.comment("第一人称时自身护盾特效的可见度（%）。")
            .translation("energy_shield.configuration.firstPersonEffectOpacity")
            .defineInRange("firstPersonEffectOpacity", 100.0, 0.0, 100.0);

    public static final ForgeConfigSpec.DoubleValue SOUND_VOLUME = B.comment("护盾相关音效的音量（%）。0 为静音，只影响本机。")
            .translation("energy_shield.configuration.soundVolume")
            .defineInRange("soundVolume", 100.0, 0.0, 100.0);

    public static final ForgeConfigSpec SPEC = B.build();

    // Keep the existing flat TOML keys. Both UIs use this order even for older configs.
    public record Section(String title, List<ForgeConfigSpec.ConfigValue<?>> values) {}
    public static final List<Section> SECTIONS = List.of(
            new Section("displayGroup", List.of(SHOW_EFFECTS, SHOW_STATUS, SHIELD_SCALE)),
            new Section("ringGroup", List.of(SHOW_GROUND_RING, RING_SCALE, RING_HEIGHT, RING_X, RING_Y, RING_Z)),
            new Section("cameraGroup", List.of(HIDE_FIRST_PERSON, FIRST_PERSON_OPACITY, FIRST_PERSON_RING_OPACITY, FIRST_PERSON_EFFECT_OPACITY)),
            new Section("audioGroup", List.of(SOUND_VOLUME)));

    private ClientConfig() {}
}
