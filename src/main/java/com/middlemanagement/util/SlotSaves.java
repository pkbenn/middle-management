package com.middlemanagement.util;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/**
 * Saves a {@link SimpleContainer} with each stack's slot, so a drawer or hold comes back laid out the way it was left.
 * (Vanilla's {@code createTag}/{@code fromTag} drop the slots and pack everything to the front on every reload.)
 * Reads the old slot-less lists too.
 */
public final class SlotSaves {
    private SlotSaves() {}

    public static ListTag save(SimpleContainer container, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) continue;
            CompoundTag entry = new CompoundTag();
            entry.putByte("Slot", (byte) i);
            list.add(stack.save(registries, entry));
        }
        return list;
    }

    public static void load(SimpleContainer container, ListTag list, HolderLookup.Provider registries) {
        container.clearContent();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            ItemStack stack = ItemStack.parse(registries, entry).orElse(ItemStack.EMPTY);
            if (stack.isEmpty()) continue;
            int slot = entry.contains("Slot") ? entry.getByte("Slot") & 255 : -1;
            if (slot >= 0 && slot < container.getContainerSize() && container.getItem(slot).isEmpty()) {
                container.setItem(slot, stack);
            } else {
                ItemStack left = container.addItem(stack);
                if (!left.isEmpty()) container.addItem(left);
            }
        }
    }
}
