package com.middlemanagement.desert;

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
 * standing on sand there has a one in {@link #ODDS} chance of one to three turning up 8 to 20 blocks away, up to
 * {@link #MAX} around them.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class DesertSpawner {
    static final int INTERVAL = 200, ODDS = 3, MAX = 6;

    private DesertSpawner() {}

    @SubscribeEvent
    static void onTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % INTERVAL != 83) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            if (!ElderWormEntity.targetable(player) || level.getDifficulty() == Difficulty.PEACEFUL) continue;
            if (!level.getBlockState(player.getOnPos()).is(BlockTags.SAND)) continue;
            // A lit camp or base is left alone, like vanilla spawning; charm wearers are ignored by biters anyway.
            if (level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, player.blockPosition()) >= 8 || SandwalkerCharm.worn(player)) continue;
            var biome = level.getBiome(player.blockPosition());
            if (!biome.is(Tags.Biomes.IS_DESERT) && !biome.is(BiomeTags.IS_BADLANDS)) continue;
            if (player.getRandom().nextInt(ODDS) != 0) continue;
            if (level.getEntitiesOfClass(SandbiterEntity.class, player.getBoundingBox().inflate(48)).size() >= MAX) continue;
            double a = player.getRandom().nextDouble() * Math.PI * 2;
            double d = 8 + player.getRandom().nextDouble() * 12;
            SandbiterEntity.bury(level, player.blockPosition().offset((int) (Math.cos(a) * d), 0, (int) (Math.sin(a) * d)),
                    1 + player.getRandom().nextInt(3), 2);
        }
    }
}
