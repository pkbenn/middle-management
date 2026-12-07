package com.middlemanagement.economy;

import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Goop carried in the inventory, counting each Goop Block as 9. Machines that charge Goop (Synthesizer, Maintenance
 * Desk) pay from here, loose Goop first, then Goop Blocks with the change handed back. Without blocks counting, big
 * jobs couldn't be paid at all: a full inventory of loose Goop is only 2,304.
 */
public final class GoopWallet {
    public static final int PER_BLOCK = 9;

    private GoopWallet() {}

    public static long held(Player player) {
        Inventory inv = player.getInventory();
        return (long) inv.countItem(ModItems.COMPANY_GOOP.get()) + (long) PER_BLOCK * inv.countItem(ModItems.GOOP_BLOCK.get());
    }

    /** Takes {@code amount} Goop. Returns false (taking nothing) if the player doesn't carry that much. */
    public static boolean take(Player player, long amount) {
        if (held(player) < amount) return false;
        Inventory inv = player.getInventory();
        long left = amount;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(ModItems.COMPANY_GOOP.get())) continue;
            int t = (int) Math.min(left, s.getCount());
            s.shrink(t);
            left -= t;
        }
        int change = 0;
        for (int i = 0; i < inv.getContainerSize() && left > 0; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.is(ModItems.GOOP_BLOCK.get())) continue;
            int blocks = (int) Math.min(s.getCount(), (left + PER_BLOCK - 1) / PER_BLOCK);
            s.shrink(blocks);
            long paid = (long) blocks * PER_BLOCK;
            if (paid > left) change += (int) (paid - left);
            left = Math.max(0, left - paid);
        }
        inv.setChanged();
        if (change > 0) ItemMatch.give(player, new ItemStack(ModItems.COMPANY_GOOP.get()), change);
        return true;
    }
}
