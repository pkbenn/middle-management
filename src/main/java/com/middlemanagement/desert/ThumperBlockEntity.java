package com.middlemanagement.desert;

import com.middlemanagement.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Pounds once a second; calls an Elder Worm after {@link #CALL_TICKS} in the desert; lures one that is already up. */
public class ThumperBlockEntity extends BlockEntity {
    public static final int CALL_TICKS = 20 * 30, CALL_RANGE = 256;
    private static final Set<ThumperBlockEntity> RUNNING = ConcurrentHashMap.newKeySet();
    private int ticks;

    public ThumperBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.THUMPER.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide()) RUNNING.add(this);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        RUNNING.remove(this);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        RUNNING.remove(this);
    }

    void serverTick() {
        if (!(level instanceof ServerLevel server)) return;
        RUNNING.add(this);
        ticks++;
        if (ticks % 20 == 0) {
            server.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS, 3.0F, 0.5F);
            BlockState under = server.getBlockState(worldPosition.below());
            if (!under.isAir()) server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, under),
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.1, worldPosition.getZ() + 0.5, 10, 0.6, 0.05, 0.6, 0.1);
        }
        if (ticks == CALL_TICKS && desert(server, worldPosition)
                && server.getEntitiesOfClass(ElderWormEntity.class, new AABB(worldPosition).inflate(CALL_RANGE)).isEmpty()) {
            call(server, worldPosition);
        }
    }

    /** Sand under it, in a desert or badlands: where a worm can come. */
    public static boolean desert(ServerLevel level, BlockPos pos) {
        var biome = level.getBiome(pos);
        return level.getBlockState(pos.below()).is(BlockTags.SAND) && (biome.is(Tags.Biomes.IS_DESERT) || biome.is(BiomeTags.IS_BADLANDS));
    }

    /** Brings an Elder Worm and warns everyone within 96 blocks. */
    @Nullable
    public static ElderWormEntity call(ServerLevel level, BlockPos pos) {
        for (ServerPlayer p : level.players()) {
            if (p.blockPosition().closerThan(pos, 96)) {
                p.displayClientMessage(Component.translatable("middlemanagement.elder_worm.coming").withStyle(ChatFormatting.GOLD), true);
            }
        }
        level.playSound(null, pos, SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 8.0F, 0.3F);
        return ElderWormEntity.summon(level, pos);
    }

    /** The nearest running thumper within {@code range} of {@code from}, in the same level. */
    @Nullable
    public static BlockPos nearest(ServerLevel level, BlockPos from, int range) {
        BlockPos best = null;
        double bestD = (double) range * range;
        for (ThumperBlockEntity t : RUNNING) {
            if (t.level != level || t.isRemoved()) continue;
            double d = t.worldPosition.distSqr(from);
            if (d < bestD) {
                bestD = d;
                best = t.worldPosition;
            }
        }
        return best;
    }
}
