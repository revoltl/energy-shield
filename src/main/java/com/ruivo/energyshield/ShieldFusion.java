package com.ruivo.energyshield;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.AnvilUpdateEvent;

/** Handle only shield inputs. The loader supplies both server results and local anvil previews. */
final class ShieldFusion {
    private ShieldFusion() {}

    static void update(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft(), right = event.getRight();
        if (!(left.getItem() instanceof ShieldItem) || right.isEmpty()) return;
        int first = ShieldSpecialization.order(left);
        if (right.is(Items.ENCHANTED_BOOK)) {
            int additions = 0;
            for (var enchantment : EnchantmentHelper.getEnchantments(right).keySet()) {
                if (ShieldSpecialization.special(enchantment) && EnchantmentHelper.getItemEnchantmentLevel(enchantment, left) == 0) additions++;
            }
            if (additions > (first == 0 ? 1 : 0)) reject(event);
            return;
        }
        if (!(right.getItem() instanceof ShieldItem)) return;
        int second = ShieldSpecialization.order(right);
        int order = ShieldSpecialization.append(first, second);
        int limit = SyncedRules.fusionLimit(event.getPlayer().level().isClientSide());
        // Do not consume the right shield if it adds no new specialization.
        if (first == 0 || order == first || ShieldSpecialization.size(order) > limit) {
            reject(event);
            return;
        }
        var result = left.copy();
        var merged = EnchantmentHelper.getEnchantments(left);
        for (var entry : EnchantmentHelper.getEnchantments(right).entrySet()) {
            var added = entry.getKey();
            for (var known : merged.keySet()) {
                if (known == added || ShieldSpecialization.special(known) && ShieldSpecialization.special(added)) continue;
                if (!known.isCompatibleWith(added)) {
                    reject(event);
                    return;
                }
            }
            merged.merge(added, entry.getValue(), Math::max);
        }
        EnchantmentHelper.setEnchantments(merged, result);
        // Keep the left shield's energy, cooldown and custom name. Never recharge by fusing.
        ShieldData.update(result, tag -> tag.putInt(ShieldSpecialization.ORDER_TAG, order));
        event.setOutput(result);
        event.setMaterialCost(1);
        event.setCost(ShieldSpecialization.size(order));
    }

    private static void reject(AnvilUpdateEvent event) {
        // Forge returns early on cancellation, so clear any previous preview first.
        if (event.getPlayer().containerMenu instanceof AnvilMenu menu) menu.getSlot(2).set(ItemStack.EMPTY);
        event.setCanceled(true);
    }
}
