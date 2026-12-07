package com.middlemanagement.transit;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

/** Server-wide switch for company ship traffic (/middlemanagement transit on|off). Stored with the overworld. */
public class TransitData extends SavedData {
    private static final String NAME = "middlemanagement_transit";
    private static final SavedData.Factory<TransitData> FACTORY = new SavedData.Factory<>(TransitData::new, TransitData::load, null);

    public boolean enabled = true;

    public static TransitData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    private static TransitData load(CompoundTag tag, HolderLookup.Provider registries) {
        TransitData data = new TransitData();
        data.enabled = !tag.contains("enabled") || tag.getBoolean("enabled");
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean("enabled", enabled);
        return tag;
    }
}
