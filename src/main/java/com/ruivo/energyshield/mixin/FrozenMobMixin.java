package com.ruivo.energyshield.mixin;

import com.ruivo.energyshield.ElementalShields;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mob.class)
abstract class FrozenMobMixin {
    // Suspend decisions only. Health, damage cooldowns and other timers must keep ticking.
    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true)
    private void energyShield$freeze(CallbackInfo ci) {
        if (ElementalShields.frozen((Mob)(Object)this)) ci.cancel();
    }
}
