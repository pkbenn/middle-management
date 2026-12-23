package com.middlemanagement.client;

import com.middlemanagement.economy.SampleEntry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The item value table and sample list as the server last sent them. Used by the shop screen. */
public final class ClientValues {
    private static Map<Item, Long> values = Map.of();
    private static List<SampleEntry> samples = List.of();

    private ClientValues() {}

    public static Map<Item, Long> values() {
        return values;
    }

    public static List<SampleEntry> samples() {
        return samples;
    }

    /** Company value of a sample's item. */
    public static long valueOf(SampleEntry s) {
        ResourceLocation id = ResourceLocation.tryParse(s.item());
        return id == null ? 0 : values.getOrDefault(BuiltInRegistries.ITEM.get(id), 0L);
    }

    public static Map<String, com.middlemanagement.economy.SampleEntry> sampleMap() {
        Map<String, com.middlemanagement.economy.SampleEntry> map = new HashMap<>();
        samples.forEach(s -> map.put(s.item(), s));
        return map;
    }

    public static Set<String> sampleItems() {
        Set<String> set = new java.util.HashSet<>();
        samples.forEach(s -> set.add(s.item()));
        return set;
    }

    static void update(CompoundTag valueTag, CompoundTag sampleTag) {
        Map<Item, Long> v = new HashMap<>();
        for (String key : valueTag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                v.put(BuiltInRegistries.ITEM.get(id), valueTag.getLong(key));
            }
        }
        values = v;
        List<SampleEntry> s = new ArrayList<>();
        for (String key : sampleTag.getAllKeys()) {
            CompoundTag e = sampleTag.getCompound(key);
            s.add(new SampleEntry(key, e.getInt("lot")));
        }
        s.sort((a, b) -> Long.compare(com.middlemanagement.economy.EconomyService.lotBlobs(a, valueOf(a)), com.middlemanagement.economy.EconomyService.lotBlobs(b, valueOf(b))));
        samples = s;
    }
}
