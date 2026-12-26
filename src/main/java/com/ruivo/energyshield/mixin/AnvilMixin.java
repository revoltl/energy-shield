package com.ruivo.energyshield.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruivo.energyshield.ShieldItem;
import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.core.Holder;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AnvilMenu.class)
abstract class AnvilMixin {
    @WrapOperation(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;areCompatible(Lnet/minecraft/core/Holder;Lnet/minecraft/core/Holder;)Z"))
    private boolean energyShield$compatible(Holder<Enchantment> a, Holder<Enchantment> b, Operation<Boolean> original) {
        if (((AnvilMenu)(Object)this).getSlot(0).getItem().getItem() instanceof ShieldItem
                && ShieldSpecialization.special(a) && ShieldSpecialization.special(b) && !a.equals(b)) return false;
        return original.call(a, b);
    }
}
