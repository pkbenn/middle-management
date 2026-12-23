package com.middlemanagement.machine;

import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.economy.ShopRules;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * Reclamation Unit: turns items into Company Goop at 10% of their value, one item a second. Goop goes into a
 * container underneath if there is one, otherwise it waits inside (take it out by hand, or with a hopper).
 * Hoppers and pipes can feed the 9 input slots.
 */
public class ReclamationBlockEntity extends BlockEntity {
    public static final int INPUT_SLOTS = 9;
    public static final int BUFFER_MAX = 9 * 64;
    public static final double RATE = 0.10;
    public static final long GOOP_VALUE = 64;
    private static final int TICKS_PER_ITEM = 20;

    @Nullable
    private UUID owner;
    private double progressValue;
    private int goopReady;
    private int cooldown;

    final ItemStackHandler input = new ItemStackHandler(INPUT_SLOTS) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return accepts(stack);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    /** What hoppers and pipes see: 9 insert-only input slots plus one extract-only Goop slot. */
    public final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return INPUT_SLOTS + 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return slot < INPUT_SLOTS ? input.getStackInSlot(slot)
                    : goopReady > 0 ? new ItemStack(ModItems.COMPANY_GOOP.get(), Math.min(64, goopReady)) : ItemStack.EMPTY;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return slot < INPUT_SLOTS ? input.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (slot < INPUT_SLOTS || goopReady <= 0) return ItemStack.EMPTY;
            int n = Math.min(Math.min(amount, 64), goopReady);
            if (!simulate) {
                goopReady -= n;
                setChanged();
            }
            return new ItemStack(ModItems.COMPANY_GOOP.get(), n);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot < INPUT_SLOTS && accepts(stack);
        }
    };

    public ReclamationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.RECLAMATION.get(), pos, state);
    }

    /** Anything with a value, except Goop itself and things the company won't take (creative items...). */
    public static boolean accepts(ItemStack stack) {
        if (stack.isEmpty() || stack.is(ModItems.COMPANY_GOOP.get()) || stack.is(ModItems.GOOP_BLOCK.get())
                || stack.is(ModItems.GOOP_BLOB.get()) || stack.is(ModItems.KEYCARD.get())) {
            return false;
        }
        return ItemValues.get(stack.getItem()) > 0 && !ShopRules.isExcluded(stack.getItem())
                && com.middlemanagement.economy.EconomyService.takesLoose(stack.getItem());
    }

    public void serverTick() {
        if (level == null) return;
        if (goopReady > 0) pushDown();
        if (--cooldown > 0) return;
        cooldown = TICKS_PER_ITEM;
        if (goopReady >= BUFFER_MAX) return;
        for (int i = 0; i < INPUT_SLOTS; i++) {
            ItemStack one = input.extractItem(i, 1, false);
            if (one.isEmpty()) continue;
            progressValue += ItemValues.get(one.getItem()) * RATE;
            int made = (int) (progressValue / GOOP_VALUE);
            if (made > 0) {
                goopReady = Math.min(BUFFER_MAX, goopReady + made);
                progressValue -= made * GOOP_VALUE;
            }
            setChanged();
            return;
        }
    }

    private void pushDown() {
        IItemHandler below = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.below(), Direction.UP);
        if (below == null) return;
        ItemStack goop = new ItemStack(ModItems.COMPANY_GOOP.get(), Math.min(64, goopReady));
        ItemStack left = ItemHandlerHelper.insertItemStacked(below, goop, false);
        int moved = goop.getCount() - left.getCount();
        if (moved > 0) {
            goopReady -= moved;
            setChanged();
        }
    }

    public int queued() {
        int n = 0;
        for (int i = 0; i < INPUT_SLOTS; i++) n += input.getStackInSlot(i).getCount();
        return n;
    }

    public int goopReady() {
        return goopReady;
    }

    public int progressPercent() {
        return (int) (progressValue * 100 / GOOP_VALUE);
    }

    public int takeGoop() {
        int n = goopReady;
        goopReady = 0;
        setChanged();
        return n;
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("input", input.serializeNBT(registries));
        tag.putDouble("progress", progressValue);
        tag.putInt("goop", goopReady);
        if (owner != null) tag.putUUID("owner", owner);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        input.deserializeNBT(registries, tag.getCompound("input"));
        progressValue = tag.getDouble("progress");
        goopReady = tag.getInt("goop");
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
    }
}
