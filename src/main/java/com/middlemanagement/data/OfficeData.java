package com.middlemanagement.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.RewardOption;
import com.middlemanagement.career.TaskTemplate;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.economy.SampleEntry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Loads the mod's tunable data from datapacks. Each kind lives in its own folder under data/&lt;namespace&gt;/middlemanagement/:
 * <ul>
 *   <li>tasks/*.json: task templates for the desk board and directives</li>
 *   <li>rewards/level_N.json: pick-1-of-3 promotion reward pools</li>
 *   <li>item_values/*.json: hand-set item values (files later in a pack override earlier ones)</li>
 *   <li>samples/*.json: what the Biodiversity Program buys</li>
 * </ul>
 * Everything reloads with /reload.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class OfficeData {
    private static final Gson GSON = new GsonBuilder().create();

    private static Map<String, TaskTemplate> tasks = Map.of();
    private static Map<Integer, List<RewardOption>> rewards = Map.of();
    private static List<SampleEntry> samples = List.of();

    private OfficeData() {}

    public static Map<String, TaskTemplate> tasks() {
        return tasks;
    }

    public static List<RewardOption> rewardsFor(int level) {
        return rewards.getOrDefault(level, List.of());
    }

    public static List<SampleEntry> samples() {
        return samples;
    }

    @SubscribeEvent
    static void onAddReloadListeners(AddReloadListenerEvent event) {
        event.addListener(new Listener("middlemanagement/tasks") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                Map<String, TaskTemplate> loaded = new LinkedHashMap<>();
                new TreeMap<>(files).forEach((id, json) -> TaskTemplate.FILE_CODEC.parse(JsonOps.INSTANCE, json)
                        .resultOrPartial(err -> MiddleManagement.LOGGER.error("Bad task file {}: {}", id, err))
                        .ifPresent(list -> {
                            for (int i = 0; i < list.size(); i++) {
                                loaded.put(id + "#" + i, list.get(i));
                            }
                        }));
                tasks = Collections.unmodifiableMap(loaded);
                MiddleManagement.LOGGER.info("Loaded {} Middle Management task templates", loaded.size());
            }
        });
        event.addListener(new Listener("middlemanagement/rewards") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                Map<Integer, List<RewardOption>> loaded = new HashMap<>();
                files.forEach((id, json) -> {
                    String path = id.getPath();
                    if (!path.startsWith("level_")) {
                        return;
                    }
                    int level;
                    try {
                        level = Integer.parseInt(path.substring("level_".length()));
                    } catch (NumberFormatException e) {
                        MiddleManagement.LOGGER.error("Reward file {} should be named level_<number>", id);
                        return;
                    }
                    RewardOption.FILE_CODEC.parse(JsonOps.INSTANCE, json)
                            .resultOrPartial(err -> MiddleManagement.LOGGER.error("Bad reward file {}: {}", id, err))
                            .ifPresent(list -> loaded.computeIfAbsent(level, l -> new ArrayList<>()).addAll(list));
                });
                rewards = loaded;
            }
        });
        event.addListener(new Listener("middlemanagement/item_values") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                ItemValues.setRaw(new TreeMap<>(files));
            }
        });
        event.addListener(new Listener("middlemanagement/samples") {
            @Override
            protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
                List<SampleEntry> loaded = new ArrayList<>();
                new TreeMap<>(files).forEach((id, json) -> SampleEntry.FILE_CODEC.parse(JsonOps.INSTANCE, json)
                        .resultOrPartial(err -> MiddleManagement.LOGGER.error("Bad samples file {}: {}", id, err))
                        .ifPresent(loaded::addAll));
                samples = List.copyOf(loaded);
            }
        });
    }

    private abstract static class Listener extends SimpleJsonResourceReloadListener {
        Listener(String directory) {
            super(GSON, directory);
        }
    }
}
