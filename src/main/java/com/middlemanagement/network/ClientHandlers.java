package com.middlemanagement.network;

import net.neoforged.fml.loading.FMLEnvironment;

/**
 * A thin hop to the client-only handler. The lambda bodies only run on the client, and the JVM only loads
 * {@code com.middlemanagement.client.ClientPayloadHandler} when one of them runs, so servers stay safe.
 */
final class ClientHandlers {
    private ClientHandlers() {}

    static void prescienceInfo(PrescienceInfoPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.screen.PrescienceScreen.open(payload.data());
        }
    }

    static void shieldFlash(ShieldFlashPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.ShieldEffects.hit(payload.entityId());
        }
    }

    static void careerSync(CareerSyncPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.ClientPayloadHandler.careerSync(payload);
        }
    }

    static void openScreen(OpenScreenPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.ClientPayloadHandler.openScreen(payload);
        }
    }

    static void locateResult(LocateResultPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.ClientLocator.result(payload);
        }
    }

    static void remoteView(RemoteViewPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.ClientLocator.view(payload);
        }
    }

    static void waypoints(WaypointsPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.MapWaypoints.update(payload.data());
        }
    }

    static void valuesSync(ValuesSyncPayload payload) {
        if (FMLEnvironment.dist.isClient()) {
            com.middlemanagement.client.ClientPayloadHandler.valuesSync(payload);
        }
    }
}
