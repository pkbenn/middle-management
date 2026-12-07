package com.middlemanagement.util;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Matches the "id or #tag" strings used in task files against items, blocks and mobs.
 */
public final class ItemMatch {
    private ItemMatch() {}

    public static boolean isTag(String spec) {
        return spec.startsWith("#");
    }

    private static ResourceLocation id(String spec) {
        return ResourceLocation.tryParse(isTag(spec) ? spec.substring(1) : spec);
    }

    public static boolean item(ItemStack stack, String spec) {
        if (stack.isEmpty() || spec.isEmpty()) return false;
        ResourceLocation rl = id(spec);
        if (rl == null) return false;
        if (isTag(spec)) {
            return stack.is(TagKey.create(Registries.ITEM, rl));
        }
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(rl);
    }

    public static boolean block(BlockState state, String spec) {
        ResourceLocation rl = id(spec);
        if (rl == null) return false;
        if (isTag(spec)) {
            return state.is(TagKey.create(Registries.BLOCK, rl));
        }
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(rl);
    }

    public static boolean entity(EntityType<?> type, String spec) {
        ResourceLocation rl = id(spec);
        if (rl == null) return false;
        if (isTag(spec)) {
            return type.is(TagKey.create(Registries.ENTITY_TYPE, rl));
        }
        return BuiltInRegistries.ENTITY_TYPE.getKey(type).equals(rl);
    }

    /** Whether the spec names something that exists in this modpack (a known id, or a tag with members). */
    public static boolean itemExists(String spec) {
        ResourceLocation rl = id(spec);
        if (rl == null) return false;
        if (isTag(spec)) {
            return BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, rl)).iterator().hasNext();
        }
        return BuiltInRegistries.ITEM.containsKey(rl);
    }

    public static boolean entityExists(String spec) {
        ResourceLocation rl = id(spec);
        if (rl == null) return false;
        if (isTag(spec)) {
            return BuiltInRegistries.ENTITY_TYPE.getTagOrEmpty(TagKey.create(Registries.ENTITY_TYPE, rl)).iterator().hasNext();
        }
        return BuiltInRegistries.ENTITY_TYPE.containsKey(rl);
    }

    public static boolean blockExists(String spec) {
        ResourceLocation rl = id(spec);
        if (rl == null) return false;
        if (isTag(spec)) {
            return BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, rl)).iterator().hasNext();
        }
        return BuiltInRegistries.BLOCK.containsKey(rl);
    }

    /** A representative item for display (the item itself, or the first member of a tag). */
    public static ItemStack displayStack(String spec) {
        ResourceLocation rl = id(spec);
        if (rl == null) return ItemStack.EMPTY;
        if (isTag(spec)) {
            for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(TagKey.create(Registries.ITEM, rl))) {
                return new ItemStack(h);
            }
            return ItemStack.EMPTY;
        }
        return new ItemStack(BuiltInRegistries.ITEM.get(rl));
    }

    public static ItemStack displayBlock(String spec) {
        ResourceLocation rl = id(spec);
        if (rl == null) return ItemStack.EMPTY;
        if (isTag(spec)) {
            for (Holder<Block> h : BuiltInRegistries.BLOCK.getTagOrEmpty(TagKey.create(Registries.BLOCK, rl))) {
                return new ItemStack(h.value().asItem());
            }
            return ItemStack.EMPTY;
        }
        return new ItemStack(BuiltInRegistries.BLOCK.get(rl).asItem());
    }

    public static int count(Player player, String spec) {
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (item(stack, spec)) total += stack.getCount();
        }
        return total;
    }

    /** Removes up to {@code amount} matching items. Returns how many were removed. */
    public static int remove(Player player, String spec, int amount) {
        Inventory inv = player.getInventory();
        int left = amount;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (item(stack, spec)) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
        inv.setChanged();
        return amount - left;
    }

    /** How many of {@code item} the player carries. */
    public static int count(Player player, net.minecraft.world.item.Item item) {
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    /** Removes up to {@code amount} of {@code item}. Returns how many were removed. */
    public static int remove(Player player, net.minecraft.world.item.Item item, int amount) {
        Inventory inv = player.getInventory();
        int left = amount;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.is(item)) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
        inv.setChanged();
        return amount - left;
    }

    /** Gives items, splitting into stacks and dropping what doesn't fit. */
    /**
     * Gives {@code count} of {@code stack}: into the inventory first, then the player's Filing Cabinet, and only what
     * fits in neither drops at their feet. Returns true if anything went to the cabinet or the floor.
     */
    public static boolean giveOrFile(Player player, ItemStack stack, int count) {
        boolean overflow = false;
        var cabinet = player.getData(com.middlemanagement.registry.ModAttachments.FILING_CABINET.get()).items;
        int left = count;
        while (left > 0) {
            int n = Math.min(left, stack.getMaxStackSize());
            ItemStack part = stack.copyWithCount(n);
            player.getInventory().add(part);
            if (!part.isEmpty()) {
                overflow = true;
                part = cabinet.addItem(part);
                if (!part.isEmpty()) player.drop(part, false);
            }
            left -= n;
        }
        return overflow;
    }

    public static void give(Player player, ItemStack stack, int count) {
        int left = count;
        while (left > 0) {
            int n = Math.min(left, stack.getMaxStackSize());
            player.getInventory().placeItemBackInInventory(stack.copyWithCount(n));
            left -= n;
        }
    }
}
