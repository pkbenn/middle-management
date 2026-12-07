package com.middlemanagement.union;

import com.middlemanagement.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * World Seed (round 15): what Brian leaves behind. Right-click and goop grass within {@link #RADIUS} blocks turns
 * back into grass. Five-minute cooldown.
 */
public class WorldSeedItem extends Item {
    public static final int RADIUS = 24;
    public static final int COOLDOWN = 6000;

    public WorldSeedItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level instanceof ServerLevel server) {
            int n = restore(server, player.blockPosition(), RADIUS);
            player.getCooldowns().addCooldown(this, COOLDOWN);
            server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.5F, 0.7F);
            server.playSound(null, player.blockPosition(), SoundEvents.GRASS_PLACE, SoundSource.PLAYERS, 1.0F, 0.8F);
            player.displayClientMessage(Component.translatable("middlemanagement.world_seed.used", n).withStyle(ChatFormatting.GREEN), true);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** Turns goop grass at or just under the surface within {@code radius} of {@code at} back into grass. */
    public static int restore(ServerLevel level, BlockPos at, int radius) {
        int changed = 0;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx * dx + dz * dz > radius * radius) continue;
                int x = at.getX() + dx, z = at.getZ() + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);   // under trees too
                for (int y = top; y >= top - 3; y--) {
                    pos.set(x, y, z);
                    if (level.getBlockState(pos).is(ModBlocks.GOOP_GRASS.get())) {
                        level.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                        if (level.random.nextInt(6) == 0) {
                            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x + 0.5, y + 1.1, z + 0.5, 2, 0.3, 0.1, 0.3, 0.0);
                        }
                        changed++;
                    }
                }
            }
        }
        return changed;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("middlemanagement.world_seed.tooltip").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("middlemanagement.world_seed.tooltip2", RADIUS).withStyle(ChatFormatting.DARK_GRAY));
    }
}
