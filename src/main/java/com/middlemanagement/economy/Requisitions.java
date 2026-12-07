package com.middlemanagement.economy;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModTags;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.Tags;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Requisitions: anything in the pack that no recipe makes can be ordered from the company without scanning it first
 * (you can't scan what you can't get). Ordered at the desk computer, the Pocket Computer or the lobby's Hiring Terminal.
 *
 * Items that have a company value keep it. The rest get a stand-in price by rarity, used only for buying (never for
 * selling, reclaiming or farm payouts, so a renewable modded plant can't be turned into Goop at a made-up price):
 * common blocks 64, other common items 512 (4,096 if they don't stack), uncommon 8,192, rare 32,768, epic 131,072;
 * ores 4,096 and the Level 8 endgame metals 262,144, since those smelt into something worth far more than a block.
 * The usual shop rules still apply: level price caps, the Level 8 gate and the premium tag.
 *
 * Worked out on the server once recipes load, and sent to clients with the value table.
 */
public final class Requisitions {
    private static volatile Set<Item> items = Set.of();
    private static volatile Map<Item, Long> fallback = Map.of();

    private Requisitions() {}

    public static boolean contains(Item item) {
        return items.contains(item);
    }

    public static Set<Item> items() {
        return items;
    }

    /** Stand-in prices for requisition items that have no company value. */
    public static Map<Item, Long> fallbackPrices() {
        return fallback;
    }

    /** The value to buy an item at: its company value, or its requisition stand-in price, or 0. */
    public static long buyValue(Item item, long value) {
        if (value > 0) return value;
        return fallback.getOrDefault(item, 0L);
    }

    /** Stand-in price by rarity (see the class comment). */
    public static long standIn(Item item) {
        ItemStack stack = item.getDefaultInstance();
        var holder = item.builtInRegistryHolder();
        // Ores smelt into something, so a block price would be a back door to cheap metal; endgame metals cost far more.
        if (holder.is(ModTags.GATED)) return 262_144L;
        if (holder.is(Tags.Items.ORES)) return 4_096L;
        return switch (stack.getRarity()) {
            case EPIC -> 131_072L;
            case RARE -> 32_768L;
            case UNCOMMON -> 8_192L;
            default -> item instanceof BlockItem ? 64L : stack.getMaxStackSize() == 1 ? 4_096L : 512L;
        };
    }

    /** Whether an item could be a requisition at all (not company property, not technical, not hidden). */
    public static boolean eligible(Item item) {
        if (item == Items.AIR || ShopRules.isExcluded(item)) return false;
        var holder = item.builtInRegistryHolder();
        if (holder.is(ModTags.NO_REQUISITION) || holder.is(Tags.Items.HIDDEN_FROM_RECIPE_VIEWERS)) return false;
        String path = BuiltInRegistries.ITEM.getKey(item).getPath();
        return !path.contains("debug") && !path.contains("admin");
    }

    /** Works out the requisition list from the server's recipes. */
    public static void compute(RecipeManager recipes, RegistryAccess access, Map<Item, Long> values) {
        Set<Item> made = new HashSet<>();
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            try {
                ItemStack out = holder.value().getResultItem(access);
                if (!out.isEmpty()) made.add(out.getItem());
            } catch (RuntimeException ignored) {
                // Some recipe types can't say what they make without an input; they don't count.
            }
        }
        Set<Item> list = new HashSet<>();
        Map<Item, Long> prices = new HashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (made.contains(item) || !eligible(item)) continue;
            list.add(item);
            if (values.getOrDefault(item, 0L) <= 0) prices.put(item, standIn(item));
        }
        items = Set.copyOf(list);
        fallback = Map.copyOf(prices);
        MiddleManagement.LOGGER.info("Middle Management: {} items have no recipe and can be requisitioned ({} at stand-in prices)",
                list.size(), prices.size());
    }

    /** For the client sync: every requisition item, with its stand-in price (0 when it has a real value). */
    public static CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        for (Item item : items) tag.putLong(BuiltInRegistries.ITEM.getKey(item).toString(), fallback.getOrDefault(item, 0L));
        return tag;
    }

    public static void load(CompoundTag tag) {
        Set<Item> list = new HashSet<>();
        Map<Item, Long> prices = new HashMap<>();
        for (String key : tag.getAllKeys()) {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            Item item = BuiltInRegistries.ITEM.get(id);
            list.add(item);
            long p = tag.getLong(key);
            if (p > 0) prices.put(item, p);
        }
        items = Set.copyOf(list);
        fallback = Map.copyOf(prices);
    }
}
