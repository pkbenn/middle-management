package com.middlemanagement.machine;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.economy.Transaction;
import com.middlemanagement.economy.UndoService;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What the Synthesizer can make and what it costs. Items come from tags middlemanagement:synthesis/level_7 ...
 * level_12 (datapacks can add to them); you can make anything from your level's tag and every tag below it.
 * Cost: the item's value in Goop (64 value each, rounded up), plus {@code machines.synthFePerGoop} FE per Goop.
 * So an iron ingot is 4 Goop and a diamond 128. Goop Blocks in the inventory count as 9 Goop each.
 */
public final class SynthesisService {
    public static final int FIRST_TIER = 7;
    public static final int[] TIERS = {7, 8, 9, 10, 11, 12};
    public static final long GOOP_VALUE = 64;

    private SynthesisService() {}

    public static TagKey<Item> tier(int level) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MiddleManagement.MODID, "synthesis/level_" + level));
    }

    /** Items a player of {@code level} can synthesize, with the level each unlocks at. Works on both sides. */
    public static Map<Item, Integer> available(int level) {
        Map<Item, Integer> out = new LinkedHashMap<>();
        for (int t : TIERS) {
            if (t > level) break;
            for (Holder<Item> h : BuiltInRegistries.ITEM.getTagOrEmpty(tier(t))) {
                out.putIfAbsent(h.value(), t);
            }
        }
        return out;
    }

    public static long goopCost(long value) {
        return (value + GOOP_VALUE - 1) / GOOP_VALUE;
    }

    public static long feCost(long goop) {
        return goop * OfficeConfig.synthFePerGoop();
    }

    public static void synthesize(ServerPlayer player, SynthesizerBlockEntity machine, String itemId, int count) {
        CareerData data = CareerService.get(player);
        ResourceLocation rl = ResourceLocation.tryParse(itemId);
        if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl) || count < 1 || count > 64) return;
        Item item = BuiltInRegistries.ITEM.get(rl);
        int level = player.isCreative() ? 12 : data.level;
        if (!available(level).containsKey(item)) return;
        long value = ItemValues.get(item);
        if (value <= 0) {
            player.sendSystemMessage(Component.translatable("middlemanagement.shop.denied.no_value").withStyle(ChatFormatting.RED));
            return;
        }
        long goop = goopCost(value) * count;
        long fe = feCost(goop);
        long have = com.middlemanagement.economy.GoopWallet.held(player);
        if (have < goop) {
            player.sendSystemMessage(Component.translatable("middlemanagement.synth.need_goop", goop, have).withStyle(ChatFormatting.RED));
            return;
        }
        if (fe > Integer.MAX_VALUE || !machine.spend((int) fe)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.synth.need_power", String.format("%,d", fe),
                    String.format("%,d", machine.stored())).withStyle(ChatFormatting.RED));
            return;
        }
        com.middlemanagement.economy.GoopWallet.take(player, goop);
        ItemMatch.give(player, new ItemStack(item), count);
        UndoService.record(data, new Transaction("goop", BuiltInRegistries.ITEM.getKey(ModItems.COMPANY_GOOP.get()).toString(),
                (int) goop, itemId, count, 0, false, Days.realDay()));
        player.level().playSound(null, machine.getBlockPos(), com.middlemanagement.registry.ModSounds.SYNTHESIZER_RUN.get(), SoundSource.BLOCKS, 0.6F, 1.0F);
        player.sendSystemMessage(Component.translatable("middlemanagement.synth.made", count, new ItemStack(item).getHoverName(), goop)
                .withStyle(ChatFormatting.GREEN));
        CareerService.sync(player);
    }

    /** Sorted cheapest first for the screen. */
    public static List<Map.Entry<Item, Integer>> sorted(Map<Item, Integer> available, Map<Item, Long> values) {
        List<Map.Entry<Item, Integer>> list = new ArrayList<>(available.entrySet());
        list.removeIf(e -> values.getOrDefault(e.getKey(), 0L) <= 0);
        list.sort((a, b) -> Long.compare(values.getOrDefault(a.getKey(), 0L), values.getOrDefault(b.getKey(), 0L)));
        return list;
    }
}
