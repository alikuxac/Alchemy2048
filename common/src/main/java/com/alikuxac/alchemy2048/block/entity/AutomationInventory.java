package com.alikuxac.alchemy2048.block.entity;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

public final class AutomationInventory {
    public static final int OUTPUT_SLOTS = 16;
    private ItemStack input = ItemStack.EMPTY;
    private final ItemStack[] output = new ItemStack[OUTPUT_SLOTS];

    public AutomationInventory() {
        clear();
    }

    public ItemStack getInput() { return input.copy(); }

    public void setInput(ItemStack stack) { input = stack.copy(); }

    public ItemStack extractInput(int amount, boolean simulate) { return ItemStack.EMPTY; }

    public ItemStack getOutput(int slot) {
        return slot >= 0 && slot < OUTPUT_SLOTS ? output[slot].copy() : ItemStack.EMPTY;
    }

    public ItemStack insertOutput(ItemStack stack, boolean simulate) {
        ItemStack remainder = stack.copy();
        if (remainder.isEmpty()) return remainder;
        for (int i = 0; i < OUTPUT_SLOTS && !remainder.isEmpty(); i++) {
            ItemStack current = output[i];
            if (current.isEmpty()) {
                int amount = Math.min(remainder.getCount(), remainder.getMaxStackSize());
                if (!simulate) output[i] = remainder.copyWithCount(amount);
                remainder.shrink(amount);
            } else if (ItemStack.isSameItemSameComponents(current, remainder)) {
                int amount = Math.min(remainder.getCount(), current.getMaxStackSize() - current.getCount());
                if (amount > 0) {
                    if (!simulate) current.grow(amount);
                    remainder.shrink(amount);
                }
            }
        }
        return remainder;
    }

    public ItemStack extractOutput(int slot, int amount, boolean simulate) {
        if (slot < 0 || slot >= OUTPUT_SLOTS || amount <= 0 || output[slot].isEmpty()) return ItemStack.EMPTY;
        ItemStack result = output[slot].copyWithCount(Math.min(amount, output[slot].getCount()));
        if (!simulate) {
            output[slot].shrink(result.getCount());
            if (output[slot].isEmpty()) output[slot] = ItemStack.EMPTY;
        }
        return result;
    }

    public boolean canFitAll(java.util.List<ItemStack> stacks) {
        ItemStack[] simulated = new ItemStack[OUTPUT_SLOTS];
        for (int i = 0; i < OUTPUT_SLOTS; i++) simulated[i] = output[i].copy();
        for (ItemStack stack : stacks) {
            ItemStack remainder = stack.copy();
            for (int i = 0; i < OUTPUT_SLOTS && !remainder.isEmpty(); i++) {
                ItemStack current = simulated[i];
                if (current.isEmpty()) {
                    int amount = Math.min(remainder.getCount(), remainder.getMaxStackSize());
                    simulated[i] = remainder.copyWithCount(amount);
                    remainder.shrink(amount);
                } else if (ItemStack.isSameItemSameComponents(current, remainder)) {
                    int amount = Math.min(remainder.getCount(), current.getMaxStackSize() - current.getCount());
                    current.grow(amount);
                    remainder.shrink(amount);
                }
            }
            if (!remainder.isEmpty()) return false;
        }
        return true;
    }

    public void clear() {
        input = ItemStack.EMPTY;
        for (int i = 0; i < OUTPUT_SLOTS; i++) output[i] = ItemStack.EMPTY;
    }

    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        if (!input.isEmpty()) tag.put("Input", input.saveOptional(registries));
        for (int i = 0; i < OUTPUT_SLOTS; i++) if (!output[i].isEmpty()) tag.put("Output" + i, output[i].saveOptional(registries));
        return tag;
    }

    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        clear();
        if (tag.contains("Input")) input = ItemStack.parseOptional(registries, tag.getCompound("Input"));
        for (int i = 0; i < OUTPUT_SLOTS; i++) if (tag.contains("Output" + i)) output[i] = ItemStack.parseOptional(registries, tag.getCompound("Output" + i));
    }
}
