package com.middlemanagement.economy;

import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Goop carried in the inventory, counting each Goop Block as 9. Machines that charge Goop (Synthesizer, Maintenance
 * Desk) pay from here, loose Goop first, then Goop Blocks with the change handed back. Without blocks counting, big
 * jobs couldn't be paid at all: a full inventory of loose Goop is only 2,304.
 *
 * <p>The Synthesizer counts in Goop Blobs (9 to a Goop) and also takes blobs and Enriched Goop.
 */
public final class GoopWallet {
    public static final int PER_BLOCK = 9;
    public static final int BLOBS_PER_GOOP = 9;

    private GoopWallet() {}

    public static long held(Player player) {
        Inventory inv = player.getInventory();
        return (long) inv.countItem(ModItems.COMPANY_GOOP.get()) + (long) PER_BLOCK * inv.countItem(ModItems.GOOP_BLOCK.get());
    }

    /**
     * Every kind of goop in blobs, smallest first. Enriched Goop counts as the 4 Goop it takes to make, not its higher
     * company value: change comes back as plain goop, so anything more would mint goop.
     */
    private static Map<Item, Integer> blobs() {
        Map<Item, Integer> units = new LinkedHashMap<>();
        units.put(ModItems.GOOP_BLOB.get(), 1);
        units.put(ModItems.COMPANY_GOOP.get(), BLOBS_PER_GOOP);
        units.put(ModItems.ENRICHED_GOOP.get(), 4 * BLOBS_PER_GOOP);
        units.put(ModItems.GOOP_BLOCK.get(), PER_BLOCK * BLOBS_PER_GOOP);
        units.put(ModItems.ENRICHED_GOOP_BLOCK.get(), 9 * 4 * BLOBS_PER_GOOP);
        return units;
    }

    /** Blobs one of {@code item} is worth, 0 if it isn't goop. */
    public static int blobsIn(Item item) {
        return blobs().getOrDefault(item, 0);
    }

    /** Takes all the goop {@code player} carries and returns its worth in blobs. */
    public static long takeAll(Player player) {
        long total = heldBlobs(player);
        for (Item item : blobs().keySet()) {
            int n = player.getInventory().countItem(item);
            if (n > 0) ItemMatch.remove(player, item, n);
        }
        return total;
    }

    public static long heldBlobs(Player player) {
        long total = 0;
        for (Map.Entry<Item, Integer> u : blobs().entrySet()) total += (long) u.getValue() * player.getInventory().countItem(u.getKey());
        return total;
    }

    /** Takes {@code amount} blobs' worth, smallest kinds first, change handed back. False (taking nothing) if that's too much. */
    public static boolean takeBlobs(Player player, long amount) {
        if (heldBlobs(player) < amount) return false;
        long left = amount;
        for (Map.Entry<Item, Integer> u : blobs().entrySet()) {
            int each = u.getValue();
            int n = (int) Math.min(player.getInventory().countItem(u.getKey()), (left + each - 1) / each);
            if (n <= 0) continue;
            ItemMatch.remove(player, u.getKey(), n);
            left -= (long) n * each;
        }
        if (left < 0) giveBlobs(player, -left);
        return true;
    }

    /** Hands out {@code amount} blobs' worth as Goop Blocks, Goop and blobs. */
    public static void giveBlobs(Player player, long amount) {
        int block = PER_BLOCK * BLOBS_PER_GOOP;
        give(player, ModItems.GOOP_BLOCK.get(), amount / block);
        give(player, ModItems.COMPANY_GOOP.get(), amount % block / BLOBS_PER_GOOP);
        give(player, ModItems.GOOP_BLOB.get(), amount % BLOBS_PER_GOOP);
    }

    private static void give(Player player, Item item, long count) {
        if (count > 0) ItemMatch.give(player, new ItemStack(item), (int) count);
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
