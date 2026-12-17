package com.middlemanagement.security;

import com.middlemanagement.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Alloy Solvent: pour it on a company block and the block is gone (nothing drops). Plain alloy, alloy glass and Company
 * Doors take one flask; Enriched blocks and glass take {@link #ENRICHED_FLASKS}. It does nothing to anything else.
 * Only Dr. Pike makes it, and only once his R&D Annex is built: a Partial Lifeblood Vial and
 * {@link #ENRICHED_GOOP_COST} Enriched Goop a flask.
 */
public class AlloySolventItem extends Item {
    public static final int ENRICHED_FLASKS = 2, ENRICHED_GOOP_COST = 4;

    public AlloySolventItem(Properties properties) {
        super(properties);
    }

    /** Flasks this block takes, or 0 if solvent doesn't touch it. */
    public static int flasks(BlockState state) {
        Block b = state.getBlock();
        if (b == Security.ENRICHED_ALLOY_BLOCK.get() || b == Security.ENRICHED_ALLOY_GLASS.get()) return ENRICHED_FLASKS;
        if (b == com.middlemanagement.registry.ModBlocks.COMPANY_ALLOY_BLOCK.get() || b == Security.ALLOY_GLASS.get()
                || b == Security.COMPANY_DOOR.get()) return 1;
        return 0;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        BlockPos pos = ctx.getClickedPos();
        BlockState state = ctx.getLevel().getBlockState(pos);
        int need = flasks(state);
        if (need == 0 || player == null) return InteractionResult.PASS;
        if (!(ctx.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        ItemStack stack = ctx.getItemInHand();
        if (stack.getCount() < need && !player.getAbilities().instabuild) {
            player.displayClientMessage(Component.translatable("middlemanagement.solvent.more", need).withStyle(ChatFormatting.YELLOW), true);
            return InteractionResult.FAIL;
        }
        if (!player.getAbilities().instabuild) stack.shrink(need);
        if (state.getBlock() instanceof CompanyDoorBlock) CompanyDoorBlock.alarm(level, pos, state, player);
        level.destroyBlock(pos, false, player);
        level.sendParticles(ParticleTypes.SNEEZE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.02);
        level.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 1.0F, 1.4F);
        return InteractionResult.CONSUME;
    }

    /** Dr. Pike brews a flask: holding a Partial Lifeblood Vial, with the Enriched Goop on you, once his Annex is open. */
    public static boolean brew(ServerPlayer player, com.middlemanagement.research.ResearcherEntity pike) {
        ItemStack held = player.getMainHandItem();
        if (!held.is(ModItems.PARTIAL_LIFEBLOOD_VIAL.get())) return false;
        var tower = pike.towerOrigin() == null ? null
                : com.middlemanagement.worldgen.TowerData.get(player.serverLevel()).at(pike.towerOrigin());
        if (tower == null || !com.middlemanagement.department.AnnexService.done(tower)) {
            player.sendSystemMessage(Component.translatable("middlemanagement.solvent.no_lab").withStyle(ChatFormatting.WHITE));
            return true;
        }
        if (!player.getAbilities().instabuild) {
            if (player.getInventory().countItem(ModItems.ENRICHED_GOOP.get()) < ENRICHED_GOOP_COST) {
                player.sendSystemMessage(Component.translatable("middlemanagement.solvent.need_goop", ENRICHED_GOOP_COST).withStyle(ChatFormatting.WHITE));
                return true;
            }
            net.minecraft.world.ContainerHelper.clearOrCountMatchingItems(player.getInventory(),
                    s -> s.is(ModItems.ENRICHED_GOOP.get()), ENRICHED_GOOP_COST, false);
            held.shrink(1);
        }
        com.middlemanagement.util.ItemMatch.give(player, new ItemStack(Security.ALLOY_SOLVENT.get()), 1);
        player.sendSystemMessage(Component.translatable("middlemanagement.solvent.brewed").withStyle(ChatFormatting.WHITE));
        return true;
    }
}
