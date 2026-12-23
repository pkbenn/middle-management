package com.middlemanagement.goop;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.Map;

/**
 * Goop is alive, and a goop block gets full. Each block can pay out {@code goop.blockAppetitePerHour} goop an hour
 * (256, four stacks) from the mobs it digests.
 *
 * <p>How: every block has a belly that holds one hour's worth and empties at that same rate. A meal pays in full
 * while there's room; once the belly is full, the block still digests (so farms never cram) but keeps the goop
 * for itself, paying only as fast as it settles. So a modest farm is never touched, a huge one is capped per block,
 * and more goop blocks in a wider kill floor means more goop.
 *
 * <p>Breaking a goop block and putting it back empties it (the person's call: a player who tends the farm gets more
 * out of it than one who leaves it running overnight).
 *
 * <p>Enriched Goop Blocks never get full (the person's call: same goop per mob, but made for farms left running). Past the
 * same hourly amount they need upkeep instead (0.9.7): {@code goop.upkeepFePerGoop} of power for each goop, from
 * {@link FarmPower}. Without it they pay {@link #UNPOWERED} of what's over, so a farm with no cable slows and never stops.
 *
 * <p>Kept in memory only: a full block empties within the hour anyway, so a restart just counts as a reset.
 */
public final class GoopAppetite {
    public static final double TICKS_PER_HOUR = 72000.0;

    /** {belly in blobs, game time of the last update, game time of the last burp}. */
    private static final Map<ResourceKey<Level>, Long2ObjectOpenHashMap<double[]>> BELLIES = new HashMap<>();
    private static long lastSweep;

    /** What an Enriched Goop Block without power pays of the goop past its hourly amount. */
    public static final double UNPOWERED = 0.5;
    /** When each player was last told a farm near them wants power, so it's said once an hour at most. */
    private static final Map<java.util.UUID, Long> TOLD = new HashMap<>();

    private GoopAppetite() {}

    /** What one block can hold, and pay, in an hour, in blobs. 0 = no limit. */
    public static double capacity() {
        return OfficeConfig.goopBlockAppetitePerHour() * 9.0;
    }

    public static boolean neverFull(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(ModBlocks.ENRICHED_GOOP_BLOCK.get());
    }

    private static double[] belly(ServerLevel level, BlockPos pos, boolean create) {
        Long2ObjectOpenHashMap<double[]> map = BELLIES.computeIfAbsent(level.dimension(), k -> new Long2ObjectOpenHashMap<>());
        double[] b = map.get(pos.asLong());
        long now = level.getGameTime();
        if (b == null) {
            if (!create) return null;
            b = new double[] {0, now, -1_000_000};
            map.put(pos.asLong(), b);
        }
        double dt = now - b[1];
        if (dt > 0) {
            b[0] = Math.max(0, b[0] - capacity() * dt / TICKS_PER_HOUR);
            b[1] = now;
        }
        return b;
    }

    /** Blobs a meal of {@code blobs} actually pays on the block at {@code pos}; the block eats the rest. */
    public static double digest(ServerLevel level, BlockPos pos, double blobs) {
        double cap = capacity() * com.middlemanagement.department.DepartmentService.farmCapFactor(level, pos);
        if (cap <= 0 || blobs <= 0) return blobs;
        sweep(level);
        double[] b = belly(level, pos, true);
        double paid = Math.max(0, Math.min(blobs, cap - b[0]));
        b[0] += paid;
        if (neverFull(level, pos)) {
            double over = blobs - paid;
            long fe = (long) Math.ceil(over / 9.0 * OfficeConfig.goopUpkeepFePerGoop());
            if (over <= 0 || FarmPower.draw(level, pos, fe)) return blobs;
            askForPower(level, pos);
            return paid + over * UNPOWERED;
        }
        if (b[0] >= cap - 1e-6 && level.getGameTime() - b[2] > 200) {
            b[2] = level.getGameTime();
            level.playSound(null, pos, SoundEvents.PLAYER_BURP, SoundSource.BLOCKS, 0.8F, 0.6F);
            level.sendParticles(ParticleTypes.SNEEZE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.01);
        }
        return paid;
    }

    private static void askForPower(ServerLevel level, BlockPos pos) {
        long now = level.getServer().overworld().getGameTime();
        for (var player : level.players()) {
            if (player.distanceToSqr(pos.getCenter()) > 48 * 48 || now - TOLD.getOrDefault(player.getUUID(), -72_000L) < 72_000) continue;
            TOLD.put(player.getUUID(), now);
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable("middlemanagement.goop.wants_power")
                    .withStyle(net.minecraft.ChatFormatting.GRAY, net.minecraft.ChatFormatting.ITALIC));
            level.playSound(null, pos, SoundEvents.PLAYER_BURP, SoundSource.BLOCKS, 0.8F, 0.4F);
        }
    }

    /** Share of the block's hourly room left, 0 to 1 (1 = empty and hungry). For the look-at overlay. */
    public static double appetite(ServerLevel level, BlockPos pos) {
        double cap = capacity();
        if (cap <= 0 || neverFull(level, pos)) return 1;
        double[] b = belly(level, pos, false);
        return b == null ? 1 : Math.max(0, (cap - b[0]) / cap);
    }

    /** The block was broken: whatever goes back in its place starts empty. */
    public static void forget(ServerLevel level, BlockPos pos) {
        Long2ObjectOpenHashMap<double[]> map = BELLIES.get(level.dimension());
        if (map != null) map.remove(pos.asLong());
        FarmPower.forget(level, pos);
    }

    /** Forget blocks that have emptied, once a minute. */
    private static void sweep(ServerLevel level) {
        long now = level.getGameTime();
        if (Math.abs(now - lastSweep) < 1200) return;
        lastSweep = now;
        Long2ObjectOpenHashMap<double[]> map = BELLIES.get(level.dimension());
        if (map == null) return;
        double perTick = capacity() / TICKS_PER_HOUR;
        map.long2ObjectEntrySet().removeIf(e -> e.getValue()[0] - perTick * (now - e.getValue()[1]) <= 0);
    }

    /** For tests: forget every block. */
    public static void reset() {
        BELLIES.clear();
        TOLD.clear();
        FarmPower.reset();
    }
}
