package com.middlemanagement.economy;

import com.middlemanagement.network.Net;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.network.ValuesSyncPayload;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The value of every item, like EMC in ProjectE. Release 1 uses hand-set values only, from
 * data/&lt;namespace&gt;/middlemanagement/item_values/*.json:
 *
 * <pre>{ "values": { "minecraft:diamond": 8192, "#c:ingots/steel": 1024 } }</pre>
 *
 * An entry for a single item always beats an entry for a tag. Among files, later ones (by id, and higher datapacks)
 * win. Everything else is derived from recipes once the server's recipes are loaded ({@link RecipeValues}).
 *
 * Tag entries can only be resolved once tags are bound, so the table is rebuilt on TagsUpdatedEvent.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class ItemValues {
    private static Map<ResourceLocation, JsonElement> raw = Map.of();
    private static Map<Item, Long> values = Map.of();
    /** Hand-set values only, before recipe derivation. */
    private static Map<Item, Long> handValues = Map.of();
    /** Prices only the store uses ("shop_prices"): no goop value comes from them. */
    private static Map<Item, Long> shopPrices = Map.of();
    /** ProjectE works its EMC out during the datapack sync, so the store's prices are redone after it. */
    private static boolean shopStale;

    private ItemValues() {}

    public static void setRaw(Map<ResourceLocation, JsonElement> files) {
        raw = files;
    }

    /** Value of an item, or 0 if it has none (and so can't be bought). */
    public static long get(Item item) {
        return values.getOrDefault(item, 0L);
    }

    public static Map<Item, Long> all() {
        return values;
    }

    static void rebuild() {
        Map<Item, Long> fromTags = new HashMap<>();
        Map<Item, Long> fromItems = new HashMap<>();
        Map<Item, Long> shop = new HashMap<>();
        raw.forEach((file, json) -> {
            if (!json.isJsonObject() || !json.getAsJsonObject().has("values")) {
                MiddleManagement.LOGGER.error("Item value file {} needs a \"values\" object", file);
                return;
            }
            if (json.getAsJsonObject().has("shop_prices")) {
                json.getAsJsonObject().getAsJsonObject("shop_prices").entrySet().forEach(e -> {
                    ResourceLocation id = ResourceLocation.tryParse(e.getKey());
                    if (id != null && BuiltInRegistries.ITEM.containsKey(id)) shop.put(BuiltInRegistries.ITEM.get(id), e.getValue().getAsLong());
                });
            }
            JsonObject obj = json.getAsJsonObject().getAsJsonObject("values");
            for (Map.Entry<String, JsonElement> e : obj.entrySet()) {
                long value;
                try {
                    value = e.getValue().getAsLong();
                } catch (RuntimeException ex) {
                    MiddleManagement.LOGGER.warn("Item value {} in {} is not a number", e.getKey(), file);
                    continue;
                }
                String key = e.getKey();
                if (key.startsWith("#")) {
                    ResourceLocation tagId = ResourceLocation.tryParse(key.substring(1));
                    if (tagId == null) continue;
                    TagKey<Item> tag = TagKey.create(Registries.ITEM, tagId);
                    for (Holder<Item> holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
                        fromTags.put(holder.value(), value);
                    }
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(key);
                    if (id != null && BuiltInRegistries.ITEM.containsKey(id)) {
                        fromItems.put(BuiltInRegistries.ITEM.get(id), value);
                    }
                }
            }
        });
        Map<Item, Long> merged = new HashMap<>(fromTags);
        merged.putAll(fromItems);
        merged.values().removeIf(v -> v <= 0);
        handValues = merged;
        values = merged;
        shopPrices = shop;
        MiddleManagement.LOGGER.info("Middle Management priced {} items", merged.size());
    }

    @SubscribeEvent
    static void onTagsUpdated(TagsUpdatedEvent event) {
        if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) {
            return;
        }
        rebuild();
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server != null) {
            deriveFromRecipes(server);
            ValuesSyncPayload payload = syncPayload();
            server.getPlayerList().getPlayers().forEach(p -> Net.send(p, payload));
        }
    }

    /** Adds recipe-derived values for every item the hand tables don't cover. */
    public static void deriveFromRecipes(MinecraftServer server) {
        Map<Item, Long> merged = new HashMap<>(handValues);
        try {
            merged.putAll(RecipeValues.derive(server.getRecipeManager(), server.registryAccess(), handValues));
        } catch (RuntimeException e) {
            MiddleManagement.LOGGER.error("Deriving item values from recipes failed; using hand-set values only", e);
        }
        values = merged;
        computeShop(server);
        shopStale = net.neoforged.fml.ModList.get().isLoaded("projecte");
    }

    private static void computeShop(MinecraftServer server) {
        try {
            ShopTable.compute(server.getRecipeManager(), server.registryAccess(), values, shopPrices);
        } catch (RuntimeException e) {
            MiddleManagement.LOGGER.error("Working out the store's levels and prices failed", e);
        }
    }

    @SubscribeEvent
    static void onServerStarted(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        // On world load the tags arrive before the server exists, so recipes are worked through here.
        deriveFromRecipes(event.getServer());
        ValuesSyncPayload payload = syncPayload();
        event.getServer().getPlayerList().getPlayers().forEach(p -> Net.send(p, payload));
    }

    @SubscribeEvent(priority = net.neoforged.bus.api.EventPriority.LOWEST)
    static void onDatapackSync(OnDatapackSyncEvent event) {
        if (shopStale) {
            shopStale = false;
            computeShop(event.getPlayerList().getServer());
        }
        // Fires on login (for that player) and after /reload (for everyone).
        ValuesSyncPayload payload = syncPayload();
        event.getRelevantPlayers().forEach(p -> Net.send(p, payload));
    }

    public static ValuesSyncPayload syncPayload() {
        CompoundTag v = new CompoundTag();
        values.forEach((item, value) -> v.putLong(BuiltInRegistries.ITEM.getKey(item).toString(), value));
        CompoundTag s = new CompoundTag();
        for (SampleEntry e : com.middlemanagement.data.OfficeData.samples()) {
            s.put(e.item(), e.save());
        }
        return new ValuesSyncPayload(v, s, ShopTable.save());
    }

    /** Writes every item without a value, grouped by mod, so a server owner can price them. */
    public static Path writeUnpricedReport(MinecraftServer server) throws IOException {
        Map<String, List<String>> byMod = new TreeMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (get(item) > 0 || ShopTable.get(item) != null || ShopRules.isExcluded(item)) continue;
            ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
            byMod.computeIfAbsent(id.getNamespace(), k -> new ArrayList<>()).add(id.toString());
        }
        StringBuilder out = new StringBuilder("# Items with no Middle Management value, by mod. Add them to a datapack file under\n")
                .append("# data/<namespace>/middlemanagement/item_values/ to make them buyable.\n");
        byMod.forEach((mod, ids) -> {
            out.append("\n## ").append(mod).append(" (").append(ids.size()).append(")\n");
            ids.stream().sorted().forEach(id -> out.append(id).append('\n'));
        });
        Path path = server.getWorldPath(LevelResource.ROOT).resolve("middlemanagement-unpriced.txt");
        Files.writeString(path, out.toString());
        return path;
    }
}
