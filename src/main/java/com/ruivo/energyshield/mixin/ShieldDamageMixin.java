package com.ruivo.energyshield.mixin;

import com.ruivo.energyshield.ShieldEvents;
import java.util.Stack;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class ShieldDamageMixin {
    @Shadow(remap = false) protected Stack<DamageContainer> damageContainers;

    // NeoForge 21.1 returns early without popping on canceled incoming damage.
    // Wait until event dispatch finishes. Do not touch normal or unrelated returns.
    @Inject(method = "hurt", at = @At("RETURN"), slice = @Slice(
            from = @At(value = "INVOKE", remap = false, target = "Lnet/neoforged/neoforge/common/CommonHooks;onEntityIncomingDamage(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)Z"),
            to = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z")))
    private void energyShield$finishCancellation(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (damageContainers.empty()) return;
        DamageContainer top = damageContainers.peek();
        if (top.getSource() == source && ShieldEvents.takeCancellation(top)) damageContainers.pop();
    }
}
