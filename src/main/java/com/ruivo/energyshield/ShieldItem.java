package com.ruivo.energyshield;

import net.minecraft.network.chat.Component;
import java.util.List;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.TooltipFlag;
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
        int order = ShieldSpecialization.order(stack);
        if (FMLEnvironment.dist.isClient()) return com.ruivo.energyshield.client.ShieldText.name(order);
        // Keep server-created chat components translatable for each recipient.
        var orange = TextColor.fromRgb(ShieldSpecialization.NORMAL.nameColor);
        var name = Component.empty();
        if (order == 0) {
            name.append(Component.translatable("prefix.energy_shield.energy")
                    .withStyle(style -> style.withColor(TextColor.fromRgb(ShieldSpecialization.ENERGY_COLOR))));
        }
        for (; order != 0; order >>>= 3) {
            var type = ShieldSpecialization.fromModel(order & 7);
            name.append(Component.translatable("prefix.energy_shield." + type.id)
                    .withStyle(style -> style.withColor(TextColor.fromRgb(type.nameColor))));
        }
        return name.append(Component.translatable("suffix.energy_shield.shield").withStyle(style -> style.withColor(orange)));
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
        return !ShieldStats.bound(stack);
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

    @Override
    public void onEquip(SlotContext ctx, ItemStack previous, ItemStack stack) {
        // Curios 在同步物品数据时也会触发这些回调，先确认换上的确实是另一件物品。
        if (!previous.is(this) && ctx.entity() instanceof ServerPlayer player) ShieldEvents.equip(player, stack);
    }

    @Override
    public void onUnequip(SlotContext ctx, ItemStack replacement, ItemStack stack) {
        if (!replacement.is(this) && ctx.entity() instanceof ServerPlayer player) ShieldEvents.unequip(player);
    }

    @Override
    public void curioTick(SlotContext ctx, ItemStack stack) {
        if (ctx.entity() instanceof ServerPlayer player) {
            ShieldEvents.reconcile(player, stack);
            ShieldEvents.recharge(player, stack);
            ElementalShields.tick(player, stack);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, net.minecraft.world.level.Level level, List<Component> lines, TooltipFlag flag) {
        if (ShieldConfig.SPEC.isLoaded()) {
            lines.add(ShieldStats.tooltipChargeText(stack));
        }
        lines.add(Component.translatable("tooltip.energy_shield.defend").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.energy_shield.recover").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.energy_shield.enchant").withStyle(ChatFormatting.GRAY));
    }
}
