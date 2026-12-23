package com.middlemanagement.goop;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

import java.util.HashMap;
import java.util.Map;

/**
 * Upkeep for large goop farms. Enriched Goop Blocks take power from any cable, and one with power feeds every other
 * within {@link #REACH} blocks, so a farm needs one cable and not one per block. See {@link GoopAppetite} for the rule.
 *
 * <p>The charge is in memory only: it's a few minutes' buffer, and the cable fills it again after a restart.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class FarmPower {
    /** What one block holds, in FE. */
    public static final int CAPACITY = 1_000_000;
    public static final int REACH = 16;

    private static final Map<ResourceKey<Level>, Long2IntOpenHashMap> CHARGE = new HashMap<>();

    private FarmPower() {}

    @SubscribeEvent
    static void register(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.EnergyStorage.BLOCK, (level, pos, state, be, side) -> new Port(level, pos.immutable()),
                ModBlocks.ENRICHED_GOOP_BLOCK.get());
    }

    public static int stored(ServerLevel level, BlockPos pos) {
        Long2IntOpenHashMap map = CHARGE.get(level.dimension());
        return map == null ? 0 : map.get(pos.asLong());
    }

    /** Takes {@code fe} from the charged blocks around {@code pos}. Takes nothing and returns false if they hold less. */
    static boolean draw(ServerLevel level, BlockPos pos, long fe) {
        Long2IntOpenHashMap map = CHARGE.get(level.dimension());
        if (map == null || map.isEmpty()) return fe <= 0;
        long found = 0;
        var near = new java.util.ArrayList<Long2IntOpenHashMap.Entry>();
        for (var e : map.long2IntEntrySet()) {
            if (!pos.closerThan(BlockPos.of(e.getLongKey()), REACH)) continue;
            near.add(e);
            found += e.getIntValue();
            if (found >= fe) break;
        }
        if (found < fe) return false;
        for (var e : near) {
            int take = (int) Math.min(fe, e.getIntValue());
            e.setValue(e.getIntValue() - take);
            fe -= take;
        }
        return true;
    }

    static void forget(ServerLevel level, BlockPos pos) {
        Long2IntOpenHashMap map = CHARGE.get(level.dimension());
        if (map != null) map.remove(pos.asLong());
    }

    static void reset() {
        CHARGE.clear();
    }

    private record Port(Level level, BlockPos pos) implements IEnergyStorage {
        @Override
        public int receiveEnergy(int most, boolean simulate) {
            // A cable can keep hold of this after the block is gone.
            if (!(level instanceof ServerLevel server) || !level.getBlockState(pos).is(ModBlocks.ENRICHED_GOOP_BLOCK.get())) return 0;
            int stored = stored(server, pos);
            int take = Math.max(0, Math.min(most, CAPACITY - stored));
            if (!simulate && take > 0) CHARGE.computeIfAbsent(server.dimension(), k -> new Long2IntOpenHashMap()).put(pos.asLong(), stored + take);
            return take;
        }

        @Override
        public int extractEnergy(int most, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return level instanceof ServerLevel server ? stored(server, pos) : 0;
        }

        @Override
        public int getMaxEnergyStored() {
            return CAPACITY;
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return true;
        }
    }
}
