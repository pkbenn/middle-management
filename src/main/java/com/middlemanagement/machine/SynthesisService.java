package com.middlemanagement.machine;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.EconomyService;
import com.middlemanagement.economy.GoopAccounts;
import com.middlemanagement.economy.GoopWallet;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.economy.ShopRules;
import com.middlemanagement.economy.ShopTable;
import com.middlemanagement.economy.Transaction;
import com.middlemanagement.economy.UndoService;
import com.middlemanagement.goop.GoopEvents;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.Days;
import com.middlemanagement.util.ItemMatch;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * What the Synthesizer can make and what it costs. It makes everything the player has unlocked in the credit store
 * (level and scan), for {@link #DISCOUNT_PERCENT}% under their own store price, paid in Goop Blobs ({@link GoopWallet}),
 * plus {@code machines.synthFePerGoop} FE per Goop. Goop itself is the exception.
 *
 * <p>Items in the tags middlemanagement:synthesis/level_7 ... level_12 that the store doesn't sell (Tenure Goop) can be
 * made from that level at their company value.
 */
public final class SynthesisService {
    public static final int FIRST_TIER = 7;
    public static final int[] TIERS = {7, 8, 9, 10, 11, 12};
    public static final int DISCOUNT_PERCENT = 15;

    private SynthesisService() {}

    public static TagKey<Item> tier(int level) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "synthesis/level_" + level));
    }

    /** Items only the Synthesizer makes, with the level each unlocks at. Works on both sides. */
    public static Map<Item, Integer> exclusives(int level) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        for (int t : TIERS) {
            if (t > level) break;
            for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(tier(t))) {
                if (ShopTable.get(h.value()) == null) out.putIfAbsent(h.value(), t);
            }
        }
        return out;
    }

    /** Whether a player at {@code level} can synthesize {@code item}. Works on both sides. */
    public static boolean canMake(Item item, int level, Set<String> scanned) {
        if (level < FIRST_TIER || EconomyService.goopIn(item) > 0) return false;
        return ShopRules.check(item, level, scanned) == ShopRules.Verdict.OK || exclusives(level).containsKey(item);
    }

    /** Goop Blobs for {@code count} of an item, 0 if it has no price. {@code value} is its company value. */
    public static long blobCost(Item item, int level, int count, long value) {
        long price = ShopTable.get(item) == null ? value * 100 : ShopRules.unitPrice(item, level) * (100 - DISCOUNT_PERCENT);
        long perHundred = 100 * GoopEvents.GOOP_VALUE;
        return (price * count * GoopWallet.BLOBS_PER_GOOP + perHundred - 1) / perHundred;
    }

    /** Power for {@code blobs}, never more than the machine can hold (or the dearest things could never be made). */
    public static int feCost(long blobs) {
        return (int) Math.min(SynthesizerBlockEntity.CAPACITY, blobs * OfficeConfig.synthFePerGoop() / GoopWallet.BLOBS_PER_GOOP);
    }

    public static void synthesize(ServerPlayer player, SynthesizerBlockEntity machine, String itemId, int count) {
        CareerData data = CareerService.get(player);
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl) || count < 1 || count > 64) return;
        Item item = BuiltInRegistries.ITEM.get(rl);
        int level = player.isCreative() ? 12 : data.shopLevel();
        if (!canMake(item, level, data.scanned)) return;
        long blobs = blobCost(item, level, count, ItemValues.get(item));
        if (blobs <= 0) {
            player.sendSystemMessage(Component.translatable("middlemanagement.shop.denied.no_value").withStyle(ChatFormatting.RED));
            return;
        }
        int fe = feCost(blobs);
        GoopAccounts accounts = GoopAccounts.get(player.server);
        long stored = accounts.balance(player.getUUID());
        long carried = GoopWallet.heldBlobs(player);
        long have = stored > Long.MAX_VALUE - carried ? stored : stored + carried;
        if (have < blobs) {
            player.sendSystemMessage(Component.translatable("middlemanagement.synth.need_goop", String.format("%,d", blobs), String.format("%,d", have))
                    .withStyle(ChatFormatting.RED));
            return;
        }
        if (!machine.spend(fe)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.synth.need_power", String.format("%,d", fe),
                    String.format("%,d", machine.stored())).withStyle(ChatFormatting.RED));
            return;
        }
        long fromAccount = Math.min(stored, blobs);
        accounts.add(player.getUUID(), -fromAccount);
        if (fromAccount < blobs) GoopWallet.takeBlobs(player, blobs - fromAccount);
        ItemMatch.give(player, new ItemStack(item), count);
        // An undo holds its count as an int: a bill past that can't be taken back, rather than paid back wrong.
        UndoService.record(data, blobs > Integer.MAX_VALUE ? null : new Transaction("goop", BuiltInRegistries.ITEM.getKey(ModItems.GOOP_BLOB.get()).toString(),
                (int) blobs, itemId, count, 0, false, Days.realDay()));
        player.level().playSound(null, machine.getBlockPos(), com.middlemanagement.registry.ModSounds.SYNTHESIZER_RUN.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
        player.sendSystemMessage(Component.translatable("middlemanagement.synth.made", count, new ItemStack(item).getHoverName(), String.format("%,d", blobs))
                .withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
    }
}
