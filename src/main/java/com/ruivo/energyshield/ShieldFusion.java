package com.ruivo.energyshield;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

/** Handle only shield inputs. The loader supplies both server results and local anvil previews. */
final class ShieldFusion {
    private ShieldFusion() {}

    static void update(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft(), right = event.getRight();
        if (!(left.getItem() instanceof ShieldItem) || right.isEmpty()) return;
        int first = ShieldSpecialization.order(left);
        if (right.is(Items.ENCHANTED_BOOK)) {
            int additions = 0;
            for (var enchantment : right.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).keySet()) {
                if (ShieldSpecialization.special(enchantment) && left.getEnchantments().getLevel(enchantment) == 0) additions++;
            }
            if (additions > (first == 0 ? 1 : 0)) reject(event);
            return;
        }
        if (!(right.getItem() instanceof ShieldItem)) return;
        int second = ShieldSpecialization.order(right);
        int order = ShieldSpecialization.append(first, second);
        // Moving an existing set to a plain shield never creates a new combination.
        if (first != 0 && order != first
                && ShieldSpecialization.size(order) > SyncedRules.fusionLimit(event.getPlayer().level().isClientSide())) {
            reject(event);
            return;
        }
        var result = left.copy();
        var merged = new ItemEnchantments.Mutable(left.getEnchantments());
        boolean changed = false;
        // Vanilla rejects pairs of non-damageable items. Apply its enchantment rules here.
        for (var entry : right.getEnchantments().entrySet()) {
            var added = entry.getKey();
            boolean special = ShieldSpecialization.special(added);
            if (!special && !event.getPlayer().getAbilities().instabuild && !left.supportsEnchantment(added)) continue;
            boolean compatible = true;
            for (var known : merged.keySet()) {
                if (known.equals(added) || special && ShieldSpecialization.special(known)) continue;
                if (!Enchantment.areCompatible(added, known)) {
                    compatible = false;
                    break;
                }
            }
            // Keep the left enchantment on conflicts. Never silently discard an ability.
            if (!compatible) {
                if (!special) continue;
                reject(event);
                return;
            }
            int previous = merged.getLevel(added);
            int incoming = entry.getIntValue();
            int level = Math.max(previous, incoming);
            if (!special) {
                level = Math.min(added.value().getMaxLevel(), previous == incoming ? incoming + 1 : level);
            }
            if (level > previous) {
                merged.set(added, level);
                changed = true;
            }
        }
        if (!changed) {
            reject(event);
            return;
        }
        EnchantmentHelper.setEnchantments(result, merged.toImmutable());
        // Keep the left shield's energy, cooldown and custom name. Never recharge by fusing.
        if (order >= 8) {
            CustomData.update(DataComponents.CUSTOM_DATA, result, tag -> tag.putInt(ShieldSpecialization.ORDER_TAG, order));
        }
        event.setOutput(result);
        event.setMaterialCost(1);
        event.setCost(Math.max(1, ShieldSpecialization.size(order)));
    }

    private static void reject(AnvilUpdateEvent event) {
        // Forge returns early on cancellation, so clear any previous preview first.
        if (event.getPlayer().containerMenu instanceof AnvilMenu menu) menu.getSlot(2).set(ItemStack.EMPTY);
        event.setCanceled(true);
    }
}
