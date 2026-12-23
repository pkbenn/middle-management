package com.middlemanagement.economy;

import com.google.gson.JsonElement;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModTags;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.level.ItemLike;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What the credit store sells: every item's unlock level and base price. Worked out on the server once recipes and
 * ProjectE's EMC are known, and sent to clients with the value table.
 *
 * <p>Vanilla and company items: the level is the {@code shop_level/N} tag they are in; no tag, not sold.
 * Other mods' items: the highest of their price band and any {@code shop_material/N} tag; a pack of 4 or 9 of one thing
 * takes the level of what's inside. The base price is the company value or the EMC, whichever is higher (a
 * {@code shop_prices} entry in an item value file adds a price that only the store uses). An item with neither
 * isn't sold, unless {@link #unpriced} can tell what it's worth. Regular building blocks (the
 * {@code shop_regular} tag) cost ten times their value.
 */
public final class ShopTable {
    /** @param ultra ultra-rare: double the store markup */
    public record Entry(long base, int level, boolean ultra) {}

    /** Base price below which another mod's item unlocks at Level 3, 4, 5 ... 11. Anything dearer: Level 12. */
    private static final long[] BANDS = {1_024, 4_096, 8_192, 57_344, 131_072, 1_048_576, 4_194_304, 16_777_216, 33_554_432};
    /** What the {@code shop_found} and {@code shop_loot} lists cost. */
    public static final long FOUND_PRICE = 262_144, LOOT_PRICE = 1_048_576;
    /** Dearer than this isn't sold: nobody could pay it, and a full inventory's price would overflow into a refund. */
    static final long MAX_BASE = 1_000_000_000_000L;
    /** What the store multiplies regular building blocks' value by, and the dearest a block can be and still be regular. */
    static final int REGULAR_MARKUP = 10;
    private static final long REGULAR_MAX = 256;
    private static final int FOUND_LEVEL = 8, LOOT_LEVEL = 10;
    /** Mods whose items are sold only with a real price: nuke parts, and loot players have to fight for. */
    private static final Set<String> PRICED_ONLY = Set.of("hbmsntm", "jjk");
    /** Mods whose items are never sold, price or not: nobody buys their way into a nuclear program. */
    private static final Set<String> NOT_SOLD = Set.of("kiloton", "kiloton_escalation", "blastvalve12", "saturnxcore", "slap_kiloton_escalation");
    /** Mods whose blocks are carved from a plain block. */
    private static final Set<String> CARVERS = Set.of("chipped", "rechiseled", "chisel", "rechiseledcreate");
    /** Forms a metal or gem comes in, and how many ingots each is worth. */
    private static final Map<String, Double> FORMS = Map.ofEntries(Map.entry("ingots", 1D), Map.entry("gems", 1D), Map.entry("dusts", 1D),
            Map.entry("plates", 1D), Map.entry("curved_plates", 1D), Map.entry("large_plates", 4D), Map.entry("sheetmetals", 1D),
            Map.entry("raw_materials", 1D), Map.entry("ores", 1D), Map.entry("dirty_dusts", 1D), Map.entry("clumps", 1D),
            Map.entry("shards", 1D), Map.entry("crystals", 1D), Map.entry("nuggets", 1 / 9D), Map.entry("tiny_dusts", 1 / 9D),
            Map.entry("storage_blocks", 9D), Map.entry("gears", 4D), Map.entry("rods", 0.5), Map.entry("wires", 0.5),
            Map.entry("blades", 1D), Map.entry("rings", 1D), Map.entry("bolts", 1D));
    private static final Pattern COOKED = Pattern.compile("cooked|baked|roast|fried|grilled|steamed|smoked|toast");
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
        List<Item> unpriced = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item == Items.AIR || ShopRules.neverSold(item) || NOT_SOLD.contains(BuiltInRegistries.ITEM.getKey(item).getNamespace())) continue;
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
            if (base == 0) {
                if (made == null) made = made(recipes, access);
                if (!made.contains(item)) unpriced.add(item);
                continue;
            }
            int level = band(base);
            level = Math.max(level, tagged(item, ModTags.SHOP_MATERIALS));
            out.put(item, new Entry(base * markup, level, level >= ULTRA_LEVEL));
        }
        Map<TagKey<Item>, Entry> cheapest = new HashMap<>();
        out.forEach((item, e) -> item.builtInRegistryHolder().tags().filter(t -> form(t) != null)
                .forEach(t -> cheapest.merge(t, e, (x, y) -> y.base() < x.base() || y.base() == x.base() && y.level() > x.level() ? y : x)));
        // No form of a metal opens before its ingot.
        out.replaceAll((item, e) -> {
            Entry ingot = ShopRules.needsScan(item) ? ingot(item, cheapest) : null;
            return ingot == null || ingot.level() <= e.level() ? e : new Entry(e.base(), ingot.level(), ingot.level() >= ULTRA_LEVEL);
        });
        Map<Item, Entry> priced = Map.copyOf(out);
        for (Item item : unpriced) {
            Entry e = unpriced(item, priced, cheapest);
            if (e != null) out.put(item, e);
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
                int inside = p.getValue().stream().map(out::get).filter(Objects::nonNull).mapToInt(Entry::level).min().orElse(old.level());
                inside = Math.max(inside, tagged(p.getKey(), ModTags.SHOP_MATERIALS));
                Entry ingot = ingot(p.getKey(), cheapest);
                if (ingot != null) inside = Math.max(inside, ingot.level());
                if (inside >= old.level()) continue;
                out.put(p.getKey(), new Entry(old.base(), inside, inside >= ULTRA_LEVEL));
                changed = true;
            }
            if (!changed) break;
        }
        table = Map.copyOf(out);
        MiddleManagement.LOGGER.info("Middle Management: the store sells {} items (ProjectE prices: {})", out.size(), emc.present());
    }

    /** The store's entry for another mod's item that has no price and no recipe, or null if nobody can tell what it's worth. */
    private static Entry unpriced(Item item, Map<Item, Entry> priced, Map<TagKey<Item>, Entry> cheapest) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (PRICED_ONLY.contains(id.getNamespace())) return null;
        if (item.builtInRegistryHolder().is(ModTags.SHOP_LOOT)) return new Entry(LOOT_PRICE, LOOT_LEVEL, true);
        if (item.builtInRegistryHolder().is(ModTags.SHOP_FOUND)) return new Entry(FOUND_PRICE, FOUND_LEVEL, false);
        if (CARVERS.contains(id.getNamespace())) return carvedFrom(item, id, priced);
        for (TagKey<Item> tag : item.builtInRegistryHolder().tags().filter(t -> form(t) != null).toList()) {
            Entry ingot = ingot(item, cheapest);
            Entry same = cheapest.get(tag);
            if (same == null && ingot == null) continue;
            long base = same != null ? same.base() : Math.max(1, Math.round(ingot.base() * FORMS.get(form(tag))));
            int level = Math.max(same != null && ingot == null ? same.level() : ingot == null ? 0 : ingot.level(), tagged(item, ModTags.SHOP_MATERIALS));
            return new Entry(base, level, level >= ULTRA_LEVEL);
        }
        return food(item, id);
    }

    /** "dusts" for c:dusts/iron, null for a tag that isn't a form of a metal or gem. */
    private static String form(TagKey<Item> tag) {
        String path = tag.location().getPath();
        int slash = path.indexOf('/');
        return slash > 0 && tag.location().getNamespace().equals("c") && FORMS.containsKey(path.substring(0, slash)) ? path.substring(0, slash) : null;
    }

    /** The cheapest ingot, gem or dust of the metal an item is a form of, or null. In more than one metal's tags: the latest to open. */
    private static Entry ingot(Item item, Map<TagKey<Item>, Entry> cheapest) {
        Entry latest = null;
        for (TagKey<Item> tag : item.builtInRegistryHolder().tags().filter(t -> form(t) != null).toList()) {
            // c:storage_blocks/raw_iron is a form of iron too.
            String metal = tag.location().getPath().substring(tag.location().getPath().indexOf('/') + 1).replaceFirst("^raw_", "");
            for (String solid : new String[]{"ingots/", "gems/", "dusts/"}) {
                Entry e = cheapest.get(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", solid + metal)));
                if (e == null) continue;
                if (latest == null || e.level() > latest.level()) latest = e;
                break;
            }
        }
        return latest;
    }

    /** A carved block sells like the plain block it's carved from: the dearest base-game one in its carving group. */
    private static Entry carvedFrom(Item item, ResourceLocation id, Map<Item, Entry> priced) {
        Set<Item> plain = new HashSet<>();
        String last = id.getPath().substring(id.getPath().lastIndexOf('/') + 1);
        vanilla(last.equals("purpur") ? "purpur_block" : last, plain);
        if (last.contains("_window")) vanilla(last.substring(0, last.indexOf("_window")) + "_planks", plain);
        item.builtInRegistryHolder().tags().filter(t -> CARVERS.contains(t.location().getNamespace())).forEach(t -> {
            vanilla(t.location().getPath(), plain);
            BuiltInRegistries.ITEM.getTagOrEmpty(t).forEach(h -> {
                if (!ShopRules.needsScan(h.value())) plain.add(h.value());
            });
        });
        return plain.stream().map(priced::get).filter(Objects::nonNull).max(Comparator.comparingLong(Entry::base)).orElse(null);
    }

    private static void vanilla(String path, Set<Item> into) {
        BuiltInRegistries.ITEM.getOptional(ResourceLocation.withDefaultNamespace(path)).ifPresent(into::add);
    }

    /** Food with no price: 64 to 512 credits by how filling it is; raw at Level 3, cooked at 7, anything else at 5. */
    private static Entry food(Item item, ResourceLocation id) {
        FoodProperties food = item.components().get(DataComponents.FOOD);
        List<String> tags = item.builtInRegistryHolder().tags().map(t -> t.location().toString()).filter(t -> t.startsWith("c:foods")).toList();
        if (food == null && tags.isEmpty()) return null;
        boolean raw = id.getPath().contains("raw") || tags.stream().anyMatch(t -> t.contains("raw"));
        boolean cooked = COOKED.matcher(id.getPath()).find() || tags.stream().anyMatch(t -> t.contains("cooked"));
        return new Entry(Math.clamp(food == null ? 0 : food.nutrition() * 32L, 64, 512), cooked ? 7 : raw ? 3 : 5, false);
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
