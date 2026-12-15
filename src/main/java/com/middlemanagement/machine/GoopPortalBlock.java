package com.middlemanagement.machine;

import com.middlemanagement.registry.ModBlockEntities;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

import java.text.NumberFormat;
import java.util.Locale;

/** Goop Portal: endless-feeling power with a daily limit. Right-click to read today's meter. */
public class GoopPortalBlock extends BaseEntityBlock {
    public static final MapCodec<GoopPortalBlock> CODEC = simpleCodec(GoopPortalBlock::new);

    public GoopPortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GoopPortalBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.GOOP_PORTAL.get()) return null;
        return (l, p, s, be) -> ((GoopPortalBlockEntity) be).serverTick();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp && level.getBlockEntity(pos) instanceof GoopPortalBlockEntity be) {
            NumberFormat f = NumberFormat.getIntegerInstance(Locale.ROOT);
            sp.displayClientMessage((GoopPortalBlockEntity.quota() <= 0
                    ? Component.translatable("middlemanagement.goop_portal.endless", f.format(com.middlemanagement.OfficeConfig.goopPortalMaxFePerTick()))
                    : Component.translatable("middlemanagement.goop_portal.status", f.format(be.left()),
                            f.format(GoopPortalBlockEntity.quota()), be.ticksToReset() / 1200 + 1)).withStyle(ChatFormatting.AQUA), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) return;
        double x = pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 1.2;
        double y = pos.getY() + 0.5 + (random.nextDouble() - 0.5) * 1.2;
        double z = pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 1.2;
        level.addParticle(ParticleTypes.END_ROD, x, y, z, (pos.getX() + 0.5 - x) * 0.05, (pos.getY() + 0.5 - y) * 0.05, (pos.getZ() + 0.5 - z) * 0.05);
    }
}
