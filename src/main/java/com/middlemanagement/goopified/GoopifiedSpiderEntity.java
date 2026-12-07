package com.middlemanagement.goopified;

import com.middlemanagement.wildlife.Assimilated;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.level.Level;

/**
 * A spider the goop got back up. A spider gives up a fight in daylight; this one keeps going until its anger is spent.
 * See {@link Goopified}.
 */
public class GoopifiedSpiderEntity extends Spider implements GoopifiedMob {
    private final Goopified.Anger anger = new Goopified.Anger();

    public GoopifiedSpiderEntity(EntityType<? extends Spider> type, Level level) {
        super(type, level);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Spider.createAttributes().add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    public Goopified.Anger anger() {
        return anger;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        Goopified.removeGoals(goalSelector, g -> g instanceof MeleeAttackGoal);
        goalSelector.addGoal(4, new MeleeAttackGoal(this, 1.0, true));
        Goopified.targetGoals(this, targetSelector);
        goalSelector.addGoal(8, new Assimilated.GrazeGoal(this));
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
