package com.middlemanagement.goopified;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Goopified mobs (round 19, the person's design). Round 19b: a monster that stands on goop grass for about 16 seconds,
 * once the goop is spreading, turns goopified on the spot (see {@link Exposure}): the same monster under a coat of white
 * goop, and the lawn grows where it turned. Like the goop animals and living goop, it leaves players alone until one
 * hits it (then it and every goopified mob within 16 blocks go after that player for 30 seconds), and it never breaks,
 * takes or blows up a block. Goop BLOCKS never turn anything, so a goop block mob farm stays a farm. Herobrine also
 * raises goopified mobs in the final fight; those are tagged {@link #SUMMON_TAG}, go straight for the fighters and drop
 * nothing.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Goopified {
    private Goopified() {}

    /** Herobrine's own: they attack players on sight, drop nothing and go back into him in the second phase. */
    public static final String SUMMON_TAG = "middlemanagement_herobrines_goopified";
    /** No more turn near a spot with this many goopified already within {@link #CROWD_RADIUS} blocks. */
    public static final int CROWD = 8, CROWD_RADIUS = 32;
    /** Hitting one angers every goopified mob this close, for this long. */
    public static final double ALERT_RADIUS = 16;
    public static final int ANGER_TICKS = 600;

    public static boolean is(@Nullable Entity e) {
        return e instanceof GoopifiedMob;
    }

    /**
     * The plain mob a goopified one counts as for tasks, field tests and goals (a goopified zombie is still a zombie on
     * the paperwork; person, 2026-12-17). Anything else counts as itself.
     */
    public static net.minecraft.world.entity.EntityType<?> countsAs(Entity e) {
        if (e instanceof GoopifiedZombieEntity) return net.minecraft.world.entity.EntityType.ZOMBIE;
        if (e instanceof GoopifiedSkeletonEntity) return net.minecraft.world.entity.EntityType.SKELETON;
        if (e instanceof GoopifiedSpiderEntity) return net.minecraft.world.entity.EntityType.SPIDER;
        if (e instanceof GoopifiedCreeperEntity) return net.minecraft.world.entity.EntityType.CREEPER;
        if (e instanceof GoopifiedEndermanEntity) return net.minecraft.world.entity.EntityType.ENDERMAN;
        return e.getType();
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
        return summoned(mob) || mob.getTags().contains(com.middlemanagement.places.PlacesLife.HOME_TAG)
                || (mob instanceof GoopifiedMob g && g.anger().at(mob, player));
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

    // ---------------------------------------------------------------- turning

    /** Whether the goop is far enough along for monsters to turn. */
    public static boolean awake(ServerLevel level) {
        if (!OfficeConfig.goopifiedMobs()) return false;
        TakeoverData data = TakeoverData.get(level.getServer());
        return !data.reverting && !data.stalemate && TakeoverService.stage(data) >= TakeoverService.EXPANSION;
    }

    public static boolean crowded(ServerLevel level, Vec3 at) {
        return level.getEntitiesOfClass(Mob.class, new AABB(at, at).inflate(CROWD_RADIUS),
                e -> e instanceof GoopifiedMob && !summoned(e)).size() >= CROWD;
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
