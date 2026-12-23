package com.middlemanagement.network;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.career.TerminalActions;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers the custom packets. Client-bound handlers live in ClientPayloadHandler and are only touched on the
 * client, through {@link ClientHandlers}, so a dedicated server never loads client classes.
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class ModNetwork {
    private ModNetwork() {}

    @SubscribeEvent
    static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(CareerSyncPayload.TYPE, CareerSyncPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.careerSync(payload));
        registrar.playToClient(OpenScreenPayload.TYPE, OpenScreenPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.openScreen(payload));
        registrar.playToClient(ValuesSyncPayload.TYPE, ValuesSyncPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.valuesSync(payload));
        registrar.playToClient(LocateResultPayload.TYPE, LocateResultPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.locateResult(payload));
        registrar.playToClient(RemoteViewPayload.TYPE, RemoteViewPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.remoteView(payload));
        registrar.playToClient(PrescienceInfoPayload.TYPE, PrescienceInfoPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.prescienceInfo(payload));
        registrar.playToClient(ShieldFlashPayload.TYPE, ShieldFlashPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.shieldFlash(payload));
        registrar.playToClient(JammedPlayersPayload.TYPE, JammedPlayersPayload.STREAM_CODEC,
                (payload, context) -> com.middlemanagement.compat.ClientJammed.update(payload.players()));
        registrar.playToClient(WaypointsPayload.TYPE, WaypointsPayload.STREAM_CODEC,
                (payload, context) -> ClientHandlers.waypoints(payload));
        registrar.playToClient(CabinetStackPayload.TYPE, CabinetStackPayload.STREAM_CODEC,
                (payload, context) -> com.middlemanagement.keycard.FilingCabinetData.clientBackpack = payload.stack());
        registrar.playToServer(TerminalActionPayload.TYPE, TerminalActionPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        TerminalActions.handle(player, payload);
                    }
                });
        registrar.playToServer(CameraLookPayload.TYPE, CameraLookPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player && Float.isFinite(payload.yaw()) && Float.isFinite(payload.pitch())) {
                        com.middlemanagement.outreach.CameraService.look(player, payload.yaw(), payload.pitch());
                    }
                });
        registrar.playToServer(AskOfficePayload.TYPE, AskOfficePayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        com.middlemanagement.npc.EmployeeEntity.tellOffice(player);
                    }
                });
    }
}
