package com.middlemanagement.economy;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Undo for the last credit or Goop trade. It only works if you still have everything you got from it, untouched
 * (no damaged tools, no renamed items), and for a sale, the credits it paid.
 */
public final class UndoService {
    private UndoService() {}

    public static void record(CareerData data, Transaction tx) {
        data.lastTransaction = tx;
    }

    public static void undo(ServerPlayer player) {
        CareerData data = CareerService.get(player);
        Transaction tx = data.lastTransaction;
        if (tx == null) {
            player.sendSystemMessage(Component.translatable("middlemanagement.undo.nothing").withStyle(ChatFormatting.GRAY));
            return;
        }
        Item got = item(tx.gotItem());
        if (got != null && tx.gotCount() > 0 && countPristine(player, got) < tx.gotCount()) {
            player.sendSystemMessage(Component.translatable("middlemanagement.undo.missing_items", tx.gotCount(),
                    new ItemStack(got).getHoverName()).withStyle(ChatFormatting.RED));
            return;
        }
        if (tx.creditsDelta() > 0 && data.credits < tx.creditsDelta()) {
            player.sendSystemMessage(Component.translatable("middlemanagement.undo.missing_credits",
                    String.format("%,d", tx.creditsDelta())).withStyle(ChatFormatting.RED));
            return;
        }
        if (got != null && tx.gotCount() > 0) removePristine(player, got, tx.gotCount());
        Item paid = item(tx.paidItem());
        if (paid != null && tx.paidCount() > 0) ItemMatch.give(player, new ItemStack(paid), tx.paidCount());
        data.credits -= tx.creditsDelta();
        if (tx.kind().equals("sell_sample") && tx.day() / 7 == Days.realWeek()) {
            // Give back the week's lot and room under the cap.
            data.setSampleLots(tx.paidItem(), data.sampleLotsThisWeek(tx.paidItem()) - 1);
            if (data.sampleCapDay == Days.realWeek()) data.sampleCreditsToday = Math.max(0, data.sampleCreditsToday - tx.creditsDelta());
            if (tx.discovery()) data.samplesEverSold.remove(tx.paidItem());
        }
        data.lastTransaction = null;
        player.sendSystemMessage(Component.translatable("middlemanagement.undo.done").withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
    }

    private static Item item(String id) {
        if (id == null || id.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        return rl != null && BuiltInRegistries.ITEM.containsKey(rl) ? BuiltInRegistries.ITEM.get(rl) : null;
    }

    /** Counts stacks identical to a fresh item (so a worn-out pickaxe can't be refunded at full price). */
    private static int countPristine(ServerPlayer player, Item item) {
        ItemStack fresh = new ItemStack(item);
        Inventory inv = player.getInventory();
        int total = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (ItemStack.isSameItemSameComponents(stack, fresh)) total += stack.getCount();
        }
        return total;
    }

    private static void removePristine(ServerPlayer player, Item item, int amount) {
        ItemStack fresh = new ItemStack(item);
        Inventory inv = player.getInventory();
        int left = amount;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack stack = inv.getItem(i);
            if (ItemStack.isSameItemSameComponents(stack, fresh)) {
                int take = Math.min(left, stack.getCount());
                stack.shrink(take);
                left -= take;
            }
        }
        inv.setChanged();
    }
}
