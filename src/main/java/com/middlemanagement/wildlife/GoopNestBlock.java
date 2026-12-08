package com.middlemanagement.wildlife;

import com.middlemanagement.ending.LivingGoopEntity;
import com.middlemanagement.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * Goop Nest (round 18): a swollen sac of goop that grows where a rotting tree's crown was. After dark it lets out Goop
 * Drifters, a few at a time, which carry goop to the lawn's edge (round 19b). Breaking one gives a Goop Specimen and
 * upsets every living goop within 16 blocks.
 */
public class GoopNestBlock extends Block {
    /** A nest stops letting drifters out once this many are around it. */
    public static final int MAX_AROUND = 4;
    public static final int RADIUS = 16;

    public GoopNestBlock(Properties properties) {
        super(properties);
    }

    public static boolean night(Level level) {
        long t = level.getDayTime() % 24000L;
        return t >= 12500L && t <= 23400L;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!night(level) || !Assimilated.awake(level)) return;   // round 19b: not before the goop spreads, nor after the stalemate
        release(level, pos);
    }

    /** Lets one drifter out of the nest at {@code pos} if there's air beside it and room in the flock. */
    @Nullable
    public static GoopDrifterEntity release(ServerLevel level, BlockPos pos) {
        if (level.getEntitiesOfClass(GoopDrifterEntity.class, new AABB(pos).inflate(RADIUS)).size() >= MAX_AROUND) return null;
        for (Direction d : Direction.values()) {
            BlockPos out = pos.relative(d);
            if (!level.getBlockState(out).isAir()) continue;
            GoopDrifterEntity drifter = ModEntities.GOOP_DRIFTER.get().create(level);
            if (drifter == null) return null;
            drifter.moveTo(out.getX() + 0.5, out.getY() + 0.1, out.getZ() + 0.5, level.random.nextFloat() * 360F, 0);
            level.addFreshEntity(drifter);
            level.sendParticles(ParticleTypes.WHITE_ASH, out.getX() + 0.5, out.getY() + 0.5, out.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.01);
            level.playSound(null, pos, SoundEvents.SLIME_SQUISH, SoundSource.BLOCKS, 0.7F, 0.5F);
            return drifter;
        }
        return null;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !player.isCreative() && !player.isSpectator()) {
            for (LivingGoopEntity goop : level.getEntitiesOfClass(LivingGoopEntity.class, new AABB(pos).inflate(LivingGoopEntity.ALERT_RADIUS))) {
                goop.provoke(player);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
