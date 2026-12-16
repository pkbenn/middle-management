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

    /** Goop in one of {@code item}: 1 for Goop, 9 for a Goop Block, 0 for anything else. */
    public static int goopIn(Item item) {
        if (item == com.middlemanagement.registry.ModItems.COMPANY_GOOP.get()) return 1;
        if (item == com.middlemanagement.registry.ModItems.GOOP_BLOCK.get()) return 9;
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
        long value = Requisitions.buyValue(item, ItemValues.get(item));
        java.util.Map<String, SampleEntry> samples = sampleMap();
        ShopRules.Verdict verdict = ShopRules.check(item, data.shopLevel(), value, samples, data.scanned);
        if (verdict != ShopRules.Verdict.OK) {
            int gearLevel = com.middlemanagement.gear.GearService.shopLevel(item);
            Component why = verdict == ShopRules.Verdict.GATED && gearLevel > 0
                    ? (gearLevel > CareerLevels.MAX_LEVEL ? Component.translatable("middlemanagement.shop.denied.excluded")
                            : Component.translatable("middlemanagement.shop.denied.gear", gearLevel))
                    : Component.translatable("middlemanagement.shop.denied." + verdict.name().toLowerCase(java.util.Locale.ROOT));
            player.sendSystemMessage(why.copy().withStyle(ChatFormatting.RED));
            return;
        }
        long total = com.middlemanagement.boss.AuditorGeneralEntity.cleared(data, ShopRules.unitPrice(item, data.shopLevel(), value, samples) * count);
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

    /** Sells one lot of a mob drop. Seven lots per type per real week, with a weekly cap of seven directives' pay. */
    public static void sellSample(ServerPlayer player, String itemId) {
        CareerData data = CareerService.get(player);
        if (data.level < CareerLevels.CREDITS_LEVEL) return;
        SampleEntry entry = OfficeData.samples().stream().filter(s -> s.item().equals(itemId)).findFirst().orElse(null);
        if (entry == null) return;
        long today = Days.realDay();
        long week = Days.realWeek();
        if (data.sampleCapDay != week) {
            data.sampleCapDay = week;
            data.sampleCreditsToday = 0;
        }
        int lots = data.sampleLotsThisWeek(itemId);
        if (lots >= CareerData.SAMPLE_LOTS_PER_WEEK) {
            player.sendSystemMessage(Component.translatable("middlemanagement.samples.already_today", CareerData.SAMPLE_LOTS_PER_WEEK).withStyle(ChatFormatting.RED));
            return;
        }
        long cap = CareerLevels.sampleWeeklyCap(data.level);
        long room = cap - data.sampleCreditsToday;
        if (room <= 0) {
            player.sendSystemMessage(Component.translatable("middlemanagement.samples.cap_reached").withStyle(ChatFormatting.RED));
            return;
        }
        if (ItemMatch.count(player, itemId) < entry.lot()) {
            player.sendSystemMessage(Component.translatable("middlemanagement.msg.missing_items", entry.lot()).withStyle(ChatFormatting.RED));
            return;
        }
        boolean discovery = !data.samplesEverSold.contains(itemId);
        long pay = Math.round(CareerLevels.samplePay(data.level) * entry.pay() * (discovery ? 2.0 : 1.0));
        pay = Math.min(pay, room);
        ItemMatch.remove(player, itemId, entry.lot());
        data.credits += pay;
        data.sampleCreditsToday += pay;
        data.setSampleLots(itemId, lots + 1);
        data.samplesEverSold.add(itemId);
        UndoService.record(data, new Transaction("sell_sample", itemId, entry.lot(), "", 0, pay, discovery, today));
        player.sendSystemMessage(Component.translatable(discovery ? "middlemanagement.samples.sold_discovery" : "middlemanagement.samples.sold",
                String.format("%,d", pay)).withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
    }

    /**
     * Direct Deposit: {@code count} of a sample type straight from a kill. Accepted only while there are lots and budget
     * left this week (otherwise the drops stay on the ground). Accepted items wait in a per-type deposit until they make
     * up a lot, which then sells on its own. Returns true if the items were taken.
     */
    public static boolean deposit(ServerPlayer player, SampleEntry entry, int count) {
        CareerData data = CareerService.get(player);
        if (data.level < CareerLevels.CREDITS_LEVEL) return false;
        long week = Days.realWeek();
        if (data.sampleCapDay != week) {
            data.sampleCapDay = week;
            data.sampleCreditsToday = 0;
        }
        long cap = CareerLevels.sampleWeeklyCap(data.level);
        if (data.sampleLotsThisWeek(entry.item()) >= CareerData.SAMPLE_LOTS_PER_WEEK || data.sampleCreditsToday >= cap) return false;
        net.minecraft.nbt.CompoundTag held = data.extras.getCompound("deposit");
        int have = held.getInt(entry.item()) + count;
        boolean sold = false;
        while (have >= entry.lot() && data.sampleLotsThisWeek(entry.item()) < CareerData.SAMPLE_LOTS_PER_WEEK
                && data.sampleCreditsToday < cap) {
            boolean discovery = !data.samplesEverSold.contains(entry.item());
            long pay = Math.round(CareerLevels.samplePay(data.level) * entry.pay() * (discovery ? 2.0 : 1.0));
            pay = Math.min(pay, cap - data.sampleCreditsToday);
            have -= entry.lot();
            data.credits += pay;
            data.sampleCreditsToday += pay;
            data.setSampleLots(entry.item(), data.sampleLotsThisWeek(entry.item()) + 1);
            data.samplesEverSold.add(entry.item());
            player.displayClientMessage(Component.translatable("middlemanagement.samples.deposited", entry.lot(),
                    ItemMatch.displayStack(entry.item()).getHoverName(), String.format("%,d", pay)).withStyle(ChatFormatting.GREEN), true);
            sold = true;
        }
        held.putInt(entry.item(), have);
        data.extras.put("deposit", held);
        if (sold) CareerService.sync(player);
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
