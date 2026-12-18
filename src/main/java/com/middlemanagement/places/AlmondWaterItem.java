package com.middlemanagement.places;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/**
 * Almond Water: what you find to drink in the Overtime, in bottles nobody remembers filling. A little food, and it
 * steadies you: it clears nausea and darkness. (After the drink of the same name in the Backrooms stories.)
 */
public class AlmondWaterItem extends Item {
    public AlmondWaterItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (!level.isClientSide()) {
            entity.removeEffect(MobEffects.CONFUSION);
            entity.removeEffect(MobEffects.DARKNESS);
            entity.removeEffect(MobEffects.BLINDNESS);
        }
        ItemStack rest = super.finishUsingItem(stack, level, entity);   // eats it: food, and shrinks the stack
        if (entity instanceof Player player && player.getAbilities().instabuild) return rest;
        if (rest.isEmpty()) return new ItemStack(Items.GLASS_BOTTLE);
        if (entity instanceof ServerPlayer player && !player.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) {
            player.drop(new ItemStack(Items.GLASS_BOTTLE), false);
        }
        return rest;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public SoundEvent getDrinkingSound() {
        return SoundEvents.GENERIC_DRINK;
    }

    @Override
    public SoundEvent getEatingSound() {
        return SoundEvents.GENERIC_DRINK;
    }
}
