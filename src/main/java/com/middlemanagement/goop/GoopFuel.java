package com.middlemanagement.goop;

import com.middlemanagement.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Goop as fuel for company devices (jammers, guard posts, drones). Values are in "Goop": one Company Goop is 1,
 * a Goop Block is 9 and an Enriched Goop is 6 (four Goop in, six Goop's worth of fuel out).
 */
public final class GoopFuel {
    private GoopFuel() {}

    /** How many Goop of fuel one of this item is worth, or 0 if it isn't Goop fuel. */
    public static int value(ItemStack stack) {
        if (stack.is(ModItems.COMPANY_GOOP.get())) return 1;
        if (stack.is(ModItems.ENRICHED_GOOP.get())) return 6;
        if (stack.is(ModItems.GOOP_BLOCK.get())) return 9;
        return 0;
    }

    /** A device's fuel tank, measured in Goop. */
    public interface Tank {
        /** Whole Goop that still fit. */
        int room();

        void add(int goop);
    }

    /**
     * Lets hoppers and pipes feed Goop straight into a device's tank. Items are burned on the way in, so the slot
     * always looks empty and nothing can be pulled back out.
     */
    public static final class Input implements IItemHandler {
        private final Tank tank;

        public Input(Tank tank) {
            this.tank = tank;
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            int each = value(stack);
            if (each <= 0) return stack;
            int fits = Math.min(stack.getCount(), tank.room() / each);
            if (fits <= 0) return stack;
            if (!simulate) tank.add(fits * each);
            return stack.copyWithCount(stack.getCount() - fits);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return value(stack) > 0;
        }
    }
}
