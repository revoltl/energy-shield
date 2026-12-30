package com.ruivo.energyshield.mixin;

import com.ruivo.energyshield.ShieldItem;
import com.ruivo.energyshield.ShieldSpecialization;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EnchantmentHelper.class)
abstract class EnchantingMixin {
    @Inject(method = "selectEnchantment", at = @At("RETURN"), cancellable = true)
    private static void energyShield$single(RandomSource random, ItemStack stack, int level, boolean treasure,
            CallbackInfoReturnable<List<EnchantmentInstance>> callback) {
        if (!(stack.getItem() instanceof ShieldItem)) return;
        var result = new ArrayList<EnchantmentInstance>();
        boolean taken = ShieldSpecialization.resolve(stack) != ShieldSpecialization.NORMAL;
        for (var entry : callback.getReturnValue()) {
            if (ShieldSpecialization.special(entry.enchantment)) {
                if (taken) continue;
                taken = true;
                int cap = ShieldSpecialization.maxLevel(entry.enchantment);
                if (entry.level > cap) entry = new EnchantmentInstance(entry.enchantment, cap);
            }
            result.add(entry);
        }
        callback.setReturnValue(result);
    }
}
