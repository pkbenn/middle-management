package com.middlemanagement.item;

import com.middlemanagement.network.Net;
import com.middlemanagement.career.CareerService;
import com.middlemanagement.network.OpenScreenPayload;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Company Pager: your desk in your pocket. See the board, accept, abandon and file tasks from anywhere.
 * Handing in items and using the shop still happen at your desk.
 */
public class PagerItem extends Item {
    private final boolean pocketComputer;

    public PagerItem(Properties properties) {
        this(properties, false);
    }

    /** {@code pocketComputer}: the Level 4 upgrade, which can also use the shop and sell mob drops. */
    public PagerItem(Properties properties, boolean pocketComputer) {
        super(properties);
        this.pocketComputer = pocketComputer;
    }

    public static boolean isHolding(Player player) {
        return holds(player, ModItems.COMPANY_PAGER.get()) || holds(player, ModItems.POCKET_COMPUTER.get());
    }

    public static boolean isHoldingPocketComputer(Player player) {
        return holds(player, ModItems.POCKET_COMPUTER.get());
    }

    private static boolean holds(Player player, Item item) {
        return player.getMainHandItem().is(item) || player.getOffhandItem().is(item);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            if (!CareerService.get(serverPlayer).hired) {
                serverPlayer.displayClientMessage(Component.translatable("middlemanagement.pager.no_signal"), true);
            } else {
                CareerService.tick(serverPlayer, CareerService.get(serverPlayer));
                CareerService.sync(serverPlayer);
                Net.send(serverPlayer, new OpenScreenPayload(pocketComputer ? OpenScreenPayload.POCKET : OpenScreenPayload.PAGER, BlockPos.ZERO));
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }
}
