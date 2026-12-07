package com.middlemanagement.machine;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.keycard.KeycardService;
import com.middlemanagement.worldgen.TowerData;
import com.middlemanagement.worldgen.TowerLayout;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Desk Pad: the lobby one takes you straight to your chair, the one on each upper floor brings you back down to the
 * lobby. Needs your keycard (it skips the security door), works only inside your own tower, no cooldown.
 */
public class DeskPadBlock extends Block {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 3, 16);

    public DeskPadBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) use(sp, pos);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void use(ServerPlayer player, BlockPos pad) {
        CareerData data = CareerService.get(player);
        if (KeycardService.clearance(player) <= 0) {
            player.displayClientMessage(Component.translatable("middlemanagement.keycard.required", 1).withStyle(ChatFormatting.RED), true);
            return;
        }
        ServerLevel level = player.serverLevel();
        TowerData.Tower tower = TowerData.get(level).containing(pad);
        if (tower == null || data.desk == null || !tower.origin.equals(data.tower) || !level.dimension().equals(data.towerDim)) {
            player.displayClientMessage(Component.translatable("middlemanagement.desk_pad.elsewhere").withStyle(ChatFormatting.GRAY), true);
            return;
        }
        BlockPos lobbyPad = tower.origin.offset(TowerLayout.DESK_PAD);
        double x, y, z;
        float yaw;
        if (pad.equals(lobbyPad)) {
            BlockPos chair = TowerLayout.chairFor(data.desk);
            x = chair.getX() + 0.5;
            y = chair.getY() + 0.5;
            z = chair.getZ() + 0.5;
            yaw = 180F; // facing the screen
        } else {
            x = lobbyPad.getX() + 0.5;
            y = lobbyPad.getY() + 0.25;
            z = lobbyPad.getZ() + 0.5;
            yaw = player.getYRot();
        }
        level.playSound(null, pad, com.middlemanagement.registry.ModSounds.TRANSIT_WHOOSH.get(), SoundSource.PLAYERS, 0.5F, 1.15F);
        player.teleportTo(level, x, y, z, yaw, player.getXRot());
        level.playSound(null, BlockPos.containing(x, y, z), com.middlemanagement.registry.ModSounds.TRANSIT_WHOOSH.get(), SoundSource.PLAYERS, 0.5F, 1.15F);
    }
}
