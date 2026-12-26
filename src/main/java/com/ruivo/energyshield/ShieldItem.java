package com.ruivo.energyshield;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

public final class ShieldItem extends Item implements ICurioItem {
    /** 物品名称的金橙色，与护盾数值提示渐变末端的橙色一致。 */
    private static final int NAME_COLOR = 0xFF9E3D;

    ShieldItem(Properties properties) { super(properties); }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable(this.getDescriptionId(stack))
                .withStyle(style -> style.withColor(TextColor.fromRgb(NAME_COLOR)));
    }

    @Override
    public boolean canEquipFromUse(SlotContext ctx, ItemStack stack) { return true; }

    @Override
    public boolean canEquip(SlotContext ctx, ItemStack stack) {
        if (!(ctx.entity() instanceof Player player)) return false;
        return CuriosApi.getCuriosInventory(player).flatMap(inv -> inv.findFirstCurio(this))
                .map(slot -> slot.slotContext().identifier().equals(ctx.identifier())
                        && slot.slotContext().index() == ctx.index()).orElse(true);
    }

    @Override
    public boolean canUnequip(SlotContext ctx, ItemStack stack) {
        return !ShieldStats.bound(stack);
    }

    // 附魔台与铁砧都走这几个入口：物品可以附魔，且只放行白名单里的原版附魔。
    @Override
    public boolean isEnchantable(ItemStack stack) {
        return stack.getCount() == 1;
    }

    @Override
    public int getEnchantmentValue(ItemStack stack) {
        return 15;
    }

    @Override
    public boolean isPrimaryItemFor(ItemStack stack, Holder<Enchantment> enchantment) {
        return ShieldStats.supports(enchantment);
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return ShieldStats.supports(enchantment);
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
        if (ctx.entity() instanceof ServerPlayer player) ShieldEvents.recharge(player, stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (ShieldConfig.SPEC.isLoaded()) {
            lines.add(ShieldStats.tooltipChargeText(stack));
        }
        lines.add(Component.translatable("tooltip.energy_shield.defend").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.energy_shield.recover").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.energy_shield.enchant").withStyle(ChatFormatting.GRAY));
        int punch = ShieldStats.level(stack, Enchantments.PUNCH);
        int tide = ShieldStats.level(stack, Enchantments.RIPTIDE);
        int storm = ShieldStats.level(stack, Enchantments.WIND_BURST);
        if (punch > 0) lines.add(Component.translatable("tooltip.energy_shield.punch",
                2 + 2*punch, 1 + 3*punch).withStyle(ChatFormatting.GOLD));
        if (tide > 0) lines.add(Component.translatable("tooltip.energy_shield.tide",
                4 + 4*tide).withStyle(ChatFormatting.AQUA));
        if (storm > 0) lines.add(Component.translatable("tooltip.energy_shield.storm",
                2 + storm).withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
