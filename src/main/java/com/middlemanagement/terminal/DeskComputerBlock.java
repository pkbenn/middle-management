package com.middlemanagement.terminal;

import com.middlemanagement.network.Net;
import com.mojang.serialization.MapCodec;
import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.worldgen.TowerService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/** An employee's desk computer. Remembers its owner in a block entity. */
public class DeskComputerBlock extends TerminalBlock implements EntityBlock {
    /** A quiet fan-and-fluorescent hum now and then, so a floor of desks sounds like an office. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (random.nextInt(20) == 0) {
            level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, com.middlemanagement.registry.ModSounds.OFFICE_HUM.get(),
                    net.minecraft.sounds.SoundSource.AMBIENT, 0.15F, 0.9F + random.nextFloat() * 0.2F, false);
        }
    }

    public static final MapCodec<DeskComputerBlock> CODEC = simpleCodec(DeskComputerBlock::new);

    public DeskComputerBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeskComputerBlockEntity(pos, state);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        // A Lifeblood Vial on the desk computer goes to the Home Office.
        if (player instanceof ServerPlayer sp && com.middlemanagement.desert.Lifeblood.handIn(sp, com.middlemanagement.desert.Lifeblood.COMPANY)) {
            return net.minecraft.world.ItemInteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && com.middlemanagement.places.CompanyCardItem.cashIn(sp)) {
            return net.minecraft.world.ItemInteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && com.middlemanagement.places.PlacesLife.handInBond(sp)) {
            return net.minecraft.world.ItemInteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && com.middlemanagement.boss.AuditorGeneralEntity.file(sp, pos)) {
            return net.minecraft.world.ItemInteractionResult.SUCCESS;
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level.getBlockEntity(pos) instanceof DeskComputerBlockEntity desk)) {
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        CareerData data = CareerService.get(serverPlayer);
        if (!data.hired) {
            serverPlayer.displayClientMessage(Component.translatable("middlemanagement.desk.not_employee"), true);
        } else if (desk.isOwner(serverPlayer)) {
            CareerService.tick(serverPlayer, data);
            CareerService.sync(serverPlayer);
            Net.send(serverPlayer, new OpenScreenPayload(OpenScreenPayload.DESK, pos));
        } else if (!desk.hasOwner() && TowerService.tryClaimDesk(serverPlayer, data, pos)) {
            serverPlayer.displayClientMessage(Component.translatable("middlemanagement.desk.claimed"), true);
            CareerService.sync(serverPlayer);
            Net.send(serverPlayer, new OpenScreenPayload(OpenScreenPayload.DESK, pos));
        } else if (desk.hasOwner()) {
            serverPlayer.displayClientMessage(Component.translatable("middlemanagement.desk.someone_elses", desk.ownerName()), true);
        } else {
            serverPlayer.displayClientMessage(Component.translatable("middlemanagement.desk.not_yours"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
