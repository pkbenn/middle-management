package com.middlemanagement.union;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Keeps a Home Office Uplink in every tower's public lobby (between the fern and the filing cabinet on the east wall),
 * protects it from everyone but Union members, and puts it back once a broken one's downtime is over.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class UplinkService {
    /** Where the Uplink sits, relative to a tower's origin. */
    public static final BlockPos SPOT = new BlockPos(38, 1, 30);
    private static final int CHECK_TICKS = 200;

    private UplinkService() {}

    public static BlockPos uplinkPos(TowerData.Tower tower) {
        return tower.origin.offset(SPOT);
    }

    public static boolean down(MinecraftServer server, TowerData.Tower tower) {
        return tower.uplinkDownUntil > server.overworld().getGameTime();
    }

    /** A Union member broke this tower's Uplink: its front holds still for union.uplinkDownDays. */
    public static void broken(ServerLevel level, TowerData.Tower tower, @Nullable ServerPlayer by) {
        MinecraftServer server = level.getServer();
        tower.uplinkDownUntil = server.overworld().getGameTime() + OfficeConfig.uplinkDownDays() * 24000L;
        TowerData.get(level).setDirty();
        BlockPos at = uplinkPos(tower);
        level.playSound(null, at, SoundEvents.BEACON_DEACTIVATE, SoundSource.BLOCKS, 1.0F, 0.6F);
        Component msg = Component.translatable("middlemanagement.uplink.down", at.getX(), at.getZ(), OfficeConfig.uplinkDownDays())
                .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p != by && CareerService.get(p).hired) p.sendSystemMessage(msg);
        }
        if (by != null) {
            by.sendSystemMessage(Component.translatable("middlemanagement.union.uplink_broken", OfficeConfig.uplinkDownDays())
                    .withStyle(ChatFormatting.LIGHT_PURPLE));
        }
    }

    /** Company property: only Union members (and creative players) get to break an Uplink. */
    @SubscribeEvent
    static void onBreak(BlockEvent.BreakEvent event) {
        if (!event.getState().is(ModBlocks.UPLINK.get())) return;
        if (event.getPlayer().getAbilities().instabuild || UnionService.mayVandalize(event.getPlayer())) return;
        event.setCanceled(true);
        event.getPlayer().displayClientMessage(Component.translatable("middlemanagement.uplink.protected").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_TICKS != 71 || !OfficeConfig.unionEnabled()) return;
        long now = server.overworld().getGameTime();
        for (ServerLevel level : server.getAllLevels()) {
            boolean changed = false;
            for (TowerData.Tower t : TowerService.towers(level)) {
                if (t.builtFloors < 1) continue;
                BlockPos at = uplinkPos(t);
                if (!level.isLoaded(at)) continue;
                if (t.uplinkDownUntil > now) continue;
                if (level.getBlockState(at).isAir()) {
                    level.setBlock(at, ModBlocks.UPLINK.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH),
                            Block.UPDATE_ALL);
                }
                if (t.uplinkDownUntil != 0) {
                    t.uplinkDownUntil = 0;
                    changed = true;
                    level.playSound(null, at, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.0F, 0.8F);
                    Component msg = Component.translatable("middlemanagement.uplink.restored", at.getX(), at.getZ())
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC);
                    for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                        if (CareerService.get(p).hired) p.sendSystemMessage(msg);
                    }
                }
            }
            if (changed) TowerData.get(level).setDirty();
        }
    }
}
