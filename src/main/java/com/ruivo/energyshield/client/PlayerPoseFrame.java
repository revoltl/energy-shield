package com.ruivo.energyshield.client;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * 从玩家实体与姿态计算护盾使用的身体坐标系。原版玩家没有单独的朝向轴，
 * 躺平与滑翔的旋转只在 PlayerRenderer.setupRotations 中按角度叠加，
 * 这里按同一套角度规则复现，得到身体上方向、右方向与前方向。
 */
public final class PlayerPoseFrame {
    /** 输出数组长度：0 到 2 为上方向，3 到 5 为右方向（局部 X 轴），6 到 8 为前方向（局部 Z 轴）。 */
    public static final int SIZE = 9;

    private PlayerPoseFrame() {}

    /** 填充 out 的九个分量；实体不是玩家或没有特殊姿态时退化为世界竖直朝向。 */
    public static void compute(Entity entity, float partial, float[] out) {
        float bodyYaw = 0f;
        float alpha = 0f;
        if (entity instanceof LivingEntity living) {
            bodyYaw = Mth.rotLerp(partial, living.yBodyRotO, living.yBodyRot);
            if (living instanceof Player player) {
                if (player.isFallFlying()) {
                    float fat = (float) player.getFallFlyingTicks() + partial;
                    float f3 = Mth.clamp(fat * fat / 100.0F, 0.0F, 1.0F);
                    if (!player.isAutoSpinAttack()) alpha = f3 * (-90.0F - player.getViewXRot(partial));
                    else alpha = -90.0F - player.getViewXRot(partial);
                } else {
                    float swim = player.getSwimAmount(partial);
                    if (swim > 0.0F) {
                        boolean inWater = player.isInWater()
                                || player.isInFluidType((fluidType, height) -> player.canSwimInFluidType(fluidType));
                        float target = inWater ? -90.0F - player.getXRot() : -90.0F;
                        alpha = Mth.lerp(swim, 0.0F, target);
                    } else if (player.isAutoSpinAttack()) {
                        alpha = -90.0F - player.getXRot();
                    }
                }
            }
        }
        float psi = (180.0F - bodyYaw) * Mth.DEG_TO_RAD;
        float a = alpha * Mth.DEG_TO_RAD;
        float cosY = Mth.cos(psi), sinY = Mth.sin(psi);
        float cosA = Mth.cos(a), sinA = Mth.sin(a);
        // 上方向 = Ry(180 - bodyYaw) * Rx(alpha) * (0, 1, 0)
        out[0] = sinA * sinY;
        out[1] = cosA;
        out[2] = sinA * cosY;
        // 右方向（局部 X 轴）
        out[3] = cosY;
        out[4] = 0f;
        out[5] = -sinY;
        // 前方向（局部 Z 轴）
        out[6] = cosA * sinY;
        out[7] = -sinA;
        out[8] = cosA * cosY;
    }
}
