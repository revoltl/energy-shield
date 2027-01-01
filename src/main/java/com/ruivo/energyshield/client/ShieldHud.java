package com.ruivo.energyshield.client;

import com.ruivo.energyshield.ClientConfig;
import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

/**
 * 快捷栏上方的护盾数值提示。服务端数值即时结算，这里只做显示缓动：
 * 受击后先短暂停留，再以整数步长连续降到实际值；恢复时用同一套整数步长连续升到实际值。
 * 整行文字使用亮蓝到亮橙的逐字渐变，只有括号里的正负差值使用红、绿状态色。
 */
final class ShieldHud {
    private static final int HOLD_TICKS = 8;
    private static final int MOVE_TICKS = 8;
    private static final int GRADIENT_START = ShieldSpecialization.ENERGY_COLOR;
    private static final int GRADIENT_END = ShieldSpecialization.NORMAL.nameColor;

    private static boolean initialized;
    private static double shown;
    private static long target, max;
    private static int hold;
    private static long visibleUntil;

    private ShieldHud() {}

    /** 收到服务端数值快照时调用，current 为实际护盾值，maximum 为有效上限。 */
    static void update(double current, double maximum) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        long now = mc.level.getGameTime();
        long cur = (long) Math.ceil(current);
        long mx = (long) Math.ceil(maximum);
        if (!initialized) {
            initialized = true;
            shown = cur;
            target = cur;
            max = mx;
            hold = 0;
        } else {
            if (cur < shown - 1e-6) {
                // 实际值低于当前显示值：受击，停留片刻后开始下降。
                hold = Math.max(hold, HOLD_TICKS);
                target = cur;
            } else if (cur > shown + 1e-6) {
                // 实际值高于当前显示值：恢复，立即按整数步长上升。
                hold = 0;
                target = cur;
            } else {
                target = cur;
            }
            max = mx;
        }
        visibleUntil = now + 50;
    }

    static void tick() {
        if (!initialized) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.isPaused()) return;
        long now = mc.level.getGameTime();
        if (hold > 0) {
            hold--;
            visibleUntil = Math.max(visibleUntil, now + 10);
        } else if (Math.abs(target - shown) > 1e-6) {
            double diff = target - shown;
            double step = Math.max(1.0, Math.ceil(Math.abs(diff) / MOVE_TICKS));
            shown = diff > 0 ? Math.min(target, shown + step) : Math.max(target, shown - step);
            visibleUntil = Math.max(visibleUntil, now + 10);
        }
        if (now > visibleUntil || !ClientConfig.SHOW_STATUS.get()) return;

        long displayed = (long) Math.ceil(shown - 1e-6);
        long delta = target - displayed;
        if (delta != 0) {
            String signed = (delta > 0 ? "+" : "-") + Math.abs(delta);
            String plain = Component.translatable("message.energy_shield.hud_delta", displayed, signed, max).getString();
            String marker = "";
            int at = -1;
            for (String candidate : new String[]{"（" + signed + "）", "(" + signed + ")"}) {
                at = plain.indexOf(candidate);
                if (at >= 0) {
                    marker = candidate;
                    break;
                }
            }
            ChatFormatting statusColor = delta > 0 ? ChatFormatting.GREEN : ChatFormatting.RED;
            mc.player.displayClientMessage(gradient(plain, at, at + marker.length(), statusColor), true);
        } else {
            String plain = Component.translatable("message.energy_shield.hud", displayed, max).getString();
            mc.player.displayClientMessage(gradient(plain, -1, -1, ChatFormatting.WHITE), true);
        }
    }

    /** 逐字符构造亮蓝到亮橙的渐变色，[deltaFrom, deltaTo) 区间改用红绿状态色。 */
    private static MutableComponent gradient(String plain, int deltaFrom, int deltaTo, ChatFormatting deltaColor) {
        MutableComponent result = Component.empty();
        int n = plain.length();
        for (int i = 0; i < n; i++) {
            char ch = plain.charAt(i);
            Style style;
            if (i >= deltaFrom && i < deltaTo) {
                style = Style.EMPTY.withColor(deltaColor);
            } else {
                double t = n <= 1 ? 0.0 : (double) i / (n - 1);
                style = Style.EMPTY.withColor(TextColor.fromRgb(lerpColor(GRADIENT_START, GRADIENT_END, t)));
            }
            result.append(Component.literal(String.valueOf(ch)).withStyle(style));
        }
        return result;
    }

    private static int lerpColor(int from, int to, double t) {
        t = net.minecraft.util.Mth.clamp(t, 0.0, 1.0);
        int r = (int) Math.round(((from >> 16) & 255) * (1 - t) + ((to >> 16) & 255) * t);
        int g = (int) Math.round(((from >> 8) & 255) * (1 - t) + ((to >> 8) & 255) * t);
        int b = (int) Math.round((from & 255) * (1 - t) + (to & 255) * t);
        return r << 16 | g << 8 | b;
    }

    static void clear() {
        initialized = false;
        shown = target = max = 0;
        hold = 0;
        visibleUntil = 0;
    }
}
