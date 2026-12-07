package com.middlemanagement.company;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.outreach.TerritoryData;
import com.middlemanagement.registry.ModBlocks;
import com.middlemanagement.terminal.DeskComputerBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Branch Office Charter: builds a small 9 x 9 company office where you use it, door facing you. Inside: your own desk
 * computer (works like your tower desk), a Goop Dispenser, a Transit Pad (on your Territory Terminal list), a Filing
 * Cabinet, a Company Bookshelf and lights.
 */
public final class BranchService {
    public static final int LEVEL = 4;
    private static final int SIZE = 9;
    private static final int HEIGHT = 5;

    private BranchService() {}

    public static boolean build(ServerPlayer player, BlockPos clicked, ItemStack charter) {
        CareerData data = CareerService.get(player);
        if (!data.hired || data.level < LEVEL) {
            deny(player, Component.translatable("middlemanagement.branch.level", LEVEL));
            return false;
        }
        ServerLevel level = player.serverLevel();
        Direction front = player.getDirection().getOpposite(); // the door faces the player
        BlockPos floor0 = clicked; // the floor replaces the clicked layer
        int half = SIZE / 2;
        // Corner (min x, min z) of the footprint, centred on the clicked block.
        BlockPos min = floor0.offset(-half, 0, -half);
        int blocked = 0;
        for (int dx = 0; dx < SIZE; dx++) {
            for (int dz = 0; dz < SIZE; dz++) {
                BlockPos ground = min.offset(dx, 0, dz);
                if (!level.getBlockState(ground).isSolid()) blocked += 2;
                for (int dy = 1; dy < HEIGHT; dy++) {
                    BlockState s = level.getBlockState(ground.above(dy));
                    if (!s.canBeReplaced() && !s.is(net.minecraft.tags.BlockTags.LEAVES)) blocked++;
                }
            }
        }
        if (blocked > 24) {
            deny(player, Component.translatable("middlemanagement.branch.blocked"));
            return false;
        }
        for (int dx = 0; dx < SIZE; dx++) {
            for (int dz = 0; dz < SIZE; dz++) {
                for (int dy = 0; dy <= HEIGHT; dy++) {
                    BlockPos p = min.offset(dx, dy, dz);
                    level.setBlock(p, shell(dx, dy, dz, front), 3);
                }
            }
        }
        // Furniture, placed relative to the door side.
        BlockPos center = min.offset(half, 1, half);
        Direction back = front.getOpposite();
        Direction left = front.getCounterClockWise();
        BlockPos deskBase = center.relative(back, 2);
        BlockPos deskPos = deskBase.above();
        level.setBlock(deskBase, Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
        level.setBlock(deskBase.relative(left), Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState()
                .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP), 3);
        level.setBlock(deskBase.relative(left.getOpposite()), Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState()
                .setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP), 3);
        level.setBlock(deskPos, ModBlocks.DESK_COMPUTER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, front), 3);
        level.setBlock(deskBase.relative(front), Blocks.SPRUCE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, front), 3);
        if (level.getBlockEntity(deskPos) instanceof DeskComputerBlockEntity desk) desk.setOwner(player);
        BlockPos dispenser = center.relative(left, 3).relative(back, 2);
        level.setBlock(dispenser, ModBlocks.GOOP_DISPENSER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, left.getOpposite()), 3);
        BlockPos cabinet = center.relative(left.getOpposite(), 3).relative(back, 2);
        level.setBlock(cabinet, ModBlocks.FILING_CABINET.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, left), 3);
        BlockPos shelf = center.relative(left.getOpposite(), 3).relative(back, 1);
        level.setBlock(shelf, ModBlocks.COMPANY_BOOKSHELF.get().defaultBlockState(), 3);
        level.setBlock(center.relative(left, 3).relative(front, 2), Blocks.POTTED_FERN.defaultBlockState(), 3);
        level.setBlock(center.relative(left.getOpposite(), 3).relative(front, 2), Blocks.POTTED_AZALEA.defaultBlockState(), 3);
        BlockPos pad = center.relative(left, 2);
        level.setBlock(pad, ModBlocks.TRANSIT_PAD.get().defaultBlockState(), 3);
        // A branch pad is company property: free to leave from, and only listed for its owner.
        TerritoryData.get(player.server).addPad(new TerritoryData.Pad(player.getUUID(),
                Component.translatable("middlemanagement.branch.pad", player.getGameProfile().getName()).getString(),
                level.dimension(), pad.immutable(), true, null));

        if (!player.isCreative()) charter.shrink(1);
        data.extras.putLong("branchPos", deskPos.asLong());
        data.extras.putString("branchDim", level.dimension().location().toString());
        level.playSound(null, center, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.8F, 0.8F);
        player.displayClientMessage(Component.translatable("middlemanagement.branch.built").withStyle(ChatFormatting.GREEN), false);
        CareerService.sync(player);
        return true;
    }

    /** The building itself: floor, glass walls with white pillars, a door gap, a lit ceiling. */
    private static BlockState shell(int dx, int dy, int dz, Direction front) {
        int last = SIZE - 1;
        boolean edgeX = dx == 0 || dx == last;
        boolean edgeZ = dz == 0 || dz == last;
        if (dy == 0) return edgeX || edgeZ ? Blocks.WHITE_CONCRETE.defaultBlockState() : Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState();
        if (dy == HEIGHT) {
            if (edgeX || edgeZ) return Blocks.WHITE_CONCRETE.defaultBlockState();
            return (dx % 3 == 1 && dz % 3 == 1) ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.SMOOTH_QUARTZ.defaultBlockState();
        }
        if (!edgeX && !edgeZ) return dy == 1 && dx >= 2 && dx <= last - 2 && dz >= 2 && dz <= last - 2
                ? Blocks.LIGHT_BLUE_CARPET.defaultBlockState() : Blocks.AIR.defaultBlockState();
        if (edgeX && edgeZ) return Blocks.WHITE_CONCRETE.defaultBlockState();
        // Door gap in the middle of the front wall.
        int mid = SIZE / 2;
        boolean frontWall = switch (front) {
            case NORTH -> dz == 0;
            case SOUTH -> dz == last;
            case WEST -> dx == 0;
            default -> dx == last;
        };
        int along = front.getAxis() == Direction.Axis.Z ? dx : dz;
        if (frontWall && along == mid && dy <= 2) return Blocks.AIR.defaultBlockState();
        if (dy == HEIGHT - 1) return Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState();
        if (along % 4 == 0) return Blocks.WHITE_CONCRETE.defaultBlockState();
        return Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
    }

    private static void deny(ServerPlayer player, Component msg) {
        player.displayClientMessage(msg.copy().withStyle(ChatFormatting.RED), true);
    }
}
