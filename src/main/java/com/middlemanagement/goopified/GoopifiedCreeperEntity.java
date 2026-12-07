package com.middlemanagement.goopified;

import com.middlemanagement.wildlife.Assimilated;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;

/**
 * A creeper the goop got back up. It still swells and bursts at whoever it's after, but the burst is goop: it spares
 * every block and seeds a little goop grass instead (see {@link Goopified#onDetonate}). Leaves players alone until hit,
 * like the rest. See {@link Goopified}.
 */
public class GoopifiedCreeperEntity extends Creeper implements GoopifiedMob {
    private final Goopified.Anger anger = new Goopified.Anger();

    public GoopifiedCreeperEntity(EntityType<? extends Creeper> type, Level level) {
        super(type, level);
        xpReward = 3;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Creeper.createAttributes().add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    public Goopified.Anger anger() {
        return anger;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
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
