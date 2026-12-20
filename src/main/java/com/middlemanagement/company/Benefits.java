package com.middlemanagement.company;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerLevels;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModItems;
import com.middlemanagement.util.ItemMatch;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The benefits package and company services, bought from the desk's BENEFITS tab with credits. Perks:
 * Life Insurance (keep everything on one death; hold up to {@link #MAX_POLICIES}), Wellness Plan (regeneration in
 * company territory), Commuter Pass (half-price Reassembler trips), Flexible Hours (7 more overtime boards a week).
 * The timed perks last {@link #PLAYED_MS} of time actually spent online: the clock stops while you're logged off, so
 * nothing runs out while you're at work.
 * Services: Guard Contract, Branch Office Charter, Field Drone.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Benefits {
    public static final long WEEK_MS = 7L * 24 * 60 * 60 * 1000;
    /** How long a timed perk lasts, counting only time online. */
    public static final long PLAYED_MS = 10L * 60 * 60 * 1000;
    private static final String[] TIMED = {"wellness", "commuter", "flex"};
    /** Commuter Pass: Temporal Reassembler trips cost this share of the normal price. */
    public static final int COMMUTER_PERCENT = 50;

    /**
     * id, level needed, price in percent of a task's pay at your level, one-use or service, how many percent the
     * price rises each level past 4, and the Goop price at Levels 2 and 3 (before credits exist; 0 = not on offer).
     */
    /** What an offer costs this employee: Security pays less for Guard Contracts (round 18 departments). */
    public static long priceFor(Offer offer, com.middlemanagement.career.CareerData d) {
        long price = offer.price(d.level);
        return offer.id().equals("guard_contract") ? com.middlemanagement.department.DepartmentService.contractPrice(d, price) : price;
    }

    public record Offer(String id, int level, int pricePercent, boolean service, int risePercent, int goopL2, int goopL3) {
        Offer(String id, int level, int pricePercent, boolean service) {
            this(id, level, pricePercent, service, 0, 0, 0);
        }

        /** Credits at {@code playerLevel} (0 before credits unlock). */
        public long price(int playerLevel) {
            if (playerLevel < CareerLevels.CREDITS_LEVEL) return 0;
            int pct = pricePercent + risePercent * Math.max(0, playerLevel - 4);   // rises from Level 4, where it always has
            return CareerLevels.taskPay(playerLevel) * pct / 100;
        }

        /** Goop at {@code playerLevel}, for the services sold before credits unlock (0 otherwise). */
        public int goopPrice(int playerLevel) {
            if (playerLevel >= CareerLevels.CREDITS_LEVEL) return 0;
            return playerLevel == 2 ? goopL2 : playerLevel == 3 ? goopL3 : 0;
        }

        public boolean paysInGoop(int playerLevel) {
            return goopPrice(playerLevel) > 0;
        }
    }

    /**
     * Round 10: everything 15% cheaper than before. Guards and drones open earlier (Levels 2 and 3, paid in Goop until
     * credits arrive at 4). Guards now start weak and get better armor and aim as you're promoted, so their price climbs
     * each level: 85% of a task's pay at Level 4, about 2.5 tasks' pay at 12.
     */
    public static final Offer[] OFFERS = {
            new Offer("life", 4, 510, false),
            new Offer("wellness", 4, 255, false),
            new Offer("commuter", 4, 170, false),
            new Offer("flex", 4, 340, false),
            new Offer("guard_contract", 2, 85, true, 21, 96, 160),
            new Offer("branch", 4, 680, true),
            new Offer("drone", 3, 170, true, 0, 0, 256),
    };

    /** Life Insurance policies one employee can hold at once. Each one covers a single death. */
    public static final int MAX_POLICIES = 3;

    private Benefits() {}

    /** Life Insurance policies held. Saves from before policies stacked stored a single "perk_life" flag. */
    public static int policies(CareerData data) {
        int n = data.extras.getInt("lifePolicies");
        if (data.extras.getBoolean("perk_life")) n = Math.max(n, 1);
        return n;
    }

    public static void setPolicies(CareerData data, int n) {
        data.extras.remove("perk_life");
        data.extras.putInt("lifePolicies", Math.max(0, Math.min(MAX_POLICIES, n)));
    }

    public static boolean active(CareerData data, String perk) {
        if (perk.equals("life")) return policies(data) > 0;
        return data.extras.getLong("perk_" + perk) > System.currentTimeMillis();
    }

    /** Percent of the normal Reassembler price this employee pays. */
    public static int travelPercent(CareerData data) {
        return active(data, "commuter") ? COMMUTER_PERCENT : 100;
    }

    public static int extraOvertime(CareerData data) {
        return active(data, "flex") ? 1 : 0;
    }

    /** BENEFITS tab BUY button. */
    public static void buy(ServerPlayer player, String id) {
        CareerData data = CareerService.get(player);
        Offer offer = null;
        for (Offer o : OFFERS) if (o.id.equals(id)) offer = o;
        if (offer == null || !data.hired || data.level < offer.level) return;
        if (offer.id.equals("life") && policies(data) >= MAX_POLICIES) {
            player.displayClientMessage(Component.translatable("middlemanagement.benefits.life_max", MAX_POLICIES).withStyle(ChatFormatting.RED), true);
            return;
        }
        if (offer.id.equals("branch") && data.extras.getBoolean("branchBought")) return;
        if (offer.paysInGoop(data.level)) {
            if (!com.middlemanagement.economy.GoopWallet.take(player, offer.goopPrice(data.level))) {
                player.displayClientMessage(Component.translatable("middlemanagement.benefits.too_poor_goop", offer.goopPrice(data.level))
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
        } else {
            if (data.level < CareerLevels.CREDITS_LEVEL) return;
            long price = priceFor(offer, data);
            if (data.credits < price) {
                player.displayClientMessage(Component.translatable("middlemanagement.benefits.too_poor").withStyle(ChatFormatting.RED), true);
                return;
            }
            data.credits -= price;
        }
        switch (offer.id) {
            case "life" -> setPolicies(data, policies(data) + 1);
            case "wellness", "commuter", "flex" -> {
                long from = Math.max(System.currentTimeMillis(), data.extras.getLong("perk_" + offer.id));
                data.extras.putLong("perk_" + offer.id, from + PLAYED_MS);
            }
            case "guard_contract" -> ItemMatch.give(player, new ItemStack(ModItems.GUARD_CONTRACT.get()), 1);
            case "branch" -> {
                data.extras.putBoolean("branchBought", true);
                ItemMatch.give(player, new ItemStack(ModItems.BRANCH_CHARTER.get()), 1);
            }
            case "drone" -> ItemMatch.give(player, new ItemStack(ModItems.FIELD_DRONE.get()), 1);
            default -> { }
        }
        player.displayClientMessage(Component.translatable("middlemanagement.benefits.bought",
                Component.translatable("middlemanagement.benefits." + offer.id)).withStyle(ChatFormatting.GREEN), true);
        CareerService.sync(player);
    }

    // ---------------------------------------------------------------- the clock only runs while you're online

    /** Logging off: park what's left of each timed perk. */
    @SubscribeEvent
    static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        park(CareerService.get(player), System.currentTimeMillis());
    }

    public static void park(CareerData data, long now) {
        for (String perk : TIMED) {
            long until = data.extras.getLong("perk_" + perk);
            if (until <= now) continue;
            data.extras.putLong("perkLeft_" + perk, until - now);
            data.extras.remove("perk_" + perk);
        }
    }

    /** Logging back on: the parked time starts running again. */
    @SubscribeEvent
    static void onLogin(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        resume(CareerService.get(player), System.currentTimeMillis());
    }

    public static void resume(CareerData data, long now) {
        for (String perk : TIMED) {
            long left = data.extras.getLong("perkLeft_" + perk);
            if (left <= 0) continue;
            data.extras.putLong("perk_" + perk, Math.max(now, data.extras.getLong("perk_" + perk)) + left);
            data.extras.remove("perkLeft_" + perk);
        }
    }

    // ---------------------------------------------------------------- Wellness Plan

    @SubscribeEvent
    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 80 != 0) return;
        CareerData data = CareerService.get(player);
        if (!data.hired || !active(data, "wellness")) return;
        boolean territory = TowerService.nearestTower(player.serverLevel(), player.blockPosition(), 48).isPresent()
                || TerritoryData.get(player.server).villageAt(player.level().dimension(), player.blockPosition()) != null;
        if (territory) player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 0, true, false, true));
    }

    // ---------------------------------------------------------------- Life Insurance

    /**
     * Insured deaths: the whole inventory (armor and offhand too) and all XP are taken off the player the moment they
     * die, before any drops exist, so grave mods (Corail Tombstone, Gravestone) never see them. One policy is used up.
     * Everything comes back, in the same slots, on respawn. keepInventory worlds don't use a policy.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        CareerData data = CareerService.get(player);
        if (policies(data) <= 0 || data.extras.contains("insuredItems")) return;
        HolderLookup.Provider registries = player.registryAccess();
        ListTag kept = new ListTag();
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack.isEmpty()) continue;
            CompoundTag t = (CompoundTag) stack.save(registries);
            t.putInt("Slot", i);
            kept.add(t);
            inv.setItem(i, ItemStack.EMPTY);
        }
        data.extras.put("insuredItems", kept);
        data.extras.putInt("insuredLevel", player.experienceLevel);
        data.extras.putFloat("insuredProgress", player.experienceProgress);
        setPolicies(data, policies(data) - 1);
        PENDING.add(player.getUUID());
    }

    /** Players whose insured death is in progress, so a death another mod cancels can be undone at once. */
    private static final java.util.Set<java.util.UUID> PENDING = new java.util.HashSet<>();

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    static void onDeathSettled(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !PENDING.remove(player.getUUID())) return;
        if (event.isCanceled() && !player.isDeadOrDying()) { // still dead: the death moved elsewhere, respawn restores
            // Something saved them after all: hand everything straight back and refund the policy.
            CareerData data = CareerService.get(player);
            restore(player, data);
            setPolicies(data, policies(data) + 1);
        }
    }

    @SubscribeEvent
    static void onXpDrop(LivingExperienceDropEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CareerService.get(player).extras.contains("insuredItems")) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        CareerData data = CareerService.get(player);
        if (!data.extras.contains("insuredItems")) return;
        restore(player, data);
        player.displayClientMessage(Component.translatable("middlemanagement.benefits.claim", policies(data)).withStyle(ChatFormatting.AQUA), false);
        CareerService.sync(player);
    }

    public static void restore(ServerPlayer player, CareerData data) {
        Inventory inv = player.getInventory();
        for (Tag t : data.extras.getList("insuredItems", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            int slot = c.getInt("Slot");
            ItemStack.parse(player.registryAccess(), c).ifPresent(s -> {
                if (slot >= 0 && slot < inv.getContainerSize() && inv.getItem(slot).isEmpty()) inv.setItem(slot, s);
                else ItemMatch.give(player, s, s.getCount());
            });
        }
        player.setExperienceLevels(data.extras.getInt("insuredLevel"));
        player.experienceProgress = data.extras.getFloat("insuredProgress");
        data.extras.remove("insuredItems");
        data.extras.remove("insuredLevel");
        data.extras.remove("insuredProgress");
    }
}
