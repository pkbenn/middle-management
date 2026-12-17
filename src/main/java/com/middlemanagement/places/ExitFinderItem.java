package com.middlemanagement.places;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The Night Custodian's keyring (keeps working) or a Floor Plan (one use): in the Overtime it tells you how far the
 * nearest exit is and which way.
 */
public class ExitFinderItem extends Item {
    /** How far it looks, in rooms (eight blocks each). */
    public static final int RANGE = 48;
    private final boolean oneUse;

    public ExitFinderItem(Properties properties, boolean oneUse) {
        super(properties);
        this.oneUse = oneUse;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer sp)) return InteractionResultHolder.success(stack);
        if (level.dimension() != Places.OVERTIME) {
            sp.displayClientMessage(Component.translatable("middlemanagement.exit_finder.nowhere").withStyle(ChatFormatting.GRAY), true);
            return InteractionResultHolder.fail(stack);
        }
        BlockPos exit = Overtime.nearestExit(sp.blockPosition(), RANGE);
        if (exit == null) {
            sp.displayClientMessage(Component.translatable("middlemanagement.exit_finder.none").withStyle(ChatFormatting.GRAY), true);
        } else {
            int dx = exit.getX() - sp.getBlockX(), dz = exit.getZ() - sp.getBlockZ();
            sp.displayClientMessage(Component.translatable("middlemanagement.exit_finder.found",
                    (int) Math.sqrt((double) dx * dx + (double) dz * dz), Component.translatable("middlemanagement.direction." + direction(dx, dz)))
                    .withStyle(ChatFormatting.YELLOW), true);
            level.playSound(null, sp.blockPosition(), oneUse ? SoundEvents.BOOK_PAGE_TURN : SoundEvents.CHAIN_STEP, SoundSource.PLAYERS, 1.0F, 1.2F);
            if (oneUse) stack.consume(1, sp);
        }
        sp.getCooldowns().addCooldown(this, 40);
        return InteractionResultHolder.success(stack);
    }

    /** One of eight compass points (north is negative z). */
    public static String direction(int dx, int dz) {
        if (dx == 0 && dz == 0) return "here";
        double a = Math.toDegrees(Math.atan2(dx, -dz));
        String[] names = {"north", "north_east", "east", "south_east", "south", "south_west", "west", "north_west"};
        return names[(int) Math.floorMod(Math.round(a / 45.0), 8)];
    }

}
