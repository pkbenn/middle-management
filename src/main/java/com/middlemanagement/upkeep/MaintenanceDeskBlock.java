package com.middlemanagement.upkeep;

import com.middlemanagement.career.CareerData;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.economy.GoopWallet;
import com.middlemanagement.economy.ItemValues;
import com.middlemanagement.terminal.TerminalBlock;
import com.mojang.serialization.MapCodec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Maintenance Desk: hold a worn tool, weapon or armor piece and use the desk to have Facilities repair it, paid in Goop
 * from your inventory (Goop Blocks count 9). A full repair costs about 10% of the item's value: a worn-out netherite
 * pickaxe is around 130 Goop. Works on any item that takes damage, other mods' too.
 */
public class MaintenanceDeskBlock extends TerminalBlock {
    public static final MapCodec<MaintenanceDeskBlock> CODEC = simpleCodec(MaintenanceDeskBlock::new);
    /** Share of the item's value a full repair costs. */
    public static final double RATE = 0.10;
    /** Value assumed for items the company hasn't priced (about a diamond tool). */
    public static final long UNPRICED_VALUE = 24_576;
    public static final long GOOP_VALUE = 64;

    public MaintenanceDeskBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    /** Goop to repair {@code stack} completely: 0 if it isn't damaged. */
    public static int cost(ItemStack stack) {
        if (!stack.isDamageableItem() || stack.getDamageValue() <= 0) return 0;
        long value = ItemValues.get(stack.getItem());
        if (value <= 0) value = UNPRICED_VALUE;
        double worn = (double) stack.getDamageValue() / stack.getMaxDamage();
        return (int) Math.max(1, Math.ceil(value * worn * RATE / GOOP_VALUE));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!stack.isDamageableItem()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player instanceof ServerPlayer sp) repair(sp, stack, pos);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer sp) {
            // Sneak with an empty hand: Facilities takes the modules out of your Synergy Suit.
            int out = sp.isShiftKeyDown() ? com.middlemanagement.gear.ModuleItem.ejectAll(sp) : 0;
            if (out > 0) {
                sp.displayClientMessage(Component.translatable("middlemanagement.synergy.ejected", out).withStyle(ChatFormatting.GREEN), true);
            } else {
                sp.displayClientMessage(Component.translatable("middlemanagement.maintenance.hint").withStyle(ChatFormatting.GRAY), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    public static boolean repair(ServerPlayer player, ItemStack stack, BlockPos pos) {
        CareerData data = CareerService.get(player);
        if (!data.hired) {
            player.displayClientMessage(Component.translatable("middlemanagement.maintenance.not_employee").withStyle(ChatFormatting.RED), true);
            return false;
        }
        int cost = cost(stack);
        if (cost <= 0) {
            player.displayClientMessage(Component.translatable("middlemanagement.maintenance.fine").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        if (!player.getAbilities().instabuild && GoopWallet.held(player) < cost) {
            player.displayClientMessage(Component.translatable("middlemanagement.maintenance.need", cost, stack.getHoverName()).withStyle(ChatFormatting.RED), true);
            return false;
        }
        if (!player.getAbilities().instabuild) GoopWallet.take(player, cost);
        stack.setDamageValue(0);
        player.level().playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6F, 1.4F);
        player.displayClientMessage(Component.translatable("middlemanagement.maintenance.done", stack.getHoverName(), cost).withStyle(ChatFormatting.GREEN), true);
        return true;
    }
}
