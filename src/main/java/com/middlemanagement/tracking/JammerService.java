package com.middlemanagement.tracking;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Keeps track of loaded Signal Jammers, and answers "is this spot jammed?". Server thread only. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class JammerService {
    private static final Map<ResourceKey<Level>, Set<BlockPos>> JAMMERS = new HashMap<>();

    private JammerService() {}

    static void add(Level level, BlockPos pos) {
        JAMMERS.computeIfAbsent(level.dimension(), k -> new HashSet<>()).add(pos.immutable());
    }

    static void remove(Level level, BlockPos pos) {
        Set<BlockPos> set = JAMMERS.get(level.dimension());
        if (set != null) set.remove(pos);
    }

    /** True if a running jammer covers {@code pos} (a square of jammer.radius around each jammer, full height). */
    public static boolean isJammed(ServerLevel level, BlockPos pos) {
        Set<BlockPos> set = JAMMERS.get(level.dimension());
        if (set == null || set.isEmpty()) return false;
        int r = OfficeConfig.jammerRadius();
        for (BlockPos j : set) {
            if (Math.abs(j.getX() - pos.getX()) > r || Math.abs(j.getZ() - pos.getZ()) > r) continue;
            if (level.getBlockEntity(j) instanceof SignalJammerBlockEntity jammer && jammer.running()) return true;
        }
        return false;
    }

    public static boolean isJammed(net.minecraft.server.level.ServerPlayer player) {
        return isJammed(player.serverLevel(), player.blockPosition());
    }

    /** Players inside a running jammer right now, kept fresh once a second and sent to every client. */
    private static final Set<java.util.UUID> JAMMED_PLAYERS = new HashSet<>();

    public static boolean isJammed(java.util.UUID player) {
        return JAMMED_PLAYERS.contains(player);
    }

    @SubscribeEvent
    static void onServerTick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        net.minecraft.server.MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        Set<java.util.UUID> now = new HashSet<>();
        for (net.minecraft.server.level.ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (isJammed(p)) now.add(p.getUUID());
        }
        if (!now.equals(JAMMED_PLAYERS)) {
            JAMMED_PLAYERS.clear();
            JAMMED_PLAYERS.addAll(now);
            var payload = new com.middlemanagement.network.JammedPlayersPayload(java.util.List.copyOf(now));
            for (net.minecraft.server.level.ServerPlayer p : server.getPlayerList().getPlayers()) {
                com.middlemanagement.network.Net.send(p, payload);
            }
        }
    }

    @SubscribeEvent
    static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) {
            com.middlemanagement.network.Net.send(p, new com.middlemanagement.network.JammedPlayersPayload(java.util.List.copyOf(JAMMED_PLAYERS)));
        }
    }

    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        JAMMERS.clear();
        JAMMED_PLAYERS.clear();
    }
}
