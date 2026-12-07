package com.middlemanagement.machine;

import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.Net;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModBlockEntities;
import com.middlemanagement.terminal.TerminalBlock;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Synthesizer: Company Goop + power in, raw resources out. What it can make depends on your level. */
public class SynthesizerBlock extends TerminalBlock implements EntityBlock {
    public static final MapCodec<SynthesizerBlock> CODEC = simpleCodec(SynthesizerBlock::new);

    public SynthesizerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SynthesizerBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.SYNTHESIZER.get()) return null;
        return (l, p, s, be) -> ((SynthesizerBlockEntity) be).serverTick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            if (CareerService.get(sp).level >= SynthesisService.FIRST_TIER || sp.isCreative()) {
                CareerService.sync(sp);
                Net.send(sp, new OpenScreenPayload(OpenScreenPayload.SYNTH, pos));
            } else {
                sp.displayClientMessage(Component.translatable("middlemanagement.machine.locked", SynthesisService.FIRST_TIER)
                        .withStyle(ChatFormatting.RED), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
