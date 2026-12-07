package com.middlemanagement.machine;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Office elevator: stand on one and jump to ride up to the next elevator block above, or sneak to ride down.
 * Elevators must be in the same column, at most {@link #RANGE} blocks apart, with two clear blocks on top.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public class ElevatorBlock extends Block {
    public static final int RANGE = 64;
    private static final Set<UUID> SNEAKING = new HashSet<>();

    public ElevatorBlock(Properties properties) {
        super(properties);
    }

    private static boolean isElevator(BlockState state) {
        return state.is(ModBlocks.ELEVATOR.get());
    }

    private static boolean clearAbove(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getBlockState(pos.above(2)).getCollisionShape(level, pos.above(2)).isEmpty();
    }

    private static void ride(ServerPlayer player, int direction) {
        ServerLevel level = player.serverLevel();
        BlockPos under = player.blockPosition().below();
        if (!isElevator(level.getBlockState(under))) return;
        for (int i = 1; i <= RANGE; i++) {
            BlockPos pos = under.above(i * direction);
            if (level.isOutsideBuildHeight(pos)) return;
            if (isElevator(level.getBlockState(pos)) && clearAbove(level, pos)) {
                player.teleportTo(player.getX(), pos.getY() + 1, player.getZ());
                player.setDeltaMovement(player.getDeltaMovement().multiply(1, 0, 1));
                player.hurtMarked = true;
                level.playSound(null, pos, com.middlemanagement.registry.ModSounds.ELEVATOR_DING.get(), SoundSource.BLOCKS, 0.7F, direction > 0 ? 1.0F : 0.84F);
                return;
            }
        }
    }

    @SubscribeEvent
    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ride(player, 1);
    }

    @SubscribeEvent
    static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        boolean sneaking = player.isShiftKeyDown();
        boolean was = sneaking ? !SNEAKING.add(player.getUUID()) : !SNEAKING.remove(player.getUUID());
        if (sneaking && !was) ride(player, -1);
    }
}
