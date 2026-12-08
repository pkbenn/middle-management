package com.middlemanagement.ending;

import com.middlemanagement.registry.ModItems;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;

/**
 * Living goop (round 15): the goop on the lawn getting up and moving about. A slime in every way that matters (it hops,
 * it splits when killed, the small ones are harmless) except whom it goes after. Round 17: it wants people alive, so
 * it leaves every player alone until one hits it; then that goop and any within 16 blocks go after that player for
 * 30 seconds. It hunts monsters that are hostile by default (see {@link TakeoverService#hostileByDefault}; round 19b:
 * no longer passive or neutral animals) and never touches villagers, staff or pets. Spawned on goop grass by {@link LivingGoopSpawner}.
 */
public class LivingGoopEntity extends Slime {
    public static final int ANGER_TICKS = 600;
    public static final double ALERT_RADIUS = 16;
    @org.jetbrains.annotations.Nullable
    private java.util.UUID angryAt;
    private long angryUntil;

    public LivingGoopEntity(EntityType<? extends LivingGoopEntity> type, Level level) {
        super(type, level);
    }

    /** Whether this goop is after {@code player}: only for a while after they (or someone they're with) hit it. */
    public boolean angryAt(Player player) {
        return angryAt != null && angryAt.equals(player.getUUID()) && level().getGameTime() < angryUntil
                && !player.isCreative() && !player.isSpectator();
    }

    public void provoke(Player player) {
        angryAt = player.getUUID();
        angryUntil = level().getGameTime() + ANGER_TICKS;
        setTarget(player);
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide() && source.getEntity() instanceof Player player && !player.isCreative() && !player.isSpectator()) {
            for (LivingGoopEntity goop : level().getEntitiesOfClass(LivingGoopEntity.class, getBoundingBox().inflate(ALERT_RADIUS))) {
                goop.provoke(player);
            }
        }
        return hit;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // A slime goes after every player and iron golem; living goop after whoever hit it, and after prey.
        for (WrappedGoal goal : new ArrayList<>(targetSelector.getAvailableGoals())) targetSelector.removeGoal(goal.getGoal());
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                p -> p instanceof Player player && angryAt(player) && Math.abs(p.getY() - getY()) <= 4.0));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.Mob.class, 10, true, false,
                e -> hunts(e) && Math.abs(e.getY() - getY()) <= 4.0));
    }

    /** What it goes after: monsters that are hostile by default, nothing passive or neutral, nothing anyone owns. */
    public static boolean hunts(net.minecraft.world.entity.LivingEntity e) {
        return TakeoverService.isPrey(e) && TakeoverService.hostileByDefault(e);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (getTarget() instanceof Player player && !angryAt(player)) setTarget(null);   // the 30 seconds are up
    }

    /** A slime hurts whoever bumps into it; the goop only hurts a player it's angry at. */
    @Override
    public void playerTouch(Player player) {
        if (angryAt(player)) super.playerTouch(player);
    }

    /** And it hurts the prey it's hunting when it lands on them. */
    @Override
    public void push(net.minecraft.world.entity.Entity entity) {
        super.push(entity);
        if (entity instanceof net.minecraft.world.entity.LivingEntity living && living == getTarget() && !(living instanceof Player)
                && hunts(living) && isDealsDamage()) {
            dealDamage(living);
        }
    }

    /** Like any slime it leaves on Peaceful, unless it's a display piece: no AI and set to persist. */
    @Override
    public void checkDespawn() {
        if (isNoAi() && isPersistenceRequired()) return;
        super.checkDespawn();
    }

    @Override
    protected ParticleOptions getParticleType() {
        return new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(ModItems.GOOP_BLOB.get()));
    }
}
