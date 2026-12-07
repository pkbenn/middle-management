package com.middlemanagement.goopified;

import com.middlemanagement.wildlife.Assimilated;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreakDoorGoal;
import net.minecraft.world.entity.ai.goal.RemoveBlockGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/**
 * A zombie (or husk) the goop got back up, and the shambling white figures Herobrine raises. No daylight burn, no
 * drowning into something else, no picking things up, no breaking doors or trampling eggs, no reinforcements.
 * See {@link Goopified}.
 */
public class GoopifiedZombieEntity extends Zombie implements GoopifiedMob {
    private final Goopified.Anger anger = new Goopified.Anger();

    public GoopifiedZombieEntity(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 4.0)
                .add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
    }

    @Override
    public Goopified.Anger anger() {
        return anger;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        Goopified.removeGoals(goalSelector, g -> g instanceof RemoveBlockGoal || g instanceof BreakDoorGoal);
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

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }

    /** Never gets the door-breaking goal, whatever the difficulty. */
    public boolean supportsBreakDoorGoal() {
        return false;
    }

    @Override
    protected void randomizeReinforcementsChance() {
        // none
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
