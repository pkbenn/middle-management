package com.middlemanagement.places;

import com.middlemanagement.goopified.GoopifiedZombieEntity;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Last Shareholder: what's left of a Home Office executive, goop through and through, still guarding a branch
 * vault at Home. Three moves on top of a heavy swing:
 * <ul>
 * <li><b>Margin Call</b>: drags a distant target to him and slows them.</li>
 * <li><b>Dividend</b>: two goopified staff rise round him (never more than six about).</li>
 * <li><b>Liquidation</b> (below half health): a slam that throws back everyone close.</li>
 * </ul>
 */
public class LastShareholderEntity extends Monster {
    public static final float HEALTH = 400F;
    static final int MARGIN_CALL = 100, DIVIDEND = 200, LIQUIDATION = 120;
    private final ServerBossEvent bar = new ServerBossEvent(getDisplayName(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);

    public LastShareholderEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 120;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, HEALTH)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.SCALE, 1.35);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.2, true));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 16.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, p -> !((Player) p).isCreative()));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bar.setProgress(getHealth() / getMaxHealth());
        LivingEntity target = getTarget();
        if (target == null || !(level() instanceof ServerLevel level)) return;
        if (tickCount % MARGIN_CALL == 0 && distanceToSqr(target) > 36) marginCall(level, target);
        if (tickCount % DIVIDEND == 0) dividend(level);
        if (tickCount % LIQUIDATION == 0 && getHealth() < getMaxHealth() / 2) liquidation(level);
    }

    void marginCall(ServerLevel level, LivingEntity target) {
        Vec3 pull = position().subtract(target.position()).normalize().scale(1.6).add(0, 0.35, 0);
        target.setDeltaMovement(pull);
        target.hurtMarked = true;
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1));
        level.playSound(null, blockPosition(), SoundEvents.EVOKER_CAST_SPELL, getSoundSource(), 1.2F, 0.6F);
        level.sendParticles(ParticleTypes.WHITE_ASH, target.getX(), target.getY() + 1, target.getZ(), 30, 0.4, 0.6, 0.4, 0.02);
    }

    void dividend(ServerLevel level) {
        if (level.getEntitiesOfClass(GoopifiedZombieEntity.class, getBoundingBox().inflate(16)).size() >= 6) return;
        for (int i = 0; i < 2; i++) {
            GoopifiedZombieEntity z = ModEntities.GOOPIFIED_ZOMBIE.get().create(level);
            if (z == null) continue;
            z.moveTo(getX() + random.nextInt(5) - 2, getY(), getZ() + random.nextInt(5) - 2, random.nextFloat() * 360, 0);
            z.addTag(PlacesLife.HOME_TAG);
            level.addFreshEntity(z);
            level.sendParticles(ParticleTypes.CLOUD, z.getX(), z.getY() + 1, z.getZ(), 10, 0.3, 0.5, 0.3, 0.02);
        }
        level.playSound(null, blockPosition(), SoundEvents.EVOKER_PREPARE_SUMMON, getSoundSource(), 1.0F, 0.7F);
    }

    void liquidation(ServerLevel level) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(5), e -> e != this && !(e instanceof GoopifiedZombieEntity))) {
            e.hurt(damageSources().mobAttack(this), 10.0F);
            Vec3 push = e.position().subtract(position()).normalize().scale(1.4).add(0, 0.5, 0);
            e.setDeltaMovement(push);
            e.hurtMarked = true;
        }
        level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 1.0F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 6, 2.0, 0.3, 2.0, 0.0);
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        bar.setName(getDisplayName());
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.ZOMBIE_VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(net.minecraft.world.damagesource.DamageSource source) {
        return SoundEvents.ZOMBIE_VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.ZOMBIE_VILLAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.55F;
    }
}
