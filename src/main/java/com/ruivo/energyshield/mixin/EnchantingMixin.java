package com.ruivo.energyshield.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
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

@Mixin(EnchantmentHelper.class)
abstract class EnchantingMixin {
    @ModifyReturnValue(method = "selectEnchantment", at = @At("RETURN"))
    private static List<EnchantmentInstance> energyShield$single(List<EnchantmentInstance> choices,
            RandomSource random, ItemStack stack) {
        if (!(stack.getItem() instanceof ShieldItem)) return choices;
        var result = new ArrayList<EnchantmentInstance>();
        var selected = ShieldSpecialization.resolve(stack);
        boolean taken = selected != ShieldSpecialization.NORMAL;
        for (var entry : choices) {
            if (ShieldSpecialization.special(entry.enchantment)) {
                if (taken && (selected.key == null || !entry.enchantment.is(selected.key))) continue;
                taken = true;
            }
            result.add(entry);
        }
        return result;
    }
}
