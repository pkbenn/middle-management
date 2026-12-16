package com.middlemanagement.desert;

import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Thumper: a stake you drive into desert sand. It pounds the ground once a second. After {@link
 * ThumperBlockEntity#CALL_TICKS} in a desert or badlands with no Elder Worm about, one comes. During the fight a running
 * Thumper draws the worm to it: it eats the Thumper and is stunned with its head out of the sand.
 */
public class ThumperBlock extends Block implements EntityBlock {
    private static final VoxelShape SHAPE = Block.box(4, 0, 4, 12, 16, 12);

    public ThumperBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ThumperBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModBlockEntities.THUMPER.get()) return null;
        return (l, p, s, be) -> ((ThumperBlockEntity) be).serverTick();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable net.minecraft.world.entity.LivingEntity placer, net.minecraft.world.item.ItemStack stack) {
        // Say so at once, rather than let someone wait thirty seconds for a worm that can't come.
        if (level instanceof ServerLevel server && placer instanceof net.minecraft.world.entity.player.Player p && !ThumperBlockEntity.desert(server, pos)) {
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("middlemanagement.thumper.no_desert")
                    .withStyle(net.minecraft.ChatFormatting.GOLD), true);
        }
    }

    /** The Elder Worm sheds Sandbiters where it dives (phase 2 and up), at most 8 around. */
    static void shedSandbiters(ServerLevel level, BlockPos at, int count) {
        if (level.getEntitiesOfClass(SandbiterEntity.class, new net.minecraft.world.phys.AABB(at).inflate(48)).size() >= 8) return;
        SandbiterEntity.bury(level, at, count, 6);
    }
}
