package com.middlemanagement.goop;

import com.middlemanagement.OfficeConfig;
import com.middlemanagement.npc.GuardEntity;
import com.middlemanagement.registry.ModDamageTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HoneyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Behaves like a honey block (we inherit the sliding, the slow walking and the soft landing),
 * plus two Goop rules:
 * <ul>
 *   <li>Mobs standing in it take 5 hearts every tick ("digestion"), so a zombie dissolves in 2 ticks and a farm
 *   never builds up enough mobs to cram. Players never do.</li>
 *   <li>It sticks to blocks moved by pistons, but not to slime or honey (same rule vanilla uses).</li>
 *   <li>Torches, lanterns, redstone, rails, signs, buttons and the like attach to it like any solid block (person's
 *   ask, 0.6.0). Honey's own shape doesn't allow that, which also stopped the boss pyramid's redstone torches from
 *   being placed in survival. Mobs still can't spawn on it.</li>
 * </ul>
 * What a digested mob drops is handled in {@link GoopEvents}.
 */
public class GoopBlock extends HoneyBlock {
    /** Damage per tick. 10 = five hearts, so a 20-health zombie dies on the second tick. */
    public static final float DIGEST_DAMAGE = 10.0F;

    private static final String LAST_HIT = "middlemanagement_goop_hit";
    /** The goop block that last bit this mob: the one that eats it (see {@link GoopAppetite}). */
    public static final String LAST_BLOCK = "middlemanagement_goop_block";

    public GoopBlock(Properties properties) {
        super(properties);
    }

    @Override
    public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        super.entityInside(state, level, pos, entity);
        if (level.isClientSide() || !(entity instanceof LivingEntity living)) {
            return;
        }
        if (!OfficeConfig.digestion() || !canDigest(living)) {
            return;
        }
        // A mob is touching several Goop blocks at once; only hit it once per tick.
        if (living.getPersistentData().getLong(LAST_HIT) == level.getGameTime()) {
            return;
        }
        living.getPersistentData().putLong(LAST_HIT, level.getGameTime());
        living.getPersistentData().putLong(LAST_BLOCK, pos.asLong());
        // Skip the half-second of invulnerability after a hit, or the second tick would do nothing.
        living.invulnerableTime = 0;
        living.hurt(ModDamageTypes.digested(level), DIGEST_DAMAGE);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        // Break it and put it back: it starts empty (see GoopAppetite).
        if (!state.is(newState.getBlock()) && level instanceof net.minecraft.server.level.ServerLevel server) {
            GoopAppetite.forget(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    public static boolean canDigest(LivingEntity living) {
        return living.isAlive()
                && !(living instanceof Player)
                && !(living instanceof ArmorStand)
                && !(living instanceof GuardEntity)
                && !(living instanceof com.middlemanagement.ending.LivingGoopEntity)   // goop doesn't digest goop
                && !com.middlemanagement.goopified.Goopified.is(living)
                && !living.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES);
    }

    /**
     * What things attach to: a full block. Honey's inset collision box (the one you sink into, and the reason mobs
     * standing on it get digested) is untouched; only which faces count as solid for torches and the like changes.
     * Spawning stays off through the block properties (see ModBlocks), since a full top face would otherwise let mobs
     * spawn on it.
     */
    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    public boolean isStickyBlock(BlockState state) {
        return true;
    }

    @Override
    public boolean canStickTo(BlockState state, BlockState other) {
        // Like honey and slime, sticky blocks of different kinds don't glue to each other.
        if (other.is(Blocks.HONEY_BLOCK) || other.is(Blocks.SLIME_BLOCK)) {
            return false;
        }
        return true;
    }
}
