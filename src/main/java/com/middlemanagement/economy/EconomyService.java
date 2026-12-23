package com.middlemanagement.economy;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.data.OfficeData;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.Set;

/** The shop (credits to items) and the Biodiversity Program (mob drops to credits). Server side only. */
public final class EconomyService {
    private EconomyService() {}

    public static java.util.Map<String, SampleEntry> sampleMap() {
        java.util.Map<String, SampleEntry> map = new java.util.HashMap<>();
        OfficeData.samples().forEach(s -> map.put(s.item(), s));
        return map;
    }

    /** Enchantment Catalog purchase: {@code count} books of one enchantment at one level. */
    public static void buyBook(ServerPlayer player, String enchantId, int enchLevel, int count) {
        CareerData data = CareerService.get(player);
        if (!CareerLevels.hasShop(data.shopLevel()) || count < 1 || count > 64) return;
        ResourceLocation rl = ResourceLocation.tryParse(enchantId);
        if (rl == null) return;
        var registry = player.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT);
        var holder = registry.getHolder(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, rl)).orElse(null);
        if (holder == null || !ShopRules.catalogued(holder, enchLevel, data.shopLevel())) return;
        long total = com.middlemanagement.boss.AuditorGeneralEntity.cleared(data, ShopRules.bookPrice(holder, enchLevel, data.shopLevel()) * count);
        if (data.credits < total) {
            player.sendSystemMessage(Component.translatable("middlemanagement.shop.too_poor").withStyle(ChatFormatting.RED));
            return;
        }
        data.credits -= total;
        ItemStack book = net.minecraft.world.item.EnchantedBookItem.createForEnchantment(
                new net.minecraft.world.item.enchantment.EnchantmentInstance(holder, enchLevel));
        if (ItemMatch.giveOrFile(player, book, count)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.shop.overflow").withStyle(ChatFormatting.GRAY));
        }
        CareerService.sync(player);
    }

    /** Goop in one of {@code item}: 1 for Goop, 9 for a Goop Block, what it took to make for Enriched Goop, 0 for anything else. */
    public static int goopIn(Item item) {
        if (item == com.middlemanagement.registry.ModItems.COMPANY_GOOP.get()) return 1;
        if (item == com.middlemanagement.registry.ModItems.GOOP_BLOCK.get()) return 9;
        if (item == com.middlemanagement.registry.ModItems.ENRICHED_GOOP.get()) return 4;
        if (item == com.middlemanagement.registry.ModItems.ENRICHED_GOOP_BLOCK.get()) return 36;
        return 0;
    }

    /** Goop bought from the shop this real week. */
    public static long goopBoughtThisWeek(CareerData data) {
        return data.extras.getLong("goopWeek") == Days.realWeek() ? data.extras.getLong("goopBought") : 0;
    }

    /** Most you can buy in one go: a full inventory. */
    public static final int MAX_BUY = 36 * 64;

    public static void buy(ServerPlayer player, String itemId, int count) {
        CareerData data = CareerService.get(player);
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl) || count < 1 || count > MAX_BUY) return;
        Item item = BuiltInRegistries.ITEM.get(rl);
        ShopRules.Verdict verdict = ShopRules.check(item, data.shopLevel(), data.scanned);
        if (verdict != ShopRules.Verdict.OK) {
            Component why = verdict == ShopRules.Verdict.GATED
                    ? Component.translatable("middlemanagement.shop.denied.gated", ShopTable.get(item).level())
                    : Component.translatable("middlemanagement.shop.denied." + verdict.name().toLowerCase(java.util.Locale.ROOT));
            player.sendSystemMessage(why.copy().withStyle(ChatFormatting.RED));
            return;
        }
        long total = com.middlemanagement.boss.AuditorGeneralEntity.cleared(data, ShopRules.unitPrice(item, data.shopLevel()) * count);
        if (data.credits < total) {
            player.sendSystemMessage(Component.translatable("middlemanagement.shop.too_poor").withStyle(ChatFormatting.RED));
            return;
        }
        int goop = goopIn(item) * count;
        long allowance = CareerLevels.goopAllowance(data.level);
        if (goop > 0 && allowance >= 0 && goopBoughtThisWeek(data) + goop > allowance) {
            player.sendSystemMessage(Component.translatable("middlemanagement.shop.goop_allowance",
                    Math.max(0, allowance - goopBoughtThisWeek(data)), allowance).withStyle(ChatFormatting.RED));
            return;
        }
        if (goop > 0) {
            data.extras.putLong("goopWeek", Days.realWeek());
            data.extras.putLong("goopBought", goopBoughtThisWeek(data) + goop);
        }
        data.credits -= total;
        if (ItemMatch.giveOrFile(player, new ItemStack(item), count)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.shop.overflow").withStyle(ChatFormatting.GRAY));
        }
        UndoService.record(data, new Transaction("buy", "", 0, itemId, count, -total, false, Days.realDay()));
        CareerService.sync(player);
    }

    /** Goop Blobs one lot pays: the same share of its value a goop farm pays for the mob. */
    public static long lotBlobs(SampleEntry entry, long value) {
        return Math.max(1, Math.round(value * entry.lot() * OfficeConfig.goopFarmRate() / com.middlemanagement.goop.GoopEvents.BLOB_VALUE));
    }

    /** Whether loose items of this kind are taken. Machines turn cheap goods into some of them; those only pay straight from a kill. */
    public static boolean takesLoose(Item item) {
        return !item.builtInRegistryHolder().is(com.middlemanagement.registry.ModTags.NO_RECLAIM);
    }

    /** Hands one lot of a mob drop to the Biodiversity Program for Goop Blobs. The first lot of each type pays double. */
    public static void sellSample(ServerPlayer player, String itemId) {
        CareerData data = CareerService.get(player);
        if (data.level < CareerLevels.CREDITS_LEVEL) return;
        SampleEntry entry = sampleMap().get(itemId);
        if (entry == null) return;
        Item item = ItemMatch.displayStack(itemId).getItem();
        if (!takesLoose(item)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.samples.kills_only").withStyle(ChatFormatting.RED));
            return;
        }
        if (ItemMatch.count(player, itemId) < entry.lot()) {
            player.sendSystemMessage(Component.translatable("middlemanagement.msg.missing_items", entry.lot()).withStyle(ChatFormatting.RED));
            return;
        }
        ItemMatch.remove(player, itemId, entry.lot());
        boolean discovery = data.samplesEverSold.add(itemId);
        long pay = lotBlobs(entry, ItemValues.get(item)) * (discovery ? 2 : 1);
        ItemMatch.give(player, new ItemStack(com.middlemanagement.registry.ModItems.GOOP_BLOB.get()), (int) pay);
        UndoService.record(data, new Transaction("sell_sample", itemId, entry.lot(), "middlemanagement:goop_blob", (int) pay, 0, discovery, Days.realDay()));
        player.sendSystemMessage(Component.translatable(discovery ? "middlemanagement.samples.sold_discovery" : "middlemanagement.samples.sold",
                String.format("%,d", pay)).withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
    }

    /**
     * Direct Deposit and the Drop Box: {@code count} of a sample type. They wait in a per-type deposit until they make up
     * a lot, which then pays on its own. Returns true if the items were taken.
     */
    public static boolean deposit(ServerPlayer player, SampleEntry entry, int count) {
        CareerData data = CareerService.get(player);
        if (data.level < CareerLevels.CREDITS_LEVEL) return false;
        net.minecraft.nbt.CompoundTag held = data.extras.getCompound("deposit");
        int have = held.getInt(entry.item()) + count;
        int lots = have / entry.lot();
        held.putInt(entry.item(), have % entry.lot());
        data.extras.put("deposit", held);
        if (lots == 0) return true;
        ItemStack shown = ItemMatch.displayStack(entry.item());
        long pay = lotBlobs(entry, ItemValues.get(shown.getItem())) * (lots + (data.samplesEverSold.add(entry.item()) ? 1 : 0));
        GoopWallet.giveBlobs(player, pay);
        player.displayClientMessage(Component.translatable("middlemanagement.samples.deposited", lots * entry.lot(),
                shown.getHoverName(), String.format("%,d", pay)).withStyle(ChatFormatting.GREEN), true);
        CareerService.sync(player);
        return true;
    }

    /** Daily Goop ration from the dispenser. */
    public static void claimRation(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        if (!data.hired) {
            player.displayClientMessage(Component.translatable("middlemanagement.dispenser.not_employee"), true);
            return;
        }
        long day = Days.gameDay(player.server);
        if (data.rationDay == day) {
            player.displayClientMessage(Component.translatable("middlemanagement.dispenser.come_back"), true);
            return;
        }
        data.rationDay = day;
        int amount = OfficeConfig.dailyRation();
        ItemMatch.give(player, new ItemStack(com.middlemanagement.registry.ModItems.COMPANY_GOOP.get()), amount);
        player.displayClientMessage(Component.translatable("middlemanagement.dispenser.dispensed", amount), true);
        CareerService.sync(player);
    }
}
