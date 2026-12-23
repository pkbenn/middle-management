package com.middlemanagement.ending;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Living goop gets up out of goop grass near players (round 15). Every {@link #INTERVAL} ticks each player has a one in
 * {@link #ODDS} chance of one appearing on goop grass {@link #MIN_DISTANCE} to {@link #MAX_DISTANCE} blocks away, until
 * there are {@code takeover.livingGoopPerPlayer} around them. It keeps happening after the stalemate: the grass stops
 * growing, it doesn't stop being alive. The World Seed is how you get rid of it.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class LivingGoopSpawner {
    private LivingGoopSpawner() {}

    static final int INTERVAL = 100, ODDS = 3, ATTEMPTS = 6;
    static final int MIN_DISTANCE = 16, MAX_DISTANCE = 40, COUNT_RADIUS = 48;

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % INTERVAL != 37 || !OfficeConfig.livingGoop()) return;
        // Company landscaping (the first early stage) is just lawn: nothing crawls out of it yet.
        if (TakeoverService.stage(server) == TakeoverService.LANDSCAPING) return;
        int cap = OfficeConfig.livingGoopPerPlayer() * (TakeoverService.active(server) ? 2 : 1);
        if (cap <= 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            if (level.getDifficulty() == Difficulty.PEACEFUL) continue;
            RandomSource random = player.getRandom();
            if (random.nextInt(ODDS) != 0) continue;
            if (level.getEntitiesOfClass(LivingGoopEntity.class, player.getBoundingBox().inflate(COUNT_RADIUS)).size() >= cap) continue;
            for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
                double angle = random.nextDouble() * Math.PI * 2;
                double dist = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
                int x = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
                int z = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                if (Math.abs(y - player.getBlockY()) > 24) continue;
                if (spawnAt(level, new BlockPos(x, y, z), random.nextInt(100) < 65 ? 2 : 4) != null) break;
            }
        }
    }

    /**
     * Living goop of the given size standing at {@code feet}, if the block under it is goop grass and there's room.
     * Returns null otherwise.
     */
    @Nullable
    public static LivingGoopEntity spawnAt(ServerLevel level, BlockPos feet, int size) {
        if (!level.getBlockState(feet.below()).is(ModBlocks.GOOP_GRASS.get())) return null;
        LivingGoopEntity goop = ModEntities.LIVING_GOOP.get().create(level);
        if (goop == null) return null;
        goop.setSize(size, true);
        goop.moveTo(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
        if (!level.noCollision(goop) || level.containsAnyLiquid(goop.getBoundingBox())) {
            goop.discard();
            return null;
        }
        level.addFreshEntity(goop);
        level.sendParticles(ParticleTypes.WHITE_ASH, goop.getX(), goop.getY() + 0.2, goop.getZ(), 20, 0.3 * size, 0.1, 0.3 * size, 0.01);
        level.playSound(null, feet, SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 0.8F, 0.6F);
        return goop;
    }
}
