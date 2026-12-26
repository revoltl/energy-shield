package com.ruivo.energyshield.client;

import com.ruivo.energyshield.EnergyShieldMod;
import com.ruivo.energyshield.ShieldSpecialization;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.ISubtypeRegistration;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

@JeiPlugin
public final class ShieldJei implements IModPlugin {
    @Override public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(EnergyShieldMod.MOD_ID, "variants");
    }

    @Override public void registerItemSubtypes(ISubtypeRegistration registry) {
        registry.registerSubtypeInterpreter(EnergyShieldMod.SHIELD.get(), new ISubtypeInterpreter<ItemStack>() {
            @Override public Object getSubtypeData(ItemStack stack, UidContext context) {
                return ShieldSpecialization.resolve(stack).id;
            }
            @Override public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) {
                return ShieldSpecialization.resolve(stack).id;
            }
        });
    }
}
