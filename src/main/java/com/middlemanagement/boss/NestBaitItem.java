package com.middlemanagement.boss;

import com.middlemanagement.wildlife.GoopNestBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;

/** Nest Bait: use it on the ground at night, at least 64 blocks from another Queen, and a Nest Queen rises there. */
public class NestBaitItem extends Item {
    public NestBaitItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        if (!(ctx.getLevel() instanceof ServerLevel level) || ctx.getPlayer() == null) return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide());
        if (!GoopNestBlock.night(level)) {
            ctx.getPlayer().displayClientMessage(Component.translatable("middlemanagement.nest_bait.day"), true);
            return InteractionResult.FAIL;
        }
        if (!level.getEntitiesOfClass(NestQueenEntity.class, ctx.getPlayer().getBoundingBox().inflate(64)).isEmpty()) {
            ctx.getPlayer().displayClientMessage(Component.translatable("middlemanagement.nest_bait.busy"), true);
            return InteractionResult.FAIL;
        }
        NestQueenEntity.summon(level, ctx.getClickedPos().above());
        if (!ctx.getPlayer().getAbilities().instabuild) ctx.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }
}
