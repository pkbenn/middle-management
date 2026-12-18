package com.middlemanagement.security;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.energy.EnergyStorage;
import org.jetbrains.annotations.Nullable;

/**
 * The Harmony Projector. While it runs, nothing within {@link #RADIUS} blocks can die (a killing blow leaves 1 health,
 * costs {@link #SAVE_COST} FE and can't happen again to the same creature for {@link #SAVE_COOLDOWN} ticks) and no
 * explosion breaks a block or hurts anything inside. It burns {@link #UPKEEP} FE a tick. Run dry (an Energy Siphon,
 * a Severance Pulse, a cut cable) it needs {@link #WARMUP} ticks of steady power before the field comes back, and
 * projectors don't stack: one won't start within {@link #SPACING} blocks of another running one.
 */
public class HarmonyProjectorBlockEntity extends BlockEntity {
    public static final int RADIUS = 12, SPACING = 32, WARMUP = 600, SAVE_COOLDOWN = 600;
    public static final int CAPACITY = 10_000_000, UPKEEP = 2_000, SAVE_COST = 500_000;

    /** Running projectors, by dimension. */
    private static final Map<ResourceKey<Level>, Set<BlockPos>> ACTIVE = new ConcurrentHashMap<>();

    public final class Battery extends EnergyStorage {
        Battery() {
            // Lets power out on purpose: a Siphon or a Pulse can starve it.
            super(CAPACITY, 200_000, CAPACITY);
        }

        @Override
        public int receiveEnergy(int amount, boolean simulate) {
            int got = super.receiveEnergy(amount, simulate);
            if (got > 0 && !simulate) setChanged();
            return got;
        }

        @Override
        public int extractEnergy(int amount, boolean simulate) {
            int got = super.extractEnergy(amount, simulate);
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
    private int warm;

    public HarmonyProjectorBlockEntity(BlockPos pos, BlockState state) {
        super(Security.PROJECTOR_BE.get(), pos, state);
    }

    public boolean running() {
        return warm >= WARMUP;
    }

    public int warmupLeft() {
        return Math.max(0, WARMUP - warm);
    }

    String status() {
        return running() ? "middlemanagement.harmony.on" : "middlemanagement.harmony.warming";
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, HarmonyProjectorBlockEntity be) {
        Set<BlockPos> active = ACTIVE.computeIfAbsent(level.dimension(), k -> ConcurrentHashMap.newKeySet());
        active.removeIf(p -> !level.isLoaded(p) || !(level.getBlockEntity(p) instanceof HarmonyProjectorBlockEntity));
        boolean crowded = active.stream().anyMatch(p -> !p.equals(pos) && p.distSqr(pos) < SPACING * SPACING);
        if (crowded || !be.energy.spend(UPKEEP)) {
            be.warm = 0;
        } else if (be.warm < WARMUP) {
            be.warm++;
        }
        boolean on = be.running();
        if (on) active.add(pos.immutable()); else active.remove(pos);
        if (state.getValue(HarmonyProjectorBlock.ACTIVE) != on) level.setBlock(pos, state.setValue(HarmonyProjectorBlock.ACTIVE, on), 3);
        if (on && level.getGameTime() % 40 == 0 && level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.01);
        }
        be.setChanged();
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level != null) {
            Set<BlockPos> active = ACTIVE.get(level.dimension());
            if (active != null) active.remove(worldPosition);
        }
    }

    /** The running projector whose field covers {@code at}, or null. */
    @Nullable
    public static HarmonyProjectorBlockEntity covering(Level level, Vec3 at) {
        Set<BlockPos> active = ACTIVE.get(level.dimension());
        if (active == null || active.isEmpty()) return null;
        for (BlockPos p : active) {
            if (Math.abs(p.getX() + 0.5 - at.x) <= RADIUS + 0.5 && Math.abs(p.getY() + 0.5 - at.y) <= RADIUS + 0.5
                    && Math.abs(p.getZ() + 0.5 - at.z) <= RADIUS + 0.5
                    && level.isLoaded(p) && level.getBlockEntity(p) instanceof HarmonyProjectorBlockEntity be && be.running()) {
                return be;
            }
        }
        return null;
    }

    /** Pays for one saved life. False if the battery can't cover it. */
    boolean paySave() {
        if (!energy.spend(SAVE_COST)) return false;
        setChanged();
        return true;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("energy", energy.serializeNBT(registries));
        tag.putInt("warm", warm);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("energy")) energy.deserializeNBT(registries, tag.get("energy"));
        warm = tag.getInt("warm");
    }
}
