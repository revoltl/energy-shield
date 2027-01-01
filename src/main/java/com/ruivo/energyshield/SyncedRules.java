package com.ruivo.energyshield;

/**
 * 服务端下发给客户端的规则快照，用于物品提示和铁砧预览。
 * 玩法结算全部在服务端读取配置完成，这里不参与任何实际计算。
 */
public final class SyncedRules {
    private static volatile boolean present;
    private static volatile double capacity;
    private static volatile double unbreakingExponent;

    private static volatile int previewLimit = -1;

    private SyncedRules() {}

    public static void applyFusionLimit(int limit) {
        previewLimit = limit;
    }

    public static int fusionLimit(boolean client) {
        int limit = previewLimit;
        if (client && limit >= 0) return limit;
        return ShieldConfig.FUSION_ENABLED.get() ? ShieldConfig.FUSION_LIMIT.get() : 0;
    }

    public static void apply(double capacity, double unbreakingExponent) {
        SyncedRules.capacity = capacity;
        SyncedRules.unbreakingExponent = unbreakingExponent;
        SyncedRules.present = true;
    }

    public static void clear() {
        present = false;
        previewLimit = -1;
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
