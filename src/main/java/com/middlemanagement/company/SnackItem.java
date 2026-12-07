package com.middlemanagement.company;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Break-room food. Drinks use the drinking animation; Decaf also clears every effect, like milk. */
public class SnackItem extends Item {
    private final boolean drink;
    private final boolean clearsEffects;

    public SnackItem(Properties properties, boolean drink, boolean clearsEffects) {
        super(properties);
        this.drink = drink;
        this.clearsEffects = clearsEffects;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return drink ? UseAnim.DRINK : UseAnim.EAT;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (clearsEffects && !level.isClientSide()) entity.removeAllEffects();
        return super.finishUsingItem(stack, level, entity);
    }
}
