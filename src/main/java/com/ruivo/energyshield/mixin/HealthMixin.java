package com.ruivo.energyshield.mixin;

import com.ruivo.energyshield.ShieldEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class HealthMixin {
    @Inject(method = "setHealth", at = @At("HEAD"))
    private void energyShield$recordHealth(float next, CallbackInfo ci) {
        if ((Object)this instanceof ServerPlayer player) ShieldEvents.healthChange(player, next);
    }
}
