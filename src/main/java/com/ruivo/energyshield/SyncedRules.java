package com.ruivo.energyshield;

/**
 * 服务端下发给客户端的规则快照，只保存物品提示需要的数值。
 * 玩法结算全部在服务端读取配置完成，这里不参与任何实际计算。
 */
public final class SyncedRules {
    private static volatile boolean present;
    private static volatile double capacity;
    private static volatile double unbreakingExponent;

    private SyncedRules() {}

    public static void apply(double capacity, double unbreakingExponent) {
        SyncedRules.capacity = capacity;
        SyncedRules.unbreakingExponent = unbreakingExponent;
        SyncedRules.present = true;
    }

    public static void clear() {
        present = false;
    }

    public static boolean present() {
        return present;
    }

    public static double capacity() {
        return capacity;
    }

    public static double unbreakingExponent() {
        return unbreakingExponent;
    }
}
