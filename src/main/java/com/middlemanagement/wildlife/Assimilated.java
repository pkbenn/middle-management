package com.middlemanagement.wildlife;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.OfficeConfig;
import com.middlemanagement.ending.TakeoverData;
import com.middlemanagement.ending.TakeoverService;
import com.middlemanagement.registry.ModDamageTypes;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.Animal;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * Goop animals: a cow, pig, sheep or chicken the goop got hold of and kept. They look like the animal under a white goop
 * coat, can't breed, can't be milked, sheared or ridden, ignore everyone, and graze: now and then they turn a patch of
 * plain grass next to existing goop grass into goop grass, never past where the goop is allowed to reach yet. Their
 * deaths don't feed the lawn, and the lawn doesn't bite them.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class Assimilated {
    private Assimilated() {}

    /** One in this many ticks a grazing goop animal standing on goop grass turns a bit of grass: about every 30 s. */
    public static final int GRAZE_ODDS = 600;
    /** Half of the farm animals that die on goop grass get back up. */
    public static final float RISE_CHANCE = 0.5F;

    /** Marks the four goop animals, so other systems can leave them out without listing them. */
    public interface GoopAnimal {}

    public static boolean is(@Nullable Entity e) {
        return e instanceof GoopAnimal || e instanceof GoopDrifterEntity;
    }

    /** The goop animal a vanilla farm animal turns into, or null if it isn't one the goop keeps. */
    @Nullable
    public static EntityType<? extends Animal> goopVersion(EntityType<?> type) {
        if (type == EntityType.COW) return ModEntities.GOOP_COW.get();
        if (type == EntityType.PIG) return ModEntities.GOOP_PIG.get();
        if (type == EntityType.SHEEP) return ModEntities.GOOP_SHEEP.get();
        if (type == EntityType.CHICKEN) return ModEntities.GOOP_CHICKEN.get();
        return null;
    }

    /** Takes out the goals that make a farm animal a farm animal: breeding, following food, parents, panicking, eating grass. */
    public static void stripFarmGoals(GoalSelector goals) {
        List<Goal> drop = goals.getAvailableGoals().stream().map(WrappedGoal::getGoal)
                .filter(g -> g instanceof BreedGoal || g instanceof TemptGoal || g instanceof FollowParentGoal
                        || g instanceof PanicGoal || g instanceof EatBlockGoal)
                .toList();
        drop.forEach(goals::removeGoal);
    }

    /** Whether the goop is far enough along for animals to rise and goop animals to graze. */
    public static boolean awake(ServerLevel level) {
        if (!OfficeConfig.wildlife()) return false;
        TakeoverData data = TakeoverData.get(level.getServer());
        return !data.reverting && !data.stalemate && TakeoverService.stage(data) >= TakeoverService.EXPANSION;
    }

    /** Lowest priority, so a death insurance or a perk cancels never raises anything. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled()) return;
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel level) || !event.getSource().is(ModDamageTypes.ABSORBED)) return;
        if (dead.isBaby() || goopVersion(dead.getType()) == null || !awake(level)) return;
        if (dead.getRandom().nextFloat() >= RISE_CHANCE) return;
        rise(level, dead);
    }

    /** The goop version of {@code dead}, standing where it fell. Returns it, or null if there's no goop version. */
    @Nullable
    public static Animal rise(ServerLevel level, LivingEntity dead) {
        EntityType<? extends Animal> type = goopVersion(dead.getType());
        if (type == null) return null;
        Animal risen = type.create(level);
        if (risen == null) return null;
        risen.moveTo(dead.getX(), dead.getY(), dead.getZ(), dead.getYRot(), 0.0F);
        risen.setYHeadRot(dead.getYHeadRot());
        level.addFreshEntity(risen);
        level.sendParticles(ParticleTypes.WHITE_ASH, risen.getX(), risen.getY() + 0.5, risen.getZ(), 30, 0.4, 0.4, 0.4, 0.02);
        level.playSound(null, risen.blockPosition(), SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.NEUTRAL, 0.8F, 0.6F);
        level.playSound(null, risen.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.NEUTRAL, 0.8F, 0.5F);
        return risen;
    }

    /** A herd of two or three goop animals of one kind standing around {@code feet}, which must be on goop grass. */
    public static int spawnHerd(ServerLevel level, BlockPos feet, RandomSource random) {
        List<EntityType<? extends Animal>> kinds = List.of(ModEntities.GOOP_COW.get(), ModEntities.GOOP_PIG.get(),
                ModEntities.GOOP_SHEEP.get(), ModEntities.GOOP_CHICKEN.get());
        EntityType<? extends Animal> kind = kinds.get(random.nextInt(kinds.size()));
        int want = 2 + random.nextInt(2), made = 0;
        for (int i = 0; i < want * 3 && made < want; i++) {
            BlockPos at = feet.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
            for (int dy = 1; dy >= -1; dy--) {
                BlockPos f = at.above(dy);
                if (!level.getBlockState(f.below()).is(com.middlemanagement.registry.ModBlocks.GOOP_GRASS.get())) continue;
                Animal a = kind.create(level);
                if (a == null) break;
                a.moveTo(f.getX() + 0.5, f.getY(), f.getZ() + 0.5, random.nextFloat() * 360F, 0);
                if (!level.noCollision(a) || level.containsAnyLiquid(a.getBoundingBox())) {
                    a.discard();
                    continue;
                }
                level.addFreshEntity(a);
                made++;
                break;
            }
        }
        return made;
    }

    /** Grazing: standing on goop grass, now and then turn a bit of plain ground next to it (see {@link TakeoverService#graze}). */
    public static final class GrazeGoal extends Goal {
        private final Mob mob;

        public GrazeGoal(Mob mob) {
            this.mob = mob;
            setFlags(EnumSet.noneOf(Flag.class));
        }

        @Override
        public boolean canUse() {
            return mob.getRandom().nextInt(GRAZE_ODDS) == 0 && mob.level() instanceof ServerLevel;
        }

        @Override
        public boolean canContinueToUse() {
            return false;
        }

        @Override
        public void start() {
            if (!(mob.level() instanceof ServerLevel level) || !TakeoverService.onGoopGrass(mob) || !awake(level)) return;
            if (TakeoverService.graze(level, mob.getOnPos(), mob.getRandom())) {
                mob.playSound(SoundEvents.GRASS_BREAK, 0.6F, 0.6F);
                if (mob instanceof GoopSheepEntity) level.broadcastEntityEvent(mob, (byte) 10);   // head down, like a sheep eating
            }
        }
    }
}
