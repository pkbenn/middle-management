package com.middlemanagement.machine;

import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.EnergyStorage;

/** Holds the Synthesizer's power (FE, from any mod's cables or generators). Players see it on the screen. */
public class SynthesizerBlockEntity extends BlockEntity {
    public static final int CAPACITY = 4_000_000;
    public static final int MAX_INPUT = 40_000;

    private int lastSynced = -1;

    /** Accepts power from cables; never gives any back. */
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

        /** Client side: the stored amount from the last block update. */
        void set(int amount) {
            energy = Math.max(0, Math.min(capacity, amount));
        }
    }

    public final Battery energy = new Battery();

    public SynthesizerBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SYNTHESIZER.get(), pos, state);
    }

    public int stored() {
        return energy.getEnergyStored();
    }

    /** Spends power; returns false (and spends nothing) if there isn't enough. */
    public boolean spend(int amount) {
        if (!energy.spend(amount)) return false;
        setChanged();
        sync();
        return true;
    }

    public void serverTick() {
        // Keep open screens roughly up to date without spamming packets.
        if (level != null && level.getGameTime() % 20 == 0 && lastSynced != stored()) sync();
    }

    private void sync() {
        if (level == null || level.isClientSide()) return;
        lastSynced = stored();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("energy", energy.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy")) energy.set(tag.getInt("energy"));
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
