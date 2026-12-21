package com.middlemanagement.economy;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

import java.util.Map;
import java.util.Set;

/**
 * Who can buy what. Shared by the server (which enforces it) and the client (which only uses it to hide
 * things you can't buy). Tags are synced to clients, so both sides agree.
 */
public final class ShopRules {
    public enum Verdict { OK, NO_SHOP, NO_VALUE, EXCLUDED, UNSCANNED, GATED, OVER_CAP }

    private ShopRules() {}

    public static boolean isExcluded(Item item) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(item);
        if (item.builtInRegistryHolder().is(ModTags.EXCLUDED) || item instanceof SpawnEggItem) {
            return true;
        }
        if (id.getPath().contains("creative")) {
            return true;
        }
        // Company property can't be bought, except Goop itself and the equipment in the company_store tag.
        return id.getNamespace().equals(MiddleManagement.MODID)
                && item != ModItems.COMPANY_GOOP.get()
                && item != ModItems.GOOP_BLOCK.get()
                && !item.builtInRegistryHolder().is(ModTags.COMPANY_STORE);
    }

    /** Mob drops sell back to players at this much over what the Biodiversity Program pays for them. */
    public static final double SAMPLE_BUYBACK = 1.25;

    /** Vanilla items are on the shelves as soon as the shop opens; other mods' items must be scanned first. */
    public static boolean needsScan(Item item) {
        String ns = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return !ns.equals("minecraft") && !ns.equals(MiddleManagement.MODID);
    }

    /**
     * @param scanned item ids this player has fed to a Company Scanner
     */
    public static Verdict check(Item item, int level, long value, Map<String, SampleEntry> samples, Set<String> scanned) {
        if (!CareerLevels.hasShop(level)) return Verdict.NO_SHOP;
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        if (value <= 0 && !samples.containsKey(id)) return Verdict.NO_VALUE;
        if (isExcluded(item)) return Verdict.EXCLUDED;
        // Company gear unlocks with your level (badges at their issue level, Riot Gear at 5, Asset Protection at 8).
        if (com.middlemanagement.gear.GearService.shopLevel(item) > level) return Verdict.GATED;
        // Requisitions (nothing in the pack makes them) need no scan: you can't scan what you can't get.
        if (needsScan(item) && !scanned.contains(id) && !item.builtInRegistryHolder().is(ModTags.NO_SCAN)
                && !Requisitions.contains(item)) return Verdict.UNSCANNED;
        // Vanilla is all on the shelves from day one (the person's call). The gate only holds back other mods' endgame metals.
        if (needsScan(item) && item.builtInRegistryHolder().is(ModTags.GATED) && level < CareerLevels.SYNTHESIS_LEVEL) return Verdict.GATED;
        if (!needsScan(item) || samples.containsKey(id)) return Verdict.OK; // vanilla: no price cap
        long cap = CareerLevels.shopCap(level);
        if (cap >= 0 && value > cap) return Verdict.OVER_CAP;
        return Verdict.OK;
    }

    /** Price of one item. Mob drops cost a bit more than the program pays for them, so there's no loop to profit from. */
    public static long unitPrice(Item item, int level, long value, Map<String, SampleEntry> samples) {
        SampleEntry sample = samples.get(BuiltInRegistries.ITEM.getKey(item).toString());
        if (sample != null) {
            double perItem = CareerLevels.samplePay(level) * sample.pay() / Math.max(1, sample.lot());
            return Math.max(value, (long) Math.ceil(perItem * SAMPLE_BUYBACK));
        }
        long price = CareerLevels.price(level, value, item.builtInRegistryHolder().is(ModTags.SHOP_VALUABLE));
        if (item.builtInRegistryHolder().is(ModTags.PREMIUM)) price = premium(price, level);
        return price;
    }

    /**
     * Endgame items (elytra, nether star, netherite...) carry a premium that shrinks as you rise: 4x at Level 4, 2.5x at
     * Level 8, none at Level 12 (with the default shop.premium = 3). The door is open early; the price holds you back.
     */
    /** Enchantment Catalog base: 2,048 credits x the enchantment's anvil cost x its level squared (Efficiency V = 51,200). */
    public static final long BOOK_BASE = 2048;

    /**
     * The Enchantment Catalog: every base-game enchantment except curses, at levels up to its usual maximum, plus the
     * company's own enchantments from the level each unlocks at. Mending and the other treasure enchantments carry the
     * endgame premium. Other mods' enchantments aren't sold.
     */
    public static boolean catalogued(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> e, int enchLevel, int playerLevel) {
        String ns = e.unwrapKey().map(k -> k.location().getNamespace()).orElse("");
        boolean ours = ns.equals(MiddleManagement.MODID);
        return (ns.equals("minecraft") || ours)
                && !e.is(net.minecraft.tags.EnchantmentTags.CURSE)
                && enchLevel >= 1 && enchLevel <= e.value().getMaxLevel()
                && playerLevel >= Math.max(CareerLevels.CREDITS_LEVEL, com.middlemanagement.registry.ModEnchantments.catalogLevel(e));
    }

    public static long bookPrice(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> e, int enchLevel, int playerLevel) {
        long price = BOOK_BASE * Math.max(1, e.value().getAnvilCost()) * (long) enchLevel * enchLevel;
        if (e.is(net.minecraft.tags.EnchantmentTags.TREASURE)) price = premium(price, playerLevel);
        return price;
    }

    public static long premium(long price, int level) {
        int lv = Math.max(CareerLevels.CREDITS_LEVEL, CareerLevels.clamp(level));
        long permille = 1000 + Math.round(com.middlemanagement.OfficeConfig.premium() * 1000 * (CareerLevels.MAX_LEVEL - lv) / 8.0);
        return (price * permille + 999) / 1000;
    }
}
