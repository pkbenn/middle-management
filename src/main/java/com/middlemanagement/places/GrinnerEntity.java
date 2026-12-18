package com.middlemanagement.places;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * A Grinner: a wide white smile and two eyes in a dark room, and nothing else you can see. It only lives where the
 * lights are out. It goes for anyone standing in the dark, and light undoes it: stand in a lit spot, or light the room,
 * and it's gone. (After the Smilers of the Backrooms stories.)
 */
public class GrinnerEntity extends Monster {
    /** Light it can stand (the brighter of block and sky light); any brighter and it comes apart. */
    public static final int DARK = 6;

    public GrinnerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 8;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.ATTACK_DAMAGE, 7.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    /** Whether {@code e} is standing somewhere dark enough for a Grinner. */
    public static boolean inTheDark(LivingEntity e) {
        return e.level().getMaxLocalRawBrightness(e.blockPosition()) <= DARK;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.4, false));
        goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, false, false, GrinnerEntity::inTheDark));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel level && tickCount % 5 == 0 && !isNoAi()) {   // a posed one (screenshots) stays put
            if (!inTheDark(this)) {
                vanish(level);
                return;
            }
            if (getTarget() != null && !inTheDark(getTarget())) setTarget(null);   // you stepped into the light
        }
    }

    void vanish(ServerLevel level) {
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 1.5, getZ(), 12, 0.2, 0.2, 0.2, 0.01);
        level.playSound(null, blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.6F, 1.6F);
        discard();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PHANTOM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.FIRE_EXTINGUISH;
    }

    @Override
    public float getVoicePitch() {
        return 0.6F;
    }

    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
    }
}
