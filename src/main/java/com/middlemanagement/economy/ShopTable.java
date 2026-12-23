package com.middlemanagement.economy;

import com.google.gson.JsonElement;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModTags;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What the credit store sells: every item's unlock level and base price. Worked out on the server once recipes and
 * ProjectE's EMC are known, and sent to clients with the value table.
 *
 * <p>Vanilla and company items: the level is the {@code shop_level/N} tag they are in; no tag, not sold.
 * Other mods' items: the highest of their price band and any {@code shop_material/N} tag; a pack of 4 or 9 of one thing
 * takes the level of what's inside. The base price is the company value or the EMC, whichever is higher (a
 * {@code shop_prices} entry in an item value file adds a price that only the store uses). An item with neither is sold
 * at a high stand-in if nothing makes it, and refused if something does. Regular building blocks (the
 * {@code shop_regular} tag) cost ten times their value.
 */
public final class ShopTable {
    /** @param ultra ultra-rare: double the store markup */
    public record Entry(long base, int level, boolean ultra) {}

    /** Base price below which another mod's item unlocks at Level 3, 4, 5 ... 11. Anything dearer: Level 12. */
    private static final long[] BANDS = {1_024, 4_096, 8_192, 57_344, 131_072, 1_048_576, 4_194_304, 16_777_216, 33_554_432};
    /** Stand-in for an item with no price that nothing makes, and for a rare or epic one. */
    public static final long FOUND_PRICE = 262_144, FOUND_RARE_PRICE = 1_048_576;
    /** Dearer than this isn't sold: nobody could pay it, and a full inventory's price would overflow into a refund. */
    static final long MAX_BASE = 1_000_000_000_000L;
    /** What the store multiplies regular building blocks' value by, and the dearest a block can be and still be regular. */
    static final int REGULAR_MARKUP = 10;
    private static final long REGULAR_MAX = 256;
    private static final int FOUND_LEVEL = 8, FOUND_RARE_LEVEL = 10;
    /** From this level up, other mods' items count as ultra-rare. */
    private static final int ULTRA_LEVEL = 9;

    private static volatile Map<Item, Entry> table = Map.of();

    private ShopTable() {}

    /** The store's entry for an item, or null if it isn't sold at any level. */
    public static Entry get(Item item) {
        return table.get(item);
    }

    public static Map<Item, Entry> all() {
        return table;
    }

    static int band(long base) {
        int level = 3;
        for (long limit : BANDS) {
            if (base < limit) return level;
            level++;
        }
        return level;
    }

    /** The level tag an item is in, 0 for none. */
    public static int tagged(Item item, List<TagKey<Item>> tags) {
        for (int i = tags.size() - 1; i >= 0; i--) {
            if (item.builtInRegistryHolder().is(tags.get(i))) return i + ModTags.FIRST_SHOP_LEVEL;
        }
        return 0;
    }

    static void compute(RecipeManager recipes, RegistryAccess access, Map<Item, Long> values, Map<Item, Long> shopPrices) {
        Emc emc = Emc.load();
        Map<Item, Entry> out = new HashMap<>();
        Set<Item> made = null;
        Set<Item> regular = new HashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR || ShopRules.neverSold(item)) continue;
            long base = Math.max(shopPrices.getOrDefault(item, 0L), Math.max(values.getOrDefault(item, 0L), emc.of(item)));
            if (base > MAX_BASE) continue;
            // The level still goes by the plain value.
            int markup = base > 0 && base <= REGULAR_MAX && item.builtInRegistryHolder().is(ModTags.SHOP_REGULAR) ? REGULAR_MARKUP : 1;
            if (markup > 1) regular.add(item);
            if (!ShopRules.needsScan(item)) {
                int level = tagged(item, ModTags.SHOP_LEVELS);
                if (level > 0 && base > 0) out.put(item, new Entry(base * markup, level, item.builtInRegistryHolder().is(ModTags.SHOP_ULTRA)));
                continue;
            }
            int level;
            if (base > 0) {
                level = band(base);
            } else {
                if (made == null) made = made(recipes, access);
                if (made.contains(item)) continue;
                boolean rare = item.getDefaultInstance().getRarity().ordinal() >= Rarity.RARE.ordinal();
                base = rare ? FOUND_RARE_PRICE : FOUND_PRICE;
                level = rare ? FOUND_RARE_LEVEL : FOUND_LEVEL;
            }
            level = Math.max(level, tagged(item, ModTags.SHOP_MATERIALS));
            out.put(item, new Entry(base * markup, level, level >= ULTRA_LEVEL));
        }
        Map<Item, Set<Item>> packs = RecipeValues.packs(recipes, access);
        for (int pass = 0; pass < 12; pass++) {
            boolean changed = false;
            for (Map.Entry<Item, Set<Item>> p : packs.entrySet()) {
                Entry old = out.get(p.getKey());
                if (old == null || !ShopRules.needsScan(p.getKey())) continue;
                // A packed block of cobblestone can't be the cheap way to buy cobblestone.
                if (p.getValue().stream().anyMatch(regular::contains) && regular.add(p.getKey())) {
                    old = new Entry(old.base() * REGULAR_MARKUP, old.level(), old.ultra());
                    changed = true;
                    if (old.base() > MAX_BASE) {
                        out.remove(p.getKey());
                        continue;
                    }
                    out.put(p.getKey(), old);
                }
                int inside = p.getValue().stream().map(out::get).filter(java.util.Objects::nonNull).mapToInt(Entry::level).min().orElse(old.level());
                inside = Math.max(inside, tagged(p.getKey(), ModTags.SHOP_MATERIALS));
                if (inside >= old.level()) continue;
                out.put(p.getKey(), new Entry(old.base(), inside, inside >= ULTRA_LEVEL));
                changed = true;
            }
            if (!changed) break;
        }
        table = Map.copyOf(out);
        MiddleManagement.LOGGER.info("Middle Management: the store sells {} items (ProjectE prices: {})", out.size(), emc.present());
    }

    /** Everything some recipe makes. Many machine recipes report no result, so those are written out and read as JSON. */
    private static Set<Item> made(RecipeManager recipes, RegistryAccess access) {
        Set<Item> made = new HashSet<>();
        var ops = access.createSerializationContext(JsonOps.INSTANCE);
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            try {
                ItemStack out = holder.value().getResultItem(access);
                if (!out.isEmpty()) {
                    made.add(out.getItem());
                    continue;
                }
            } catch (RuntimeException ignored) {
                // Some recipe types can't say what they make without an input.
            }
            try {
                Recipe.CODEC.encodeStart(ops, holder.value()).result().ifPresent(json -> outputs(json, false, made));
            } catch (RuntimeException ignored) {
                // A recipe that can't be written out can't be read either.
            }
        }
        return made;
    }

    private static void outputs(JsonElement json, boolean inside, Set<Item> made) {
        if (json.isJsonObject()) {
            json.getAsJsonObject().entrySet().forEach(e -> {
                String key = e.getKey().toLowerCase(java.util.Locale.ROOT);
                outputs(e.getValue(), inside || key.contains("result") || key.contains("output") || key.contains("product"), made);
            });
        } else if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(e -> outputs(e, inside, made));
        } else if (inside && json.getAsJsonPrimitive().isString()) {
            ResourceLocation id = ResourceLocation.tryParse(json.getAsString());
            if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(made::add);
        }
    }

    public static CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        table.forEach((item, e) -> tag.putLongArray(BuiltInRegistries.ITEM.getKey(item).toString(),
                new long[]{e.base(), e.level(), e.ultra() ? 1 : 0}));
        return tag;
    }

    public static void load(CompoundTag tag) {
        Map<Item, Entry> out = new HashMap<>();
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            long[] v = tag.getLongArray(key);
            if (id == null || v.length != 3 || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            out.put(BuiltInRegistries.ITEM.get(id), new Entry(v[0], (int) v[1], v[2] == 1));
        }
        table = Map.copyOf(out);
    }

    /** ProjectE's EMC, read by name so the mod doesn't need ProjectE to build or run. */
    private record Emc(Object proxy, Method value) {
        static Emc load() {
            if (!ModList.get().isLoaded("projecte")) return new Emc(null, null);
            try {
                Class<?> api = Class.forName("moze_intel.projecte.api.proxy.IEMCProxy");
                return new Emc(api.getField("INSTANCE").get(null), api.getMethod("getValue", ItemLike.class));
            } catch (ReflectiveOperationException | LinkageError e) {
                MiddleManagement.LOGGER.error("Couldn't read ProjectE's EMC; the store uses company values only", e);
                return new Emc(null, null);
            }
        }

        boolean present() {
            return proxy != null;
        }

        long of(Item item) {
            if (proxy == null) return 0;
            try {
                return (long) value.invoke(proxy, item);
            } catch (ReflectiveOperationException e) {
                return 0;
            }
        }
    }
}
