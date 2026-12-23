package com.middlemanagement.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * One surprise visitor per player every 20 minutes, across every mod in the pack that sends them. The mods share this
 * number on the player, so the key and its meaning can't change on our side alone: overworld game time of the last one.
 */
public final class Surprises {
    private static final String KEY = "slap_last_surprise";
    private static final long GAP = 24_000;

    private Surprises() {}

    public static boolean due(ServerPlayer player) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (!kept.contains(KEY)) return true;
        long since = now(player.server) - kept.getLong(KEY);
        return since < 0 || since >= GAP;
    }

    /** Call once the visitor has really turned up. */
    public static void note(ServerPlayer player) {
        CompoundTag kept = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        kept.putLong(KEY, now(player.server));
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, kept);
    }

    private static long now(MinecraftServer server) {
        return server.overworld().getGameTime();
    }
}
