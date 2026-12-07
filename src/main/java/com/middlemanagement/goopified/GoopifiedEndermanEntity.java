package com.middlemanagement.goopified;

import com.middlemanagement.wildlife.Assimilated;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * An enderman the goop got back up. Looking at it is fine now, and it never picks up or puts down a block; it does
 * still blink away when hurt. See {@link Goopified}.
 */
public class GoopifiedEndermanEntity extends EnderMan implements GoopifiedMob {
    private final Goopified.Anger anger = new Goopified.Anger();

    public GoopifiedEndermanEntity(EntityType<? extends EnderMan> type, Level level) {
        super(type, level);
        xpReward = 4;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return EnderMan.createAttributes();
    }

    @Override
    public Goopified.Anger anger() {
        return anger;
    }

    /** An enderman's goals without the staring contest and the block carrying. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, false));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 1.0, 0.0F));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        goalSelector.addGoal(9, new Assimilated.GrazeGoal(this));
        Goopified.targetGoals(this, targetSelector);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        Goopified.dropStaleTarget(this);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        if (hit) Goopified.onHurt(this, source);
        return hit;
    }

    /** Like any monster it leaves on Peaceful, unless it's a display piece: no AI and set to persist. */
    @Override
    public void checkDespawn() {
        if (isNoAi() && isPersistenceRequired()) return;
        super.checkDespawn();
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.7F;
    }
}
