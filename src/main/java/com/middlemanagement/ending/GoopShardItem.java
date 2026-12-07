package com.middlemanagement.ending;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Goop Shard: what's left in your hand when Herobrine is sent home. One per fighter per defeat. Dropped, it can't be
 * destroyed: fire, lava, explosions and cactus don't touch it, it never despawns, and it floats back up out of the void.
 * Three of them build a Goop Portal.
 */
public class GoopShardItem extends Item {
    public GoopShardItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide()) {
            if (!entity.isInvulnerable()) {
                entity.setInvulnerable(true);
                entity.setUnlimitedLifetime();
            }
            if (entity.getY() < entity.level().getMinBuildHeight() + 1) {
                entity.setDeltaMovement(0, 0, 0);
                entity.setPos(entity.getX(), entity.level().getMinBuildHeight() + 1, entity.getZ());
                entity.setNoGravity(true);
            }
        }
        return false;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.middlemanagement.goop_shard.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.middlemanagement.goop_shard.tooltip2").withStyle(ChatFormatting.DARK_AQUA));
    }
}
