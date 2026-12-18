package com.middlemanagement.security;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The Override Tablet: hold it on a Company Door for {@link #HACK_TICKS} to force it open. Moving away, looking off
 * the door or getting hurt breaks the hack. Every attempt rings the door's alarm and tells its installer who is at it.
 * {@link #USES} hacks per tablet. Sold in the company store from Level 8.
 */
public class OverrideTabletItem extends Item {
    public static final int USES = 16, HACK_TICKS = 200;

    public OverrideTabletItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        BlockState state = ctx.getLevel().getBlockState(ctx.getClickedPos());
        if (player == null || !(state.getBlock() instanceof CompanyDoorBlock)) return InteractionResult.PASS;
        if (ctx.getLevel() instanceof ServerLevel level) {
            BlockPos pos = ctx.getClickedPos();
            CustomData.update(DataComponents.CUSTOM_DATA, ctx.getItemInHand(), tag -> tag.putLong("hack", pos.asLong()));
            CompanyDoorBlock.alarm(level, pos, state, player);
        }
        player.startUsingItem(ctx.getHand());
        return InteractionResult.CONSUME;
    }

    private static BlockPos target(ItemStack stack) {
        return BlockPos.of(stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getLong("hack"));
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        if (!(level instanceof ServerLevel server)) return;
        BlockPos pos = target(stack);
        boolean onDoor = level.getBlockState(pos).getBlock() instanceof CompanyDoorBlock
                && user.getEyePosition().distanceToSqr(pos.getCenter()) < 36;
        if (!onDoor || user.hurtTime > 0) {
            if (user instanceof Player p) p.displayClientMessage(Component.translatable("middlemanagement.tablet.broken").withStyle(ChatFormatting.RED), true);
            user.stopUsingItem();
            return;
        }
        if (remaining % 20 == 0) {
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, 4, 0.3, 0.5, 0.3, 0.05);
            level.playSound(null, pos, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 0.6F, 0.6F + (HACK_TICKS - remaining) / (float) HACK_TICKS);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        BlockPos pos = target(stack);
        BlockState state = level.getBlockState(pos);
        if (!level.isClientSide() && state.getBlock() instanceof CompanyDoorBlock) {
            CompanyDoorBlock.open(level, pos, state);
            level.playSound(null, pos, com.middlemanagement.registry.ModSounds.KEYCARD_ACCEPT.get(), SoundSource.BLOCKS, 1.0F, 0.6F);
            stack.hurtAndBreak(1, user, EquipmentSlot.MAINHAND);
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return HACK_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }
}
