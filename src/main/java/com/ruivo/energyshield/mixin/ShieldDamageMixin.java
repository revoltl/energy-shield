package com.ruivo.energyshield.mixin;

import com.ruivo.energyshield.ShieldEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class ShieldDamageMixin {
    // Forge posts LivingAttackEvent before difficulty and fire resistance, and
    // LivingHurtEvent after hurt feedback starts. Only a full block exits here.
    @Inject(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isSleeping()Z"), cancellable = true)
    private void energyShield$blockHit(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this instanceof ServerPlayer player && ShieldEvents.blockHit(player, source, amount))
            cir.setReturnValue(false);
    }
}
