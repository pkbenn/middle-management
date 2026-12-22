package com.middlemanagement.economy;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Goop Blobs each player has uploaded through a Synthesizer. No limit. Kept with the world rather than on the player so
 * a machine fed by pipes keeps paying in while its owner is offline.
 */
public final class GoopAccounts extends SavedData {
    private static final String NAME = "middlemanagement_goop_accounts";

    private final Map<UUID, Long> blobs = new HashMap<>();

    public static GoopAccounts get(MinecraftServer server) {
        return server.overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(GoopAccounts::new, GoopAccounts::load, null), NAME);
    }

    public long balance(UUID player) {
        return blobs.getOrDefault(player, 0L);
    }

    /** Adds {@code amount} (negative to spend). The balance never goes below 0 or past what a long can hold. */
    public void add(UUID player, long amount) {
        long now = balance(player);
        long next = amount > Long.MAX_VALUE - now ? Long.MAX_VALUE : Math.max(0, now + amount);
        blobs.put(player, next);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag accounts = new CompoundTag();
        blobs.forEach((id, n) -> accounts.putLong(id.toString(), n));
        tag.put("accounts", accounts);
        return tag;
    }

    static GoopAccounts load(CompoundTag tag, HolderLookup.Provider registries) {
        GoopAccounts data = new GoopAccounts();
        CompoundTag accounts = tag.getCompound("accounts");
        for (String id : accounts.getAllKeys()) data.blobs.put(UUID.fromString(id), accounts.getLong(id));
        return data;
    }
}
