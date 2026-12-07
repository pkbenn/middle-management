package com.middlemanagement.ending;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Now and then, at night, inside the takeover, the Founder is standing on the grass behind you. About once a night for
 * someone who stays out in it, never more than once every ten minutes for the same player.
 */
public final class FounderSighting {
    private FounderSighting() {}

    /** Chance per half-second check while every condition holds. */
    static final int ODDS = 1500;
    static final int COOLDOWN = 12_000;
    private static final Map<UUID, Long> LAST_SEEN = new HashMap<>();

    static void maybeAppear(ServerPlayer player, List<BlockPos> centers, double front) {
        if (!OfficeConfig.founderSightings() || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD || level.isDay()) return;
        RandomSource random = player.getRandom();
        if (random.nextInt(ODDS) != 0) return;
        long now = level.getGameTime();
        Long last = LAST_SEEN.get(player.getUUID());
        if (last != null && now - last < COOLDOWN) return;
        if (!TakeoverService.insideFront(player.getBlockX(), player.getBlockZ(), front, centers)) return;
        if (summonBehind(player) != null) LAST_SEEN.put(player.getUUID(), now);
    }

    /** Puts the Founder on Goop Grass 20 to 36 blocks behind {@code player}. Returns null if there's no grass back there. */
    @Nullable
    public static FounderEntity summonBehind(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.getEntitiesOfClass(FounderEntity.class, player.getBoundingBox().inflate(160)).isEmpty()) return null;
        RandomSource random = player.getRandom();
        for (int attempt = 0; attempt < 16; attempt++) {
            double angle = Math.toRadians(player.getYRot() + 180 + (random.nextDouble() - 0.5) * 120);
            double dist = 20 + random.nextDouble() * 16;
            int x = (int) Math.floor(player.getX() - Math.sin(angle) * dist);
            int z = (int) Math.floor(player.getZ() + Math.cos(angle) * dist);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos feet = new BlockPos(x, y, z);
            if (!level.getBlockState(feet.below()).is(ModBlocks.GOOP_GRASS.get())) continue;
            if (!level.getBlockState(feet).isAir() || !level.getBlockState(feet.above()).isAir()) continue;
            FounderEntity founder = ModEntities.FOUNDER.get().create(level);
            if (founder == null) return null;
            founder.moveTo(x + 0.5, y, z + 0.5, player.getYRot(), 0);
            level.addFreshEntity(founder);
            return founder;
        }
        return null;
    }
}
