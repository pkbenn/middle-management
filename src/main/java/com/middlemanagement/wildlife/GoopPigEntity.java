package com.middlemanagement.wildlife;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A pig under a goop coat. Nobody is riding this one. See {@link Assimilated}. */
public class GoopPigEntity extends Pig implements Assimilated.GoopAnimal {
    public GoopPigEntity(EntityType<? extends GoopPigEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Pig.createAttributes().add(Attributes.MOVEMENT_SPEED, 0.18);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        Assimilated.stripFarmGoals(goalSelector);
        goalSelector.addGoal(5, new Assimilated.GrazeGoal(this));
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canFallInLove() {
        return false;
    }

    @Nullable
    @Override
    public Pig getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    /** Nothing to milk, shear, saddle or feed: it just looks at you. */
    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return true;
    }

    /** Lower and slower than the animal it was. */
    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.6F;
    }

    @Override
    public void thunderHit(ServerLevel level, net.minecraft.world.entity.LightningBolt lightning) {
        // stays goop: no zombified piglins from a goop pig
    }
}
