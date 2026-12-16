package com.middlemanagement.wildlife;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Puts goop wildlife on goop land near players once the goop is spreading. Every {@link #INTERVAL} ticks each player
 * has a one in {@link #HERD_ODDS} chance of a small herd of goop animals turning up on goop grass 24 to 48 blocks away
 * (until {@link #MAX_ANIMALS} are around), and at night a one in {@link #FLOCK_ODDS} chance of a flock of three to five
 * drifters rising out of the lawn (until {@link #MAX_DRIFTERS}).
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class WildlifeSpawner {
    private WildlifeSpawner() {}

    static final int INTERVAL = 200, HERD_ODDS = 8, FLOCK_ODDS = 4, ATTEMPTS = 6;
    static final int MIN_DISTANCE = 24, MAX_DISTANCE = 48, COUNT_RADIUS = 64;
    public static final int MAX_ANIMALS = 6, MAX_DRIFTERS = 8, MAX_MOTHS = 12;

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % INTERVAL != 61) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator()) continue;
            ServerLevel level = player.serverLevel();
            if (!Assimilated.awake(level)) return;   // server-wide: the stage and the setting are the same for everyone
            RandomSource random = player.getRandom();
            if (random.nextInt(HERD_ODDS) == 0 && level.getEntitiesOfClass(net.minecraft.world.entity.animal.Animal.class,
                    player.getBoundingBox().inflate(COUNT_RADIUS), a -> a instanceof Assimilated.GoopAnimal).size() < MAX_ANIMALS) {
                BlockPos feet = goopSpot(level, player, random);
                if (feet != null) Assimilated.spawnHerd(level, feet, random);
            }
            if (GoopNestBlock.night(level) && random.nextInt(FLOCK_ODDS) == 0
                    && level.getEntitiesOfClass(GoopDrifterEntity.class, player.getBoundingBox().inflate(COUNT_RADIUS)).size() < MAX_DRIFTERS) {
                BlockPos feet = goopSpot(level, player, random);
                if (feet != null) spawnFlock(level, feet, 3 + random.nextInt(3), random);
            }
            // Goop Moths: harmless, glowing, drawn to lights.
            if (GoopNestBlock.night(level) && random.nextInt(FLOCK_ODDS) == 0
                    && level.getEntitiesOfClass(com.middlemanagement.life.GoopMothEntity.class, player.getBoundingBox().inflate(COUNT_RADIUS)).size() < MAX_MOTHS) {
                BlockPos feet = goopSpot(level, player, random);
                if (feet != null) {
                    for (int i = 0; i < 4 + random.nextInt(3); i++) {
                        var moth = ModEntities.GOOP_MOTH.get().create(level);
                        if (moth == null) break;
                        moth.moveTo(feet.getX() + random.nextDouble() * 4 - 2, feet.getY() + 1.5 + random.nextDouble() * 2, feet.getZ() + random.nextDouble() * 4 - 2, 0, 0);
                        level.addFreshEntity(moth);
                    }
                }
            }
        }
    }

    /** Standing room on goop grass 24 to 48 blocks from {@code player}, or null if none turned up. */
    @Nullable
    static BlockPos goopSpot(ServerLevel level, ServerPlayer player, RandomSource random) {
        for (int attempt = 0; attempt < ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double dist = MIN_DISTANCE + random.nextDouble() * (MAX_DISTANCE - MIN_DISTANCE);
            int x = (int) Math.floor(player.getX() + Math.cos(angle) * dist);
            int z = (int) Math.floor(player.getZ() + Math.sin(angle) * dist);
            if (!level.hasChunk(x >> 4, z >> 4)) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - player.getBlockY()) > 24) continue;
            BlockPos feet = new BlockPos(x, y, z);
            if (level.getBlockState(feet.below()).is(ModBlocks.GOOP_GRASS.get())) return feet;
        }
        return null;
    }

    /** {@code count} drifters rising out of the goop at {@code feet}. Returns how many came up. */
    public static int spawnFlock(ServerLevel level, BlockPos feet, int count, RandomSource random) {
        int made = 0;
        for (int i = 0; i < count; i++) {
            GoopDrifterEntity d = ModEntities.GOOP_DRIFTER.get().create(level);
            if (d == null) break;
            d.moveTo(feet.getX() + random.nextDouble() * 3 - 1, feet.getY() + 1 + random.nextDouble() * 2,
                    feet.getZ() + random.nextDouble() * 3 - 1, random.nextFloat() * 360F, 0);
            if (!level.noCollision(d)) {
                d.discard();
                continue;
            }
            level.addFreshEntity(d);
            level.sendParticles(ParticleTypes.WHITE_ASH, d.getX(), d.getY(), d.getZ(), 10, 0.2, 0.2, 0.2, 0.01);
            made++;
        }
        return made;
    }
}
