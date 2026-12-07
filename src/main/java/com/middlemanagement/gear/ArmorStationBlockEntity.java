package com.middlemanagement.gear;

import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Armor Station: holds one Synergy piece, a donor armor piece to infuse, a module to install and fuel. Fuel goes into a
 * tank (in charge, see {@link SuitPower}) that tops up the Synergy piece sitting in the station. Needs no power.
 * Hoppers and pipes can feed fuel in from any side.
 */
public class ArmorStationBlockEntity extends BlockEntity {
    public static final int SUIT = 0, DONOR = 1, MODULE = 2, FUEL = 3;
    public static final int TANK_CAPACITY_CHARGE = 2_000;
    public static final int TANK_CAPACITY = TANK_CAPACITY_CHARGE * SuitPower.UNITS;
    /** Units moved from the tank into the suit piece per tick: ten charge, so a piece fills in about a second. */
    private static final int CHARGE_RATE = 10 * SuitPower.UNITS;

    private int tank;

    public final ItemStackHandler items = new ItemStackHandler(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return switch (slot) {
                case SUIT -> stack.getItem() instanceof SynergyArmorItem;
                case DONOR -> isDonor(stack);
                case MODULE -> stack.getItem() instanceof ModuleItem || stack.is(com.middlemanagement.registry.ModItems.SYNERGY_BATTERY.get());
                case FUEL -> SuitPower.fuelUnits(stack) > 0;
                default -> false;
            };
        }

        @Override
        public int getSlotLimit(int slot) {
            return slot == FUEL ? 64 : 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };

    /** What hoppers see: the fuel slot only, insert-only. */
    public final IItemHandler automation = new IItemHandler() {
        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return items.getStackInSlot(FUEL);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return items.insertItem(FUEL, stack, simulate);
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
            return SuitPower.fuelUnits(stack) > 0;
        }
    };

    public ArmorStationBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ARMOR_STATION.get(), pos, state);
    }

    /** Any wearable armor other than Synergy itself can be infused. */
    public static boolean isDonor(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof SynergyArmorItem) return false;
        return stack.getItem() instanceof ArmorItem || Equipable.get(stack) != null;
    }

    public int tank() {
        return tank;
    }

    /** Charge units per 125 mB of a fluid that fuels the tank, or 0. */
    static int unitsPerItem(net.neoforged.neoforge.fluids.FluidStack stack) {
        if (stack.isEmpty()) return 0;
        if (stack.is(com.middlemanagement.goop.GoopFluids.GOOP.get())) {
            return SuitPower.fuelUnits(new ItemStack(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get()));
        }
        if (stack.is(com.middlemanagement.goop.GoopFluids.ENRICHED.get())) {
            return SuitPower.fuelUnits(new ItemStack(com.middlemanagement.registry.ModItems.ENRICHED_GOOP.get()));
        }
        return 0;
    }

    /** Round 16: pipes from any side can pour Liquid Goop or Liquid Enriched Goop straight into the tank (fill only). */
    public final net.neoforged.neoforge.fluids.capability.IFluidHandler liquid = new net.neoforged.neoforge.fluids.capability.IFluidHandler() {
        @Override
        public int getTanks() {
            return 1;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack getFluidInTank(int t) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public int getTankCapacity(int t) {
            return 64 * com.middlemanagement.goop.GoopFluids.MB_PER_ITEM;
        }

        @Override
        public boolean isFluidValid(int t, net.neoforged.neoforge.fluids.FluidStack stack) {
            return unitsPerItem(stack) > 0;
        }

        @Override
        public int fill(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            int each = unitsPerItem(resource);
            if (each <= 0) return 0;
            int items = Math.min(resource.getAmount() / com.middlemanagement.goop.GoopFluids.MB_PER_ITEM, (TANK_CAPACITY - tank) / each);
            if (items <= 0) return 0;
            if (action.execute()) {
                tank += items * each;
                setChanged();
            }
            return items * com.middlemanagement.goop.GoopFluids.MB_PER_ITEM;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(net.neoforged.neoforge.fluids.FluidStack resource, FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }

        @Override
        public net.neoforged.neoforge.fluids.FluidStack drain(int maxDrain, FluidAction action) {
            return net.neoforged.neoforge.fluids.FluidStack.EMPTY;
        }
    };

    public void setTank(int units) {
        tank = Math.max(0, Math.min(TANK_CAPACITY, units));
        setChanged();
    }

    public void serverTick() {
        // Burn one fuel item a tick into the tank while there's room for it.
        ItemStack fuel = items.getStackInSlot(FUEL);
        int each = SuitPower.fuelUnits(fuel);
        if (each > 0 && tank + each <= TANK_CAPACITY) {
            tank += each;
            fuel.shrink(1);
            items.setStackInSlot(FUEL, fuel.isEmpty() ? ItemStack.EMPTY : fuel);
            setChanged();
        }
        // Top up the Synergy piece.
        ItemStack suit = items.getStackInSlot(SUIT);
        if (tank > 0 && suit.getItem() instanceof SynergyArmorItem) {
            int room = SuitPower.capacity(suit) - SuitPower.charge(suit);
            int move = Math.min(Math.min(room, tank), CHARGE_RATE);
            if (move > 0) {
                SuitPower.setCharge(suit, SuitPower.charge(suit) + move);
                tank -= move;
                setChanged();
            }
        }
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int i = 0; i < items.getSlots(); i++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), items.getStackInSlot(i));
            items.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("items", items.serializeNBT(registries));
        tag.putInt("tank", tank);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("items")) items.deserializeNBT(registries, tag.getCompound("items"));
        tank = Math.max(0, Math.min(TANK_CAPACITY, tag.getInt("tank")));
    }
}
