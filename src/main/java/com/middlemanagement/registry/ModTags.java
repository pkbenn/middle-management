package com.middlemanagement.registry;

import com.middlemanagement.MiddleManagement;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Tags the mod reads. Datapacks and modpack makers can add to any of them. */
public final class ModTags {
    /** Never sold in the shop and never asked for by tasks (creative items, the other pack-goal items...). */
    public static final TagKey<Item> EXCLUDED = item("excluded");
    /** Company equipment a Reclamation Unit takes back. What the store sells is {@link #SHOP_LEVELS}. */
    public static final TagKey<Item> COMPANY_STORE = item("company_store");
    public static final int FIRST_SHOP_LEVEL = 3;
    /** Vanilla and company items by the level the store sells them from (shop_level/3 to shop_level/12). */
    public static final java.util.List<TagKey<Item>> SHOP_LEVELS = levels("shop_level/");
    /** Materials that hold other mods' items back to at least this level (shop_material/3 to shop_material/12). */
    public static final java.util.List<TagKey<Item>> SHOP_MATERIALS = levels("shop_material/");
    /** Vanilla and company ultra-rares: double the store markup. */
    public static final TagKey<Item> SHOP_ULTRA = item("shop_ultra");
    /** Regular building blocks (stone, dirt, wood, glass...): the store asks ten times their value. */
    public static final TagKey<Item> SHOP_REGULAR = item("shop_regular");
    /** Other mods' items with no price that the store sells anyway: boss loot and relics, at an ultra-rare price. */
    public static final TagKey<Item> SHOP_LOOT = item("shop_loot");
    /** The same for natural and special blocks, at a flat price. */
    public static final TagKey<Item> SHOP_FOUND = item("shop_found");
    /** Loose items that cheap goods turn into (flint into gunpowder...): no goop for them, or you could loop it. */
    public static final TagKey<Item> NO_RECLAIM = item("no_reclaim");
    /** What the speeder burns. */
    public static final TagKey<Item> SPEEDER_FUEL = item("speeder_fuel");
    /** Blocks the takeover can turn into Goop Grass (dirt, grass and sand by default). */
    public static final TagKey<net.minecraft.world.level.block.Block> GOOP_REPLACEABLE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "goop_replaceable"));

    private ModTags() {}

    private static java.util.List<TagKey<Item>> levels(String prefix) {
        return java.util.stream.IntStream.rangeClosed(FIRST_SHOP_LEVEL, 12).mapToObj(l -> item(prefix + l)).toList();
    }

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path));
    }
}
