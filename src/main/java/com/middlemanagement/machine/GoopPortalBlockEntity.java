package com.middlemanagement.machine;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Goop Portal: a hole through to Home, where the goop is. Power comes through it, as much as you can take, up to
 * {@code goopPortal.fePerDay} each Minecraft day and {@code goopPortal.maxFePerTick} at once. It pushes into anything
 * that takes power on any of its six sides, and anything on any side can pull from it.
 */
public class GoopPortalBlockEntity extends BlockEntity {
    private static final long TICKS_PER_DAY = 24_000L;
    /** The day the count belongs to, and FE handed out that day. */
    private long day = -1, used;
    private long budgetTick = -1;
    private int budget;

    public GoopPortalBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.GOOP_PORTAL.get(), pos, state);
    }

    public static long quota() {
        return OfficeConfig.goopPortalFePerDay();
    }

    private void roll() {
        if (level == null) return;
        long d = level.getGameTime() / TICKS_PER_DAY;
        if (d != day) {
            day = d;
            used = 0;
            setChanged();
        }
    }

    /** FE still to come through today: endless unless a server owner set a daily limit (fePerDay above 0). */
    public long left() {
        roll();
        return quota() <= 0 ? Long.MAX_VALUE : Math.max(0, quota() - used);
    }

    public long used() {
        roll();
        return used;
    }

    /** Counts FE as already handed out today (tests, and admins who want to dial a portal down). */
    public void markUsed(long fe) {
        roll();
        used = Math.max(0, used + fe);
        budgetTick = -1;
        setChanged();
    }

    /** Ticks until the count resets. */
    public long ticksToReset() {
        return level == null ? 0 : TICKS_PER_DAY - level.getGameTime() % TICKS_PER_DAY;
    }

    /** What may still go out this tick. */
    private int budget() {
        if (level == null) return 0;
        long t = level.getGameTime();
        if (t != budgetTick) {
            budgetTick = t;
            budget = (int) Math.min(OfficeConfig.goopPortalMaxFePerTick(), left());
        }
        return budget;
    }

    private void spend(int n) {
        budget -= n;
        used += n;
        setChanged();
    }

    public final IEnergyStorage energy = new IEnergyStorage() {
        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            return 0;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            if (level == null || level.isClientSide() || amount <= 0) return 0;
            int n = Math.min(amount, budget());
            if (!simulate && n > 0) spend(n);
            return n;
        }

        @Override
        public int getEnergyStored() {
            return level == null ? 0 : (int) Math.min(Integer.MAX_VALUE, left());
        }

        @Override
        public int getMaxEnergyStored() {
            return quota() <= 0 ? Integer.MAX_VALUE : (int) Math.min(Integer.MAX_VALUE, quota());
        }

        @Override
        public boolean canExtract() {
            return true;
        }

        @Override
        public boolean canReceive() {
            return false;
        }
    };

    /** Pushes power into every neighbour that takes it, like any generator. */
    public void serverTick() {
        if (level == null) return;
        for (Direction d : Direction.values()) {
            int offer = budget();
            if (offer <= 0) return;
            IEnergyStorage target = level.getCapability(Capabilities.EnergyStorage.BLOCK, worldPosition.relative(d), d.getOpposite());
            if (target == null || target == energy || !target.canReceive()) continue;
            int took = target.receiveEnergy(offer, false);
            if (took > 0) spend(Math.min(took, offer));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("day", day);
        tag.putLong("used", used);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        day = tag.contains("day") ? tag.getLong("day") : -1;
        used = tag.getLong("used");
    }
}
