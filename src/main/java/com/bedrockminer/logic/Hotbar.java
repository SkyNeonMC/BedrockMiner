package com.bedrockminer.logic;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;

public final class Hotbar {
    private final Inventory inventory;
    private final int original;

    public Hotbar(Inventory inventory) {
        this.inventory = inventory;
        original = inventory.getSelectedSlot();
    }

    public int count(Item item) {
        int total = 0;
        for (int slot = 0; slot < Inventory.SELECTION_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (stack.getItem() == item) total += stack.getCount();
        }
        return total;
    }

    boolean select(Item item) {
        for (int slot = 0; slot < Inventory.SELECTION_SIZE; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && stack.getItem() == item) {
                inventory.setSelectedSlot(slot);
                return true;
            }
        }
        return false;
    }

    void selectTool(BlockState state, boolean automatic) {
        if (!automatic) {
            restore();
            return;
        }
        int best = original;
        float bestSpeed = speed(inventory.getItem(best), state);
        for (int slot = 0; slot < Inventory.SELECTION_SIZE; slot++) {
            float speed = speed(inventory.getItem(slot), state);
            if (speed > bestSpeed) {
                best = slot;
                bestSpeed = speed;
            }
        }
        inventory.setSelectedSlot(best);
    }

    private float speed(ItemStack stack, BlockState state) {
        float speed = stack.getDestroySpeed(state);
        if (speed <= 1) return speed;
        var efficiency = inventory.player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.EFFICIENCY);
        int level = EnchantmentHelper.getItemEnchantmentLevel(efficiency, stack);
        return level == 0 ? speed : speed + level * level + 1;
    }

    void restore() {
        inventory.setSelectedSlot(original);
    }
}
