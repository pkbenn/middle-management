package com.middlemanagement.desert;

import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import com.middlemanagement.MiddleManagement;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Difficulty;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Hides Sandbiters in desert and badlands sand around players, day or night: every {@link #INTERVAL} ticks each player
 * standing on sand there has a one in {@link #ODDS} chance of a pack of two to four turning up 8 to 20 blocks away, up to
 * {@link #MAX} around them. One in {@link #VEIN_ODDS} also brings a Veinworm, up to {@link #VEIN_MAX} near them.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class DesertSpawner {
    static final int INTERVAL = 200, ODDS = 3, MAX = 6, VEIN_ODDS = 10, VEIN_MAX = 2;

    private DesertSpawner() {}

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 83) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            if (!ElderWormEntity.targetable(player) || level.getDifficulty() == Difficulty.PEACEFUL) continue;
            if (!level.getBlockState(player.getOnPos()).is(BlockTags.SAND)) continue;
            // A lit camp or base is left alone, like vanilla spawning.
            if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, player.blockPosition()) >= 8) continue;
            var biome = level.getBiome(player.blockPosition());
            if (!biome.is(Tags.Biomes.IS_DESERT) && !biome.is(BiomeTags.IS_BADLANDS)) continue;
            // Veinworms come for everyone, charm or not: they carry Lifeblood.
            if (player.getRandom().nextInt(VEIN_ODDS) == 0
                    && level.getEntitiesOfClass(VeinwormEntity.class, player.getBoundingBox().inflate(64)).size() < VEIN_MAX) {
                SandbiterEntity.bury(ModEntities.VEINWORM.get(), level, away(player, 12, 14), 1, 2);
            }
            if (SandwalkerCharm.worn(player) || player.getRandom().nextInt(ODDS) != 0) continue;
            if (level.getEntitiesOfClass(SandbiterEntity.class, player.getBoundingBox().inflate(48), b -> !(b instanceof VeinwormEntity)).size() >= MAX) continue;
            SandbiterEntity.bury(level, away(player, 8, 12), 2 + player.getRandom().nextInt(3), 2);
        }
    }

    /** A spot {@code min} to {@code min + spread} blocks from the player, in a random direction. */
    private static BlockPos away(ServerPlayer player, int min, int spread) {
        double a = player.getRandom().nextDouble() * Math.PI * 2;
        double d = min + player.getRandom().nextDouble() * spread;
        return player.blockPosition().offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d));
    }
}
