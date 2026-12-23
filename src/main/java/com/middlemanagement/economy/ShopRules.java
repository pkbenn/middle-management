package com.middlemanagement.economy;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.registry.ModTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SpawnEggItem;

import java.util.Set;

/**
 * Who can buy what. Shared by the server (which enforces it) and the client (which only uses it to hide
 * things you can't buy). Tags are synced to clients, so both sides agree.
 */
public final class ShopRules {
    public enum Verdict { OK, NO_SHOP, NO_VALUE, EXCLUDED, UNSCANNED, GATED, UNEARNED }

    private ShopRules() {}

    /** Not sold, not reclaimed and not scanned, whatever its price: technical and creative items, spawn eggs, nukes. */
    static boolean neverSold(Item item) {
        return item.builtInRegistryHolder().is(ModTags.EXCLUDED) || item instanceof SpawnEggItem
                || BuiltInRegistries.ITEM.getKey(item).getPath().contains("creative");
    }

    /** What a Reclamation Unit won't take. */
    public static boolean isExcluded(Item item) {
        // Company property can't be handed back for goop, except goop itself and the equipment in the company_store tag.
        return neverSold(item) || BuiltInRegistries.ITEM.getKey(item).getNamespace().equals(MiddleManagement.MODID)
                && item != ModItems.COMPANY_GOOP.get()
                && item != ModItems.GOOP_BLOCK.get()
                && !item.builtInRegistryHolder().is(ModTags.COMPANY_STORE);
    }

    /** Vanilla and company items are on file already; other mods' items must be scanned first. */
    public static boolean needsScan(Item item) {
        String ns = BuiltInRegistries.ITEM.getKey(item).getNamespace();
        return !ns.equals("minecraft") && !ns.equals(MiddleManagement.MODID);
    }

    /**
     * @param scanned item ids this player has fed to a Company Scanner
     */
    public static Verdict check(Item item, int level, Set<String> scanned) {
        if (!CareerLevels.hasShop(level)) return Verdict.NO_SHOP;
        ShopTable.Entry entry = ShopTable.get(item);
        if (entry == null) return isExcluded(item) ? Verdict.EXCLUDED : Verdict.NO_VALUE;
        if (entry.level() > level) return Verdict.GATED;
        // A Synergy piece or Goop-Forged tool is sold once its test is passed; R&D files it with the scans.
        if ((item instanceof com.middlemanagement.gear.SynergyArmorItem || com.middlemanagement.research.Tooling.stepOf(item) >= 0) && !scanned.contains(BuiltInRegistries.ITEM.getKey(item).toString())) return Verdict.UNEARNED;
        if (needsScan(item) && !scanned.contains(BuiltInRegistries.ITEM.getKey(item).toString())) return Verdict.UNSCANNED;
        return Verdict.OK;
    }

    /** Store price of one item, 0 if it isn't sold. */
    public static long unitPrice(Item item, int level) {
        ShopTable.Entry entry = ShopTable.get(item);
        if (entry == null) return 0;
        // Goop never gets cheaper, so goop bought with credits can't make things for less than the store asks.
        int percent = EconomyService.goopIn(item) > 0 ? 200 : CareerLevels.markupPercent(level, entry.level());
        return (entry.base() * percent * (entry.ultra() ? 2 : 1) + 99) / 100;
    }

    /** Enchantment Catalog base: 2,048 credits x the enchantment's anvil cost x its level squared (Efficiency V = 51,200). */
    public static final long BOOK_BASE = 2048;

    /**
     * The Enchantment Catalog: every base-game enchantment except curses, at levels up to its usual maximum, plus the
     * company's own. Books open at Level 6, each one's top tier at 7, treasure (Mending) and Paid Leave at 8. Other mods'
     * enchantments aren't sold.
     */
    public static boolean catalogued(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> e, int enchLevel, int playerLevel) {
        String ns = e.unwrapKey().map(k -> k.location().getNamespace()).orElse("");
        boolean ours = ns.equals(MiddleManagement.MODID);
        return (ns.equals("minecraft") || ours)
                && !e.is(net.minecraft.tags.EnchantmentTags.CURSE)
                && enchLevel >= 1 && enchLevel <= e.value().getMaxLevel()
                && playerLevel >= bookLevel(e, enchLevel);
    }

    static int bookLevel(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> e, int enchLevel) {
        int level = e.is(net.minecraft.tags.EnchantmentTags.TREASURE) ? 8 : enchLevel >= e.value().getMaxLevel() ? 7 : 6;
        return Math.max(level, com.middlemanagement.registry.ModEnchantments.catalogLevel(e));
    }

    public static long bookPrice(net.minecraft.core.Holder<net.minecraft.world.item.enchantment.Enchantment> e, int enchLevel, int playerLevel) {
        return BOOK_BASE * Math.max(1, e.value().getAnvilCost()) * enchLevel * enchLevel * CareerLevels.markupPercent(playerLevel, bookLevel(e, enchLevel)) / 100;
    }
}
