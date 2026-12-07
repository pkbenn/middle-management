package com.middlemanagement.goopified;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Goopified mobs (round 19, the person's design). A monster that dies on goop grass once the goop is spreading may get
 * back up a couple of seconds later, goopified: the same monster under a coat of white goop. Like the goop animals and
 * living goop, it leaves players alone until one hits it (then it and every goopified mob within 16 blocks go after
 * that player for 30 seconds), and it never breaks, takes or blows up a block. Deaths on goop BLOCKS never count, so a
 * goop block mob farm stays a farm. Herobrine also raises goopified mobs in the final fight; those are tagged
 * {@link #SUMMON_TAG}, go straight for the fighters and drop nothing.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Goopified {
    private Goopified() {}

    /** Herobrine's own: they attack players on sight, drop nothing and go back into him in the second phase. */
    public static final String SUMMON_TAG = "middlemanagement_herobrines_goopified";
    /** Two in five monsters that die on goop grass get back up. */
    public static final float RISE_CHANCE = 0.4F;
    /** No more get up near a spot with this many goopified already within {@link #CROWD_RADIUS} blocks. */
    public static final int CROWD = 8, CROWD_RADIUS = 32;
    /** How long a body lies there before it gets back up. */
    public static final int RISE_DELAY = 40;
    /** Hitting one angers every goopified mob this close, for this long. */
    public static final double ALERT_RADIUS = 16;
    public static final int ANGER_TICKS = 600;

    public static boolean is(@Nullable Entity e) {
        return e instanceof GoopifiedMob;
    }

    public static boolean summoned(Entity e) {
        return e.getTags().contains(SUMMON_TAG);
    }

    /** The goopified version of a monster, or null if the goop doesn't keep that kind. */
    @Nullable
    public static EntityType<? extends Mob> goopVersion(EntityType<?> type) {
        if (type == EntityType.ZOMBIE || type == EntityType.HUSK) return ModEntities.GOOPIFIED_ZOMBIE.get();
        if (type == EntityType.SKELETON || type == EntityType.STRAY) return ModEntities.GOOPIFIED_SKELETON.get();
        if (type == EntityType.SPIDER) return ModEntities.GOOPIFIED_SPIDER.get();
        if (type == EntityType.CREEPER) return ModEntities.GOOPIFIED_CREEPER.get();
        if (type == EntityType.ENDERMAN) return ModEntities.GOOPIFIED_ENDERMAN.get();
        return null;
    }

    public static List<EntityType<? extends Mob>> kinds() {
        return List.of(ModEntities.GOOPIFIED_ZOMBIE.get(), ModEntities.GOOPIFIED_SKELETON.get(), ModEntities.GOOPIFIED_SPIDER.get(),
                ModEntities.GOOPIFIED_CREEPER.get(), ModEntities.GOOPIFIED_ENDERMAN.get());
    }

    // ---------------------------------------------------------------- temper

    /** Whom a goopified mob is angry at, and until when. Not saved: a reload calms it down. */
    public static final class Anger {
        @Nullable
        private UUID at;
        private long until;

        public boolean at(Mob self, Player player) {
            return at != null && at.equals(player.getUUID()) && self.level().getGameTime() < until;
        }

        public void provoke(Mob self, Player player) {
            at = player.getUUID();
            until = self.level().getGameTime() + ANGER_TICKS;
            self.setTarget(player);
        }
    }

    /** Whether {@code mob} goes after {@code player}: Herobrine's always do, the rest only while angry at them. */
    public static boolean wantsToFight(Mob mob, Player player) {
        if (player.isCreative() || player.isSpectator()) return false;
        return summoned(mob) || (mob instanceof GoopifiedMob g && g.anger().at(mob, player));
    }

    /**
     * Replaces a monster's target goals: whoever hit it (other than a player or more goop), and players only as
     * {@link #wantsToFight} allows. Call from registerGoals after super.
     */
    public static void targetGoals(PathfinderMob mob, GoalSelector targets) {
        removeGoals(targets, g -> true);
        targets.addGoal(1, new HurtByTargetGoal(mob, Player.class, GoopifiedMob.class));
        targets.addGoal(2, new NearestAttackableTargetGoal<>(mob, Player.class, 10, true, false,
                p -> p instanceof Player player && wantsToFight(mob, player)));
    }

    public static void removeGoals(GoalSelector goals, Predicate<Goal> which) {
        List<Goal> drop = new ArrayList<>();
        for (WrappedGoal w : goals.getAvailableGoals()) if (which.test(w.getGoal())) drop.add(w.getGoal());
        drop.forEach(goals::removeGoal);
    }

    /** Every server tick: let go of a player it no longer has a quarrel with (the 30 seconds are up). */
    public static void dropStaleTarget(Mob mob) {
        if (mob.getTarget() instanceof Player player && !wantsToFight(mob, player)) mob.setTarget(null);
    }

    /** A player hit one: it and every goopified mob near it go after that player. Call from hurt() when the hit landed. */
    public static void onHurt(Mob self, DamageSource source) {
        if (self.level().isClientSide() || !(source.getEntity() instanceof Player player) || player.isCreative() || player.isSpectator()) return;
        for (Mob m : self.level().getEntitiesOfClass(Mob.class, self.getBoundingBox().inflate(ALERT_RADIUS), e -> e instanceof GoopifiedMob && e.isAlive())) {
            ((GoopifiedMob) m).anger().provoke(m, player);
        }
    }

    // ---------------------------------------------------------------- getting back up

    /** Whether the goop is far enough along for monsters to rise. */
    public static boolean awake(ServerLevel level) {
        if (!OfficeConfig.goopifiedMobs()) return false;
        TakeoverData data = TakeoverData.get(level.getServer());
        return !data.reverting && !data.stalemate && TakeoverService.stage(data) >= TakeoverService.EXPANSION;
    }

    /** Where it died counts: on goop grass (or just above it). A goop BLOCK is never goop grass, so farms are safe. */
    public static boolean groundAllows(LivingEntity dead) {
        if (TakeoverService.onGoopGrass(dead)) return true;
        BlockPos below = dead.blockPosition().below();
        return dead.level().getBlockState(below).is(ModBlocks.GOOP_GRASS.get());
    }

    public static boolean crowded(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(CROWD_RADIUS),
                e -> e instanceof GoopifiedMob && !summoned(e)).size() >= CROWD;
    }

    /** Whether this death could rise at all (before the dice). Public for the game tests. */
    public static boolean couldRise(LivingEntity dead, DamageSource source) {
        if (is(dead) || dead.isBaby() || dead.hasCustomName() || dead.isPassenger() || dead.isVehicle()) return false;
        if (source.is(ModDamageTypes.DIGESTED)) return false;   // died in a goop block: a farm, and it stays one
        return goopVersion(dead.getType()) != null && groundAllows(dead);
    }

    private record Pending(ResourceKey<Level> dim, EntityType<? extends Mob> type, Vec3 at, float yaw, long when) {}

    private static final List<Pending> PENDING = new ArrayList<>();

    /** Lowest priority, so a death that insurance or a perk cancels never raises anything. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !couldRise(dead, event.getSource()) || !awake(level)) return;
        if (crowded(level, dead.position()) || dead.getRandom().nextFloat() >= RISE_CHANCE) return;
        synchronized (PENDING) {
            PENDING.add(new Pending(level.dimension(), goopVersion(dead.getType()), dead.position(), dead.getYRot(), level.getGameTime() + RISE_DELAY));
        }
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (PENDING.isEmpty()) return;
        MinecraftServer server = event.getServer();
        synchronized (PENDING) {
            for (Iterator<Pending> it = PENDING.iterator(); it.hasNext(); ) {
                Pending p = it.next();
                ServerLevel level = server.getLevel(p.dim());
                if (level == null) {
                    it.remove();
                    continue;
                }
                if (level.getGameTime() < p.when()) continue;
                it.remove();
                if (level.isLoaded(BlockPos.containing(p.at()))) rise(level, p.type(), p.at(), p.yaw());
            }
        }
    }

    /** A goopified mob getting up at {@code at}. Returns it, or null if it couldn't be made. */
    @Nullable
    public static Mob rise(ServerLevel level, EntityType<? extends Mob> type, Vec3 at, float yaw) {
        Mob risen = type.create(level);
        if (risen == null) return null;
        risen.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        risen.setYHeadRot(yaw);
        if (risen instanceof GoopifiedMob g) g.goopEquip();
        level.addFreshEntity(risen);
        level.sendParticles(ParticleTypes.WHITE_ASH, at.x, at.y + 0.6, at.z, 40, 0.4, 0.6, 0.4, 0.02);
        level.playSound(null, risen.blockPosition(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 0.9F, 0.6F);
        level.playSound(null, risen.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 0.9F, 0.5F);
        return risen;
    }

    /** One of Herobrine's: tagged, set on {@code target}, kept until the fight ends. */
    @Nullable
    public static Mob summon(ServerLevel level, EntityType<? extends Mob> type, double x, double y, double z, @Nullable Player target) {
        Mob m = type.create(level);
        if (m == null) return null;
        m.moveTo(x, y, z, level.getRandom().nextFloat() * 360F, 0);
        m.addTag(SUMMON_TAG);
        if (m instanceof GoopifiedMob g) g.goopEquip();
        m.setPersistenceRequired();
        level.addFreshEntity(m);
        if (target != null) m.setTarget(target);
        return m;
    }

    /** What Herobrine raises: zombies, skeletons and spiders at first; creepers and endermen join in the second phase. */
    public static EntityType<? extends Mob> pickForFight(RandomSource random, boolean phaseTwo) {
        List<EntityType<? extends Mob>> pool = phaseTwo
                ? List.of(ModEntities.GOOPIFIED_ZOMBIE.get(), ModEntities.GOOPIFIED_SKELETON.get(), ModEntities.GOOPIFIED_SPIDER.get(),
                        ModEntities.GOOPIFIED_CREEPER.get(), ModEntities.GOOPIFIED_ENDERMAN.get(), ModEntities.GOOPIFIED_SKELETON.get())
                : List.of(ModEntities.GOOPIFIED_ZOMBIE.get(), ModEntities.GOOPIFIED_ZOMBIE.get(), ModEntities.GOOPIFIED_SKELETON.get(),
                        ModEntities.GOOPIFIED_SPIDER.get());
        return pool.get(random.nextInt(pool.size()));
    }

    // ---------------------------------------------------------------- what they leave

    /** Herobrine's leave nothing behind (no farming the final fight). */
    @SubscribeEvent
    static void onDrops(LivingDropsEvent event) {
        if (is(event.getEntity()) && summoned(event.getEntity())) event.setCanceled(true);
    }

    @SubscribeEvent
    static void onExperience(LivingExperienceDropEvent event) {
        if (is(event.getEntity()) && summoned(event.getEntity())) event.setDroppedExperience(0);
    }

    /**
     * A goopified creeper's blast: it hurts whoever it was after, but spares every block, other goop, villagers, company
     * staff and pets, and it seeds a little goop grass on the plain grass around it (only where the goop may already reach).
     */
    @SubscribeEvent
    static void onDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getExplosion().getDirectSourceEntity() instanceof GoopifiedCreeperEntity creeper)) return;
        event.getAffectedBlocks().clear();
        event.getAffectedEntities().removeIf(Goopified::sparedByBlast);
        if (event.getLevel() instanceof ServerLevel level) {
            for (int i = 0; i < 4; i++) TakeoverService.graze(level, creeper.getOnPos(), creeper.getRandom());
        }
    }

    static boolean sparedByBlast(Entity e) {
        return is(e) || e instanceof AbstractVillager || e instanceof com.middlemanagement.npc.GuardEntity
                || e instanceof com.middlemanagement.npc.EmployeeEntity
                || (e instanceof OwnableEntity owned && owned.getOwnerUUID() != null);
    }
}
