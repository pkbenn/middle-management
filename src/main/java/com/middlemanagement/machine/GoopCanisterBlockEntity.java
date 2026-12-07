package com.middlemanagement.machine;

import com.middlemanagement.goop.GoopFluids;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Goop Canister: a tank of Company Goop that fuels a Transit Pad next to it, 1 Goop a trip. Holds 576 Goop
 * (64 Goop Blocks). Hoppers and pipes can fill it with Goop items; liquid pipes can fill or drain it as Liquid Goop.
 */
public class GoopCanisterBlockEntity extends BlockEntity {
    public static final int CAPACITY = 576;

    private int goop;

    /** Insert-only: Goop counts 1, Goop Blocks count 9. */
    public final IItemHandler input = new IItemHandler() {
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
            return insertGoop(stack, simulate);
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
            return goopIn(stack) > 0;
        }
    };

    /**
     * Liquid Goop in and out, for any mod's pipes and tanks: 125 mB per Goop, whole Goop only (a pipe offering less
     * keeps the rest for its next try). This makes a canister the bridge between Goop items and Liquid Goop.
     */
    public final IFluidHandler liquid = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return goop > 0 ? GoopFluids.goop(goop) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return CAPACITY * GoopFluids.MB_PER_ITEM;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return stack.is(GoopFluids.GOOP.get());
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !resource.is(GoopFluids.GOOP.get())) return 0;
            int items = Math.min(resource.getAmount() / GoopFluids.MB_PER_ITEM, CAPACITY - goop);
            if (items <= 0) return 0;
            if (action.execute()) {
                goop += items;
                changed();
            }
            return items * GoopFluids.MB_PER_ITEM;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !resource.is(GoopFluids.GOOP.get())) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            int items = Math.min(maxDrain / GoopFluids.MB_PER_ITEM, goop);
            if (items <= 0) return FluidStack.EMPTY;
            if (action.execute()) {
                goop -= items;
                changed();
            }
            return GoopFluids.goop(items);
        }
    };

    public GoopCanisterBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GOOP_CANISTER.get(), pos, state);
    }

    public static int goopIn(ItemStack stack) {
        if (stack.is(ModItems.COMPANY_GOOP.get())) return 1;
        if (stack.is(ModItems.GOOP_BLOCK.get())) return 9;
        return 0;
    }

    /** Puts Goop in; returns what didn't fit. */
    public ItemStack insertGoop(ItemStack stack, boolean simulate) {
        int each = goopIn(stack);
        if (each <= 0) return stack;
        int fits = Math.min(stack.getCount(), (CAPACITY - goop) / each);
        if (fits <= 0) return stack;
        if (!simulate) {
            goop += fits * each;
            changed();
        }
        return stack.copyWithCount(stack.getCount() - fits);
    }

    public int goop() {
        return goop;
    }

    /** Takes n Goop if there's that much. */
    public boolean take(int n) {
        if (goop < n) return false;
        goop -= n;
        changed();
        return true;
    }

    public void setGoop(int n) {
        goop = Math.max(0, Math.min(CAPACITY, n));
        changed();
    }

    private void changed() {
        setChanged();
        if (level != null && !level.isClientSide()) {
            BlockState state = getBlockState();
            int fill = goop <= 0 ? 0 : 1 + (goop * 3 + CAPACITY - 1) / CAPACITY; // 0 empty, 1..4
            fill = Math.min(4, fill);
            if (state.hasProperty(GoopCanisterBlock.FILL) && state.getValue(GoopCanisterBlock.FILL) != fill) {
                level.setBlock(worldPosition, state.setValue(GoopCanisterBlock.FILL, fill), 3);
            }
        }
    }

    /** Goop available to a Transit Pad: every canister touching it, added up. */
    public static int around(Level level, BlockPos pad) {
        int n = 0;
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(pad.relative(d)) instanceof GoopCanisterBlockEntity c) n += c.goop();
        }
        return n;
    }

    /** Burns n Goop from the canisters touching a pad. False (and nothing taken) if they don't hold enough. */
    public static boolean burn(Level level, BlockPos pad, int n) {
        if (around(level, pad) < n) return false;
        int left = n;
        for (Direction d : Direction.values()) {
            if (left <= 0) break;
            if (level.getBlockEntity(pad.relative(d)) instanceof GoopCanisterBlockEntity c) {
                int t = Math.min(left, c.goop());
                if (t > 0 && c.take(t)) left -= t;
            }
        }
        return left <= 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("goop", goop);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        goop = Math.max(0, Math.min(CAPACITY, tag.getInt("goop")));
    }
}
