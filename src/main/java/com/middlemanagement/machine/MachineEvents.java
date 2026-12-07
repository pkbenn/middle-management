package com.middlemanagement.machine;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModBlocks;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Placement rules for limited machines. */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class MachineEvents {
    private MachineEvents() {}

    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!event.getPlacedBlock().is(ModBlocks.RECLAMATION_UNIT.get())) return;
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isCreative()) return;
        if (MachineLimits.get(player.server).count(player.getUUID()) >= ReclamationBlock.PER_PLAYER) {
            event.setCanceled(true);
            player.displayClientMessage(Component.translatable("middlemanagement.reclaim.limit", ReclamationBlock.PER_PLAYER)
                    .withStyle(ChatFormatting.RED), true);
        }
    }
}
