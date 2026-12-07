package com.middlemanagement.goopified;

import com.middlemanagement.wildlife.Assimilated;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FleeSunGoal;
import net.minecraft.world.entity.ai.goal.RestrictSunGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** A skeleton (or stray) the goop got back up. Doesn't burn or hide from the sun, never freezes into a stray. See {@link Goopified}. */
public class GoopifiedSkeletonEntity extends Skeleton implements GoopifiedMob {
    private final Goopified.Anger anger = new Goopified.Anger();

    public GoopifiedSkeletonEntity(EntityType<? extends Skeleton> type, Level level) {
        super(type, level);
        xpReward = 3;
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return AbstractSkeleton.createAttributes().add(Attributes.MAX_HEALTH, 24.0);
    }

    @Override
    public Goopified.Anger anger() {
        return anger;
    }

    @Override
    public void goopEquip() {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        setDropChance(EquipmentSlot.MAINHAND, 0.0F);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        Goopified.removeGoals(goalSelector, g -> g instanceof RestrictSunGoal || g instanceof FleeSunGoal);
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

    /** The goop keeps the sun off. */
    public boolean isSunBurnTick() {
        return false;
    }

    /** Powder snow doesn't turn it into a stray. */
    public boolean isFreezeConverting() {
        return false;
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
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
