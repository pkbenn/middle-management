package com.middlemanagement.career;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.economy.EconomyService;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.economy.SampleEntry;
import com.middlemanagement.goop.GoopEvents;
import com.middlemanagement.registry.ModEnchantments;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

import java.util.Iterator;
import java.util.Map;

/** What the company's enchantments do (Seniority and Paid Leave live in {@link PromotionPerks}). */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class CompanyEnchantments {
    /** Reclamation: blocks worth this much or less count as junk. Cobble, dirt, netherrack and deepslate are 1. */
    public static final long JUNK_MAX = 16;
    /** Reclamation keeps this share of the junk's value, in Goop Blobs. Better than a Reclamation Unit's 10%. */
    public static final double RECLAIM_RATE = 0.25;

    private CompanyEnchantments() {}

    /** Direct Deposit: sample drops from your kills go to the Biodiversity Program instead of the floor. */
    @SubscribeEvent
    static void onMobDrops(LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) return;
        if (ModEnchantments.level(player.level(), ModEnchantments.DIRECT_DEPOSIT, player.getMainHandItem()) <= 0) return;
        Map<String, SampleEntry> samples = EconomyService.sampleMap();
        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack stack = it.next().getItem();
            SampleEntry entry = samples.get(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            if (entry == null || !stack.getComponentsPatch().isEmpty()) continue;
            if (EconomyService.deposit(player, entry, stack.getCount())) it.remove();
        }
    }

    /** Reclamation: junk blocks broken with the tool come out as Goop Blobs. */
    /** Goop Drops: share of a kill's worth (experience and toughness, as goop farms count it) paid in blobs, per level. */
    public static final double GOOP_DROPS_PER_LEVEL = 0.05, GOOP_DROPS_BASE = 0.03;

    /** Goop Drops: weapon kills drop Goop Blobs on top of the normal loot. Players and Herobrine's summons don't pay. */
    @SubscribeEvent
    static void onGoopDrops(LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || event.getEntity() instanceof net.minecraft.world.entity.player.Player) return;
        if (com.middlemanagement.goopified.Goopified.summoned(event.getEntity())) return;
        int lvl = ModEnchantments.level(player.level(), ModEnchantments.GOOP_DROPS, player.getMainHandItem());
        if (lvl <= 0) return;
        double rate = GOOP_DROPS_BASE + GOOP_DROPS_PER_LEVEL * lvl;
        double value = com.middlemanagement.goop.GoopEvents.mobValue(event.getEntity(), java.util.List.of());
        double blobs = value * rate / com.middlemanagement.goop.GoopEvents.BLOB_VALUE;
        int whole = (int) Math.min(64 * 9, Math.floor(blobs));
        if (player.getRandom().nextDouble() < blobs - whole) whole++;
        var e = event.getEntity();
        while (whole > 0) {
            int n = Math.min(whole, 64);
            whole -= n;
            event.getDrops().add(new ItemEntity(e.level(), e.getX(), e.getY(), e.getZ(), new ItemStack(ModItems.GOOP_BLOB.get(), n)));
        }
    }

    @SubscribeEvent
    static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player)) return;
        if (ModEnchantments.level(player.level(), ModEnchantments.RECLAMATION, event.getTool()) <= 0) return;
        CareerData data = CareerService.get(player);
        double progress = data.extras.getDouble("reclaimProgress");
        boolean any = false;
        Iterator<ItemEntity> it = event.getDrops().iterator();
        while (it.hasNext()) {
            ItemStack stack = it.next().getItem();
            if (stack.is(ModItems.GOOP_BLOB.get()) || !stack.getComponentsPatch().isEmpty()) continue;
            long value = ItemValues.get(stack.getItem());
            if (value <= 0 || value > JUNK_MAX) continue;
            progress += value * stack.getCount() * RECLAIM_RATE;
            it.remove();
            any = true;
        }
        if (!any) return;
        int blobs = (int) (progress / GoopEvents.BLOB_VALUE);
        progress -= blobs * GoopEvents.BLOB_VALUE;
        data.extras.putDouble("reclaimProgress", progress);
        if (blobs > 0) {
            var pos = event.getPos();
            event.getDrops().add(new ItemEntity(event.getLevel(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(ModItems.GOOP_BLOB.get(), blobs)));
        }
    }
}
