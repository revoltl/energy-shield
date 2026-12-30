package com.ruivo.energyshield.client;

import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.ShieldSpecialization;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class ShieldJei implements IModPlugin {
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "variants");
    }

    @Override public void registerItemSubtypes(ISubtypeRegistration registry) {
        registry.registerSubtypeInterpreter(EnergyShieldMod.SHIELD.get(), (stack, context) ->
                ShieldSpecialization.resolve(stack).id);
    }
}
