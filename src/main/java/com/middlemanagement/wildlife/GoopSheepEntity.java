package com.middlemanagement.wildlife;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** A sheep under a goop coat. The wool is gone and doesn't grow back. See {@link Assimilated}. */
public class GoopSheepEntity extends Sheep implements Assimilated.GoopAnimal {
    public GoopSheepEntity(EntityType<? extends GoopSheepEntity> type, Level level) {
        super(type, level);
        setSheared(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Sheep.createAttributes().add(Attributes.MOVEMENT_SPEED, 0.17);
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
    public Sheep getBreedOffspring(ServerLevel level, AgeableMob partner) {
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
    public void ate() {
        // grazing feeds the goop, not the wool
    }

    @Override
    public boolean readyForShearing() {
        return false;
    }
}
