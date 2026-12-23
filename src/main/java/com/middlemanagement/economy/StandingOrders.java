package com.middlemanagement.economy;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.boss.AuditorGeneralEntity;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.keycard.KeycardService;
import com.middlemanagement.util.Days;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Standing orders: up to three items the store files in your cabinet every Minecraft day, at the store price plus 10%.
 * Only while you're online, and a day away is a day skipped, not a pile waiting. What doesn't fit isn't charged.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class StandingOrders {
    public static final int MAX_ORDERS = 3;
    private static final String ORDERS = "orders", DAY = "ordersDay";

    private StandingOrders() {}

    /** Item id to daily count. */
    public static CompoundTag orders(CareerData d) {
        return d.extras.getCompound(ORDERS);
    }

    /** One day's delivery of {@code count}, before any clearance discount. */
    public static long price(Item item, int count, int shopLevel) {
        long store = ShopRules.unitPrice(item, shopLevel) * count;
        return store + (store + 9) / 10;
    }

    public static void add(ServerPlayer player, String itemId, int count) {
        CareerData d = CareerService.get(player);
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl) || count < 1 || count > EconomyService.MAX_BUY) return;
        Item item = BuiltInRegistries.ITEM.get(rl);
        if (ShopRules.check(item, d.shopLevel(), d.scanned) != ShopRules.Verdict.OK) return;
        CompoundTag orders = orders(d);
        String refusal = EconomyService.goopIn(item) > 0 ? "goop" : !orders.contains(rl.toString()) && orders.size() >= MAX_ORDERS ? "full" : null;
        if (refusal != null) {
            player.sendSystemMessage(Component.translatable("middlemanagement.orders." + refusal, MAX_ORDERS).withStyle(ChatFormatting.RED));
            return;
        }
        // The first order starts the clock; later ones ride along with it.
        if (orders.isEmpty()) d.extras.putLong(DAY, Days.gameDay(player.server));
        orders.putInt(rl.toString(), count);
        d.extras.put(ORDERS, orders);
        player.sendSystemMessage(Component.translatable("middlemanagement.orders.added", count, new ItemStack(item).getHoverName()).withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
    }

    public static void remove(ServerPlayer player, String itemId) {
        CareerData d = CareerService.get(player);
        CompoundTag orders = orders(d);
        orders.remove(itemId);
        d.extras.put(ORDERS, orders);
        CareerService.sync(player);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 100 == 50) deliver(player);
    }

    /** Makes today's delivery, if there is one due. */
    public static void deliver(ServerPlayer player) {
        CareerData d = CareerService.get(player);
        CompoundTag orders = orders(d);
        long today = Days.gameDay(player.server);
        if (orders.isEmpty() || d.extras.getLong(DAY) == today) return;
        d.extras.putLong(DAY, today);
        long paid = 0;
        for (String id : orders.getAllKeys()) {
            Item item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            int count = orders.getInt(id);
            ItemStack stack = new ItemStack(item);
            // An item can leave the store (or the game) after it was ordered.
            if (stack.isEmpty() || ShopRules.check(item, d.shopLevel(), d.scanned) != ShopRules.Verdict.OK) {
                skipped(player, "gone", stack.isEmpty() ? Component.literal(id) : stack.getHoverName());
                continue;
            }
            if (d.credits < AuditorGeneralEntity.cleared(d, price(item, count, d.shopLevel()))) {
                skipped(player, "too_poor", stack.getHoverName());
                continue;
            }
            int filed = count - KeycardService.fileAway(player, stack, count);
            if (filed < count) skipped(player, "no_room", stack.getHoverName());
            if (filed == 0) continue;
            long cost = AuditorGeneralEntity.cleared(d, price(item, filed, d.shopLevel()));
            d.credits -= cost;
            paid += cost;
        }
        if (paid > 0) player.sendSystemMessage(Component.translatable("middlemanagement.orders.delivered", String.format("%,d", paid)).withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
    }

    private static void skipped(ServerPlayer player, String why, Component name) {
        player.sendSystemMessage(Component.translatable("middlemanagement.orders." + why, name).withStyle(ChatFormatting.RED));
    }
}
