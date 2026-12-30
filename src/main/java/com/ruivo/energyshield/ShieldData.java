package com.ruivo.energyshield;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** 护盾能量与恢复时刻的记录方式。 */
public final class ShieldData {
    /** 剩余护盾值；未写入时视为满值。 */
    public static final String ENERGY = "energy_shield_energy";
    /** 下一次允许回复的游戏刻；未写入时视为可以立即回复。 */
    public static final String READY = "energy_shield_ready_at";

    private ShieldData() {}

    public static CompoundTag tag(ItemStack stack) {
        var data = stack.getTagElement(EnergyShieldMod.MOD_ID);
        return data == null ? new CompoundTag() : data;
    }

    static void update(ItemStack stack, java.util.function.Consumer<CompoundTag> edit) {
        edit.accept(stack.getOrCreateTagElement(EnergyShieldMod.MOD_ID));
    }

    public static double charge(ItemStack stack, double capacity) {
        CompoundTag tag = tag(stack);
        if (!tag.contains(ENERGY)) return capacity;
        double stored = tag.getDouble(ENERGY);
        return Double.isNaN(stored) ? 0 : net.minecraft.util.Mth.clamp(stored, 0.0, capacity);
    }

    public static long readyAt(ItemStack stack) {
        return tag(stack).getLong(READY);
    }
}
