package com.middlemanagement.economy;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.SingleItemRecipe;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Prices every item the hand-written tables miss by working through crafting, smelting and stonecutting recipes
 * from every mod: an item is worth what its cheapest recipe's ingredients are worth, divided by how many it makes.
 * Hand-set values always win. Repeats until nothing changes, so values flow up long crafting chains.
 *
 * Machine recipes from mods (Mekanism, Create and so on) use their own formats and are skipped; items only made that
 * way stay unpriced unless a datapack gives them a value (see /middlemanagement values unpriced).
 */
public final class RecipeValues {
    private static final int MAX_PASSES = 24;

    private RecipeValues() {}

    private record Simple(Item output, int count, List<Ingredient> inputs) {}

    private static List<Simple> read(RecipeManager recipes, RegistryAccess access) {
        List<Simple> list = new ArrayList<>();
        for (RecipeHolder<?> holder : recipes.getRecipes()) {
            Recipe<?> recipe = holder.value();
            if (!(recipe instanceof CraftingRecipe || recipe instanceof AbstractCookingRecipe || recipe instanceof SingleItemRecipe)) {
                continue;
            }
            if (recipe.isSpecial()) continue;
            ItemStack out;
            try {
                out = recipe.getResultItem(access);
            } catch (RuntimeException e) {
                continue;
            }
            if (out.isEmpty()) continue;
            List<Ingredient> inputs = new ArrayList<>();
            for (Ingredient ing : recipe.getIngredients()) {
                if (!ing.isEmpty()) inputs.add(ing);
            }
            if (inputs.isEmpty()) continue;
            list.add(new Simple(out.getItem(), out.getCount(), inputs));
        }
        return list;
    }

    /** Items packed from 4 or 9 of one thing that unpack again, with what's inside. */
    static Map<Item, Set<Item>> packs(RecipeManager recipes, RegistryAccess access) {
        List<Simple> list = read(recipes, access);
        Map<Item, Set<Item>> unpacks = new HashMap<>();
        for (Simple r : list) {
            if (r.inputs().size() != 1 || (r.count() != 4 && r.count() != 9)) continue;
            for (ItemStack in : r.inputs().get(0).getItems()) unpacks.computeIfAbsent(in.getItem(), k -> new HashSet<>()).add(r.output());
        }
        Map<Item, Set<Item>> packs = new HashMap<>();
        for (Simple r : list) {
            Set<Item> inside = unpacks.get(r.output());
            if (inside == null || r.count() != 1 || (r.inputs().size() != 4 && r.inputs().size() != 9)
                    || r.inputs().stream().distinct().count() != 1) continue;
            for (ItemStack in : r.inputs().get(0).getItems()) {
                if (inside.contains(in.getItem())) packs.computeIfAbsent(r.output(), k -> new HashSet<>()).add(in.getItem());
            }
        }
        return packs;
    }

    public static Map<Item, Long> derive(RecipeManager recipes, RegistryAccess access, Map<Item, Long> known) {
        List<Simple> list = read(recipes, access);

        Map<Item, Long> values = new HashMap<>(known);
        Map<Item, Long> derived = new HashMap<>();
        for (int pass = 0; pass < MAX_PASSES; pass++) {
            boolean changed = false;
            for (Simple r : list) {
                if (known.containsKey(r.output())) continue;
                long cost = cost(r, values);
                if (cost <= 0) continue;
                long each = Math.max(1, cost / Math.max(1, r.count()));
                Long old = derived.get(r.output());
                if (old == null || each < old) {
                    derived.put(r.output(), each);
                    values.put(r.output(), each);
                    changed = true;
                }
            }
            if (!changed) break;
        }
        MiddleManagement.LOGGER.info("Middle Management derived values for {} more items from recipes", derived.size());
        return derived;
    }

    /** Sum of the cheapest choice for each ingredient, minus anything the recipe hands back (empty buckets). */
    private static long cost(Simple r, Map<Item, Long> values) {
        long total = 0;
        for (Ingredient ing : r.inputs()) {
            long best = Long.MAX_VALUE;
            Item bestItem = null;
            for (ItemStack choice : ing.getItems()) {
                Long v = values.get(choice.getItem());
                if (v != null && v < best) {
                    best = v;
                    bestItem = choice.getItem();
                }
            }
            if (bestItem == null) return -1;
            ItemStack leftover = bestItem.getCraftingRemainingItem(new ItemStack(bestItem));
            if (!leftover.isEmpty()) {
                best -= values.getOrDefault(leftover.getItem(), 0L);
            }
            total += Math.max(0, best);
            if (total < 0) return -1; // overflow
        }
        return total;
    }
}
