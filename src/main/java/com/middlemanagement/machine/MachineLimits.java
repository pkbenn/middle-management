package com.middlemanagement.machine;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Who owns which limited machines (Reclamation Units: 2 per player). Saved with the overworld. */
public final class MachineLimits extends SavedData {
    private static final String NAME = "middlemanagement_machines";
    private final Map<UUID, Set<String>> reclamation = new HashMap<>();

    public static MachineLimits get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(MachineLimits::new, MachineLimits::load, null), NAME);
    }

    private static String key(ResourceKey<Level> dim, BlockPos pos) {
        return dim.location() + "|" + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    public int count(UUID owner) {
        return reclamation.getOrDefault(owner, Set.of()).size();
    }

    public void add(UUID owner, ResourceKey<Level> dim, BlockPos pos) {
        reclamation.computeIfAbsent(owner, k -> new HashSet<>()).add(key(dim, pos));
        setDirty();
    }

    public void remove(UUID owner, ResourceKey<Level> dim, BlockPos pos) {
        Set<String> set = reclamation.get(owner);
        if (set != null && set.remove(key(dim, pos))) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag owners = new CompoundTag();
        reclamation.forEach((id, set) -> {
            ListTag list = new ListTag();
            set.forEach(s -> list.add(StringTag.valueOf(s)));
            owners.put(id.toString(), list);
        });
        tag.put("reclamation", owners);
        return tag;
    }

    private static MachineLimits load(CompoundTag tag, HolderLookup.Provider registries) {
        MachineLimits data = new MachineLimits();
        CompoundTag owners = tag.getCompound("reclamation");
        for (String id : owners.getAllKeys()) {
            try {
                Set<String> set = new HashSet<>();
                for (Tag t : owners.getList(id, Tag.TAG_STRING)) set.add(t.getAsString());
                data.reclamation.put(UUID.fromString(id), set);
            } catch (IllegalArgumentException ignored) {
                // skip a corrupt entry
            }
        }
        return data;
    }
}
