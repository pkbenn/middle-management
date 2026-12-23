package com.middlemanagement.goop;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.MiddleManagement;
import com.middlemanagement.economy.ItemValues;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.common.Tags;
import net.minecraft.util.RandomSource;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModItems;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;

/**
 * Anything that dies on a goop block (digested or killed there some other way, bosses included) leaves Goop Blobs
 * instead of its normal loot and experience. Players and the Founder, whose fight is on a goop pyramid, are spared.
 *
 * How many blobs depends on the mob. We add up what the mob was worth:
 * <ul>
 *   <li>the company value of the loot it would have dropped,</li>
 *   <li>its experience, at {@link #XP_VALUE} per point,</li>
 *   <li>its toughness: max health to the power 1.5, so big mobs are worth far more than small ones.</li>
 * </ul>
 * Then we keep {@code goop.farmRate} of that (25% by default) and pay it out in blobs (9 blobs = 1 Goop = 64 value).
 *
 * Rough results at the default rate: zombie about 5 blobs, iron golem about 8 goop, warden about 45 goop,
 * wither about 550 goop. Reclamation pays only 10%, so farming is always the better way to make goop from mobs.
 *
 * <p>Then the block that ate the mob takes its cut: each goop block pays at most {@code goop.blockAppetitePerHour}
 * (256) goop an hour before it's full (see {@link GoopAppetite}). Bosses skip that, and Enriched Goop Blocks pay on past it for power. So a 600-zombies-an-hour spawner
 * on a 2-block kill floor is untouched, and a 5,000-an-hour farm needs a wide floor (or a tending player) to pay big.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class GoopEvents {
    /** Company value of one experience point. */
    public static final double XP_VALUE = 8.0;
    /** One blob is a ninth of a 64-value Goop. */
    public static final long GOOP_VALUE = 64;
    public static final double BLOB_VALUE = GOOP_VALUE / 9.0;

    private GoopEvents() {}

    private static boolean wasDigested(DamageSource source) {
        return source != null && source.is(ModDamageTypes.DIGESTED);
    }

    /** Other mods can read this off a dying mob (a game time): its death belongs to the goop, so hand out nothing. */
    public static final String GOOP_DEATH = "middlemanagement_goop_death";
    // The mob dying on goop this tick, so loot other mods spawn by hand at its death is caught too.
    private static LivingEntity dying;
    private static long dyingAt;

    /** True if this mob's remains belong to the goop: it's touching a goop block, whoever landed the last hit. */
    public static boolean onGoop(LivingEntity entity) {
        if (entity instanceof Player || entity instanceof com.middlemanagement.ending.BrianEntity
                || entity instanceof com.middlemanagement.ending.LivingGoopEntity   // goop is already goop
                || com.middlemanagement.goopified.Goopified.is(entity)) {
            return false;
        }
        AABB feet = entity.getBoundingBox();
        feet = new AABB(feet.minX, feet.minY - 0.1, feet.minZ, feet.maxX, feet.minY + 0.1, feet.maxZ);
        return entity.level().getBlockStates(feet).anyMatch(state -> state.getBlock() instanceof GoopBlock);
    }

    private static boolean goopDeath(LivingEntity entity) {
        return entity.getPersistentData().getLong(GOOP_DEATH) == entity.level().getGameTime()
                && entity.getPersistentData().contains(GOOP_DEATH);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void onDeath(LivingDeathEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !(wasDigested(event.getSource()) || onGoop(entity))) {
            return;
        }
        entity.getPersistentData().putLong(GOOP_DEATH, entity.level().getGameTime());
        dying = entity;
        dyingAt = entity.level().getGameTime();
    }

    /** Loot another mod drops straight into the world as the mob dies (not through the drops event) turns to goop too. */
    @SubscribeEvent
    static void onLooseLoot(EntityJoinLevelEvent event) {
        if (dying == null || !(event.getEntity() instanceof ItemEntity item) || event.loadedFromDisk()) {
            return;
        }
        if (dying.level() != event.getLevel() || dyingAt != event.getLevel().getGameTime()) {
            dying = null;
            return;
        }
        ItemStack stack = item.getItem();
        if (item.getOwner() instanceof Player || item.distanceToSqr(dying) > 9 || goop(stack)) {
            return;
        }
        int blobs = blobsFor((double) ItemValues.get(stack.getItem()) * stack.getCount(), dying.getRandom());
        if (blobs <= 0) {
            event.setCanceled(true);
        // shortcut: one stack at most (64 goop blocks, a drop worth about 147,000); split it if a mod ever drops more.
        } else if (blobs <= 64) {
            item.setItem(new ItemStack(ModItems.GOOP_BLOB.get(), blobs));
        } else if (blobs / 9 <= 64) {
            item.setItem(new ItemStack(ModItems.COMPANY_GOOP.get(), blobs / 9));
        } else {
            item.setItem(new ItemStack(ModItems.GOOP_BLOCK.get(), Math.min(64, blobs / 81)));
        }
    }

    private static boolean goop(ItemStack stack) {
        return stack.is(ModItems.GOOP_BLOB.get()) || stack.is(ModItems.COMPANY_GOOP.get()) || stack.is(ModItems.GOOP_BLOCK.get());
    }

    /** Value of a digested mob before the farm rate. Public so the game tests can check the curve. */
    public static double mobValue(LivingEntity entity, Iterable<ItemStack> loot) {
        double value = 0;
        for (ItemStack stack : loot) {
            value += (double) ItemValues.get(stack.getItem()) * stack.getCount();
        }
        if (entity.level() instanceof ServerLevel server) {
            value += entity.getExperienceReward(server, null) * XP_VALUE;
        }
        value += Math.pow(Math.max(1.0F, entity.getMaxHealth()), 1.5);
        return value;
    }

    /** Blobs for a value, rounding the remainder up or down at random so small mobs still pay out on average. */
    public static int blobsFor(double value, RandomSource random) {
        return round(value * OfficeConfig.goopFarmRate() / BLOB_VALUE, random);
    }

    /** Blobs a digested mob pays after the goop block that ate it takes its cut. */
    public static int payout(LivingEntity entity, double value, RandomSource random) {
        double blobs = value * OfficeConfig.goopFarmRate() / BLOB_VALUE;
        if (entity.level() instanceof ServerLevel server && !entity.getType().is(Tags.EntityTypes.BOSSES)
                && entity.getPersistentData().contains(GoopBlock.LAST_BLOCK)) {
            BlockPos at = BlockPos.of(entity.getPersistentData().getLong(GoopBlock.LAST_BLOCK));
            blobs = GoopAppetite.digest(server, at, blobs);
        }
        return round(blobs, random);
    }

    private static int round(double blobs, RandomSource random) {
        int whole = (int) Math.min(Integer.MAX_VALUE / 2, Math.floor(blobs));
        if (random.nextDouble() < blobs - whole) {
            whole++;
        }
        return whole;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDrops(LivingDropsEvent event) {
        LivingEntity entity = event.getEntity();
        if (!wasDigested(event.getSource()) && !goopDeath(entity)) {
            return;
        }
        List<ItemStack> loot = new ArrayList<>();
        for (ItemEntity drop : event.getDrops()) {
            loot.add(drop.getItem());
        }
        int blobs = payout(entity, mobValue(entity, loot), entity.getRandom());
        event.getDrops().clear();
        int max = ModItems.GOOP_BLOB.get().getDefaultMaxStackSize();
        // Very valuable mobs pay out in Goop rather than hundreds of blob stacks.
        int goop = blobs / 9 >= 64 ? blobs / 9 : 0;
        blobs -= goop * 9;
        addStacks(event, entity, ModItems.COMPANY_GOOP.get(), goop, 64);
        addStacks(event, entity, ModItems.GOOP_BLOB.get(), blobs, max);
    }

    private static void addStacks(LivingDropsEvent event, LivingEntity entity, net.minecraft.world.item.Item item,
                                  int count, int max) {
        while (count > 0) {
            int n = Math.min(count, max);
            count -= n;
            event.getDrops().add(new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                    new ItemStack(item, n)));
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onExperience(LivingExperienceDropEvent event) {
        if (wasDigested(event.getEntity().getLastDamageSource()) || goopDeath(event.getEntity())) {
            event.setDroppedExperience(0);
        }
    }
}
