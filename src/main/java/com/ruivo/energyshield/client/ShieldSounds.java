package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;

/**
 * 客户端护盾音效。用紫水晶、潮涌核心、重生锚、微风与信标等原版音色叠出“水晶能量”风格，
 * 音量统一乘以客户端配置的护盾音效音量。所有音效都跟随对应实体播放。
 */
public final class ShieldSounds {
    private static final RandomSource RANDOM = RandomSource.create();
    private static int plays;

    private ShieldSounds() {}

    /** 预览自检用：本次运行已经播放的音效次数。 */
    public static int debugPlays() {
        return plays;
    }

    private static void play(int entityId, SoundEvent sound, float volume, float pitch, boolean jitter) {
        double gain = Mth.clamp(ClientConfig.SOUND_VOLUME.get() / 100.0, 0.0, 1.0);
        if (gain <= 0.001) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Entity entity = mc.level.getEntity(entityId);
        if (entity == null) entity = mc.player;
        if (entity == null) return;
        float v = (float) (volume * gain);
        if (v <= 0.001f) return;
        float p = jitter ? pitch * (0.96f + RANDOM.nextFloat() * 0.08f) : pitch;
        mc.level.playLocalSound(entity.getX(), entity.getY(), entity.getZ(), sound, SoundSource.PLAYERS, v, p, false);
        plays++;
    }

    /** 佩戴激活，护盾展开。 */
    public static void activation(int entityId) {
        play(entityId, SoundEvents.CONDUIT_ACTIVATE, 0.55f, 1.4f, false);
        play(entityId, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.4f, 1.2f, false);
    }

    /** 护盾回满。 */
    public static void full(int entityId) {
        play(entityId, SoundEvents.BEACON_POWER_SELECT, 0.6f, 1.2f, false);
        play(entityId, SoundEvents.AMETHYST_BLOCK_RESONATE, 0.45f, 1.3f, false);
    }

    /** 开始恢复。 */
    public static void rechargeStart(int entityId) {
        play(entityId, SoundEvents.RESPAWN_ANCHOR_CHARGE, 0.55f, 1.5f, false);
    }

    /** 恢复过程中的轻声脉冲，音高随护盾比例上升。 */
    public static void rechargePulse(int entityId, double chargeRatio) {
        float pitch = (float) (0.8 + 0.7 * Mth.clamp(chargeRatio, 0.0, 1.0));
        play(entityId, SoundEvents.AMETHYST_BLOCK_CHIME, 0.15f, pitch, false);
    }

    /** 受到伤害被护盾吸收，强度按吸收量变化。 */
    public static void hit(int entityId, float power) {
        float p = Mth.clamp(power, 0.55f, 1.0f);
        play(entityId, SoundEvents.AMETHYST_BLOCK_HIT, 0.45f + 0.25f * p, 0.9f + 0.25f * p, true);
        play(entityId, SoundEvents.SHIELD_BLOCK, 0.4f, 1.3f, true);
    }

    /** 保护系溢出，负扣盾转为回复护盾。 */
    public static void heal(int entityId, float power) {
        play(entityId, SoundEvents.EXPERIENCE_ORB_PICKUP, 0.55f, 1.3f, false);
        play(entityId, SoundEvents.AMETHYST_BLOCK_CHIME, 0.4f, 1.6f, false);
    }

    /** 荆棘反弹。 */
    public static void thorns(int entityId) {
        play(entityId, SoundEvents.THORNS_HIT, 0.65f, 1.25f, true);
    }

    /** 护盾被打碎。 */
    public static void shatter(int entityId) {
        play(entityId, SoundEvents.SHIELD_BREAK, 0.8f, 1.1f, true);
        play(entityId, SoundEvents.AMETHYST_CLUSTER_BREAK, 0.65f, 0.95f, true);
        play(entityId, SoundEvents.CONDUIT_DEACTIVATE, 0.4f, 1.2f, false);
    }

    /** 主动取下或死亡，护盾柔和散去。 */
    public static void fade(int entityId) {
        play(entityId, SoundEvents.CONDUIT_DEACTIVATE, 0.5f, 1.5f, false);
    }
}
