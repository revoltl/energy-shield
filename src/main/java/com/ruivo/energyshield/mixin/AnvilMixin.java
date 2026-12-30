package com.ruivo.energyshield.mixin;

import com.ruivo.energyshield.ShieldItem;
import com.ruivo.energyshield.ShieldSpecialization;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AnvilMenu.class)
abstract class AnvilMixin {
    private boolean energyShield$isShield() {
        return ((AnvilMenu)(Object)this).getSlot(0).getItem().getItem() instanceof ShieldItem;
    }

    // Forge exposes no per-item compatibility or level hook inside vanilla anvil merging.
    // Redirect only these two checks so vanilla still calculates costs and book consumption.
    @Redirect(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;isCompatibleWith(Lnet/minecraft/world/item/enchantment/Enchantment;)Z"))
    private boolean energyShield$compatible(Enchantment a, Enchantment b) {
        if (energyShield$isShield() && ShieldSpecialization.special(a) && ShieldSpecialization.special(b)) return false;
        return a.isCompatibleWith(b);
    }

    @Redirect(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"))
    private int energyShield$maxLevel(Enchantment enchantment) {
        return energyShield$isShield() ? ShieldSpecialization.maxLevel(enchantment) : enchantment.getMaxLevel();
    }
}
