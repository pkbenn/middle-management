package com.middlemanagement.compat.journeymap;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.tracking.JammerService;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ServerEventRegistry;
import journeymap.api.v2.server.IServerAPI;
import journeymap.api.v2.server.IServerPlugin;
import journeymap.api.v2.server.event.PlayerRadarUpdateEvent;

/**
 * JourneyMap on the server (only loaded by JourneyMap itself): jammed players are left out of its server-side player
 * tracking. Older JourneyMap versions don't have that event; then this quietly does nothing.
 */
@JourneyMapPlugin(apiVersion = "2.0.0")
public class JourneyMapServerHook implements IServerPlugin {
    @Override
    public String getModId() {
        return MiddleManagement.MODID;
    }

    @Override
    public void initialize(IServerAPI api) {
        try {
            ServerEventRegistry.PLAYER_RADAR_UPDATE_EVENT.subscribe(MiddleManagement.MODID, JourneyMapServerHook::onRadar);
        } catch (Throwable t) {
            MiddleManagement.LOGGER.info("JourneyMap server player tracking hook unavailable in this JourneyMap version.");
        }
    }

    private static void onRadar(PlayerRadarUpdateEvent event) {
        if (event.getAction() == PlayerRadarUpdateEvent.Action.UPDATE && JammerService.isJammed(event.getRemoteId())) {
            event.setVisible(false);
        }
    }
}
