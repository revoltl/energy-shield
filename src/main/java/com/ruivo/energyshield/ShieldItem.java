package com.ruivo.energyshield;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public final class ShieldItem extends Item implements ICurioItem {
    ShieldItem(Properties properties) { super(properties); }

    @Override
    public Component getName(ItemStack stack) {
        var type = ShieldSpecialization.resolve(stack);
        return Component.translatable("item.energy_shield." + type.id)
                .withStyle(style -> style.withColor(TextColor.fromRgb(type.nameColor)));
    }

    @Override
    public boolean canEquipFromUse(SlotContext ctx, ItemStack stack) { return true; }

    @Override
    public boolean canEquip(SlotContext ctx, ItemStack stack) {
        if (!(ctx.entity() instanceof Player player)) return false;
        return CuriosApi.getCuriosInventory(player).resolve().flatMap(inv -> inv.findFirstCurio(this))
                .map(slot -> slot.slotContext().identifier().equals(ctx.identifier())
                        && slot.slotContext().index() == ctx.index()).orElse(true);
    }

    @Override
    public boolean canUnequip(SlotContext ctx, ItemStack stack) {
        return !net.minecraft.world.item.enchantment.EnchantmentHelper.hasBindingCurse(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return false;
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getCount() == 1;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return 15;
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return ShieldSpecialization.special(enchantment)
                || enchantment == Enchantments.UNBREAKING || enchantment == Enchantments.ALL_DAMAGE_PROTECTION
                || enchantment == Enchantments.FIRE_PROTECTION || enchantment == Enchantments.BLAST_PROTECTION
                || enchantment == Enchantments.PROJECTILE_PROTECTION || enchantment == Enchantments.FALL_PROTECTION
                || enchantment == Enchantments.BLOCK_EFFICIENCY || enchantment == Enchantments.THORNS
                || enchantment == Enchantments.INFINITY_ARROWS || enchantment == Enchantments.BINDING_CURSE;
    }
}
