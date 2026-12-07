package com.middlemanagement.machine;

import com.middlemanagement.goop.GoopFluids;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Goop Enricher: runs on FE from any mod's cables or generators. Presses 4 Company Goop into 1 Enriched Goop, which
 * is worth 6 Goop as fuel in company devices and vehicles. Hoppers put Goop in and pull Enriched Goop out.
 */
public class GoopEnricherBlockEntity extends BlockEntity {
    public static final int CAPACITY = 100_000;
    public static final int MAX_INPUT = 2_000;
    public static final int GOOP_PER_ITEM = 4;
    public static final int TICKS_PER_ITEM = 100;
    public static final int FE_PER_TICK = 80;
    public static final int HOLD = 64;

    public final class Battery extends EnergyStorage {
        Battery() {
            super(CAPACITY, MAX_INPUT, 0);
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int got = super.receiveEnergy(amount, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }

        boolean spend(int amount) {
            if (energy < amount) return false;
            energy -= amount;
            return true;
        }
    }

    public final Battery energy = new Battery();
    private int goop;
    private int enriched;
    private int progress;

    /** Slot 0 takes Company Goop (Goop Blocks count as 9); slot 1 hands out Enriched Goop. */
    public final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return 2;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            if (slot == 0) return goop > 0 ? new ItemStack(ModItems.COMPANY_GOOP.get(), goop) : ItemStack.EMPTY;
            return enriched > 0 ? new ItemStack(ModItems.ENRICHED_GOOP.get(), enriched) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (slot != 0) return stack;
            return insertGoop(stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot != 1 || enriched <= 0) return ItemStack.EMPTY;
            int n = Math.min(amount, enriched);
            if (!simulate) {
                enriched -= n;
                setChanged();
            }
            return new ItemStack(ModItems.ENRICHED_GOOP.get(), n);
        }

        @Override
        public int getSlotLimit(int slot) {
            return HOLD;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == 0 && goopIn(stack) > 0;
        }
    };

    /** Drain-only: finished Enriched Goop leaves as Liquid Enriched Goop, 125 mB each, whole items only. */
    public final IFluidHandler liquid = new IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank) {
            return enriched > 0 ? GoopFluids.enriched(enriched) : FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int tank) {
            return HOLD * GoopFluids.MB_PER_ITEM;
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack) {
            return false;
        }

        @Override
        public int fill(FluidStack resource, FluidAction action) {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action) {
            if (resource.isEmpty() || !resource.is(GoopFluids.ENRICHED.get())) return FluidStack.EMPTY;
            return drain(resource.getAmount(), action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action) {
            int items = Math.min(maxDrain / GoopFluids.MB_PER_ITEM, enriched);
            if (items <= 0) return FluidStack.EMPTY;
            if (action.execute()) {
                enriched -= items;
                setChanged();
            }
            return GoopFluids.enriched(items);
        }
    };

    public GoopEnricherBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GOOP_ENRICHER.get(), pos, state);
    }

    private static int goopIn(ItemStack stack) {
        if (stack.is(ModItems.COMPANY_GOOP.get())) return 1;
        if (stack.is(ModItems.GOOP_BLOCK.get())) return 9;
        return 0;
    }

    /** Puts Goop in; returns what didn't fit. */
    public ItemStack insertGoop(ItemStack stack, boolean simulate) {
        int each = goopIn(stack);
        if (each <= 0) return stack;
        int fits = Math.min(stack.getCount(), (HOLD - goop) / each);
        if (fits <= 0) return stack;
        if (!simulate) {
            goop += fits * each;
            setChanged();
        }
        return stack.copyWithCount(stack.getCount() - fits);
    }

    /** Takes out every finished Enriched Goop. */
    public int takeEnriched() {
        int n = enriched;
        enriched = 0;
        if (n > 0) setChanged();
        return n;
    }

    /** Admin and test hook: sets the finished Enriched Goop waiting inside. */
    public void setEnriched(int n) {
        enriched = Math.max(0, Math.min(HOLD, n));
        setChanged();
    }

    public int goop() {
        return goop;
    }

    public int enriched() {
        return enriched;
    }

    public int stored() {
        return energy.getEnergyStored();
    }

    public int progressPercent() {
        return progress * 100 / TICKS_PER_ITEM;
    }

    public void serverTick() {
        boolean working = goop >= GOOP_PER_ITEM && enriched < HOLD && energy.spend(FE_PER_TICK);
        if (working) {
            progress++;
            if (progress >= TICKS_PER_ITEM) {
                progress = 0;
                goop -= GOOP_PER_ITEM;
                enriched++;
            }
            setChanged();
        }
        BlockState state = getBlockState();
        if (level != null && state.hasProperty(GoopEnricherBlock.LIT) && state.getValue(GoopEnricherBlock.LIT) != working
                && level.getGameTime() % 10 == 0) {
            level.setBlock(worldPosition, state.setValue(GoopEnricherBlock.LIT, working), 3);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("energy", energy.serializeNBT(registries));
        tag.putInt("goop", goop);
        tag.putInt("enriched", enriched);
        tag.putInt("progress", progress);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy")) energy.deserializeNBT(registries, tag.get("energy"));
        goop = tag.getInt("goop");
        enriched = tag.getInt("enriched");
        progress = tag.getInt("progress");
    }
}
