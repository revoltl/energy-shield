package com.ruivo.energyshield;

import net.minecraftforge.common.ForgeConfigSpec;

/** 客户端配置：护盾特效的显示与尺寸，每一名玩家本地生效。 */
public final class ClientConfig {
    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.DoubleValue SHIELD_SCALE = B.comment("护盾球半径的倍率，1.0 为 1 格。")
            .translation("energy_shield.configuration.shieldScale")
            .defineInRange("shieldScale", 1.5, 0.4, 4.0);
    public static final ForgeConfigSpec.BooleanValue HIDE_FIRST_PERSON = B.comment("第一人称时不显示自己的护盾和护盾特效，保留数值提示和音效。")
            .translation("energy_shield.configuration.hideFirstPerson")
            .define("hideFirstPerson", false);
    public static final ForgeConfigSpec.DoubleValue FIRST_PERSON_OPACITY = B.comment("第一人称时护盾晶格的可见度（%）。觉得挡视野可以调低。")
            .translation("energy_shield.configuration.firstPersonOpacity")
            .defineInRange("firstPersonOpacity", 100.0, 0.0, 100.0);
    public static final ForgeConfigSpec.BooleanValue SHOW_EFFECTS = B.comment("是否绘制护盾特效，关闭后仍然正常结算伤害与数值。")
            .translation("energy_shield.configuration.showEffects")
            .define("showEffects", true);
    public static final ForgeConfigSpec.BooleanValue SHOW_STATUS = B.comment("是否在快捷栏上方显示护盾数值。")
            .translation("energy_shield.configuration.showStatus")
            .define("showStatus", true);
    public static final ForgeConfigSpec.DoubleValue SOUND_VOLUME = B.comment("护盾相关音效的音量（%）。0 为静音，只影响本机。")
            .translation("energy_shield.configuration.soundVolume")
            .defineInRange("soundVolume", 100.0, 0.0, 100.0);

    public static final ForgeConfigSpec SPEC = B.build();

    private ClientConfig() {}
}
