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
    /** Only buyable from Level 8 (ATM metals, boss drops). */
    public static final TagKey<Item> GATED = item("gated");

    /** Company equipment the shop does sell (cabinets, readers, machines, the speeder). */
    public static final TagKey<Item> COMPANY_STORE = item("company_store");
    /** Endgame items that cost extra at low levels (see OfficeConfig.premium). */
    public static final TagKey<Item> PREMIUM = item("premium");
    /** ProjectE's "valuable" list (ingots, gems, ores, boss drops...): the higher shop markup, like ProjectE's 1.75x. */
    public static final TagKey<Item> SHOP_VALUABLE = item("shop_valuable");
    /** Other mods' items sold without a scan first (you can't scan an ATM Star you can't get). Still gated. */
    public static final TagKey<Item> NO_SCAN = item("no_scan");
    /** What the speeder burns. */
    public static final TagKey<Item> SPEEDER_FUEL = item("speeder_fuel");
    /** Items with no recipe that the company still won't requisition (datapacks can add to it). */
    public static final TagKey<Item> NO_REQUISITION = item("no_requisition");

    /** Blocks the takeover can turn into Goop Grass (dirt, grass and sand by default). */
    public static final TagKey<net.minecraft.world.level.block.Block> GOOP_REPLACEABLE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "goop_replaceable"));

    private ModTags() {}

    private static TagKey<Item> item(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, path));
    }
}
