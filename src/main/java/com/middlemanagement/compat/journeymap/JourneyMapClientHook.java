package com.middlemanagement.compat.journeymap;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.compat.ClientJammed;
import journeymap.api.v2.client.IClientAPI;
import journeymap.api.v2.client.IClientPlugin;
import journeymap.api.v2.client.event.EntityRadarUpdateEvent;
import journeymap.api.v2.common.JourneyMapPlugin;
import journeymap.api.v2.common.event.ClientEventRegistry;
import net.minecraft.world.entity.player.Player;

/** JourneyMap (only loaded by JourneyMap itself, when installed): jammed players don't show on its radar. */
@JourneyMapPlugin(apiVersion = "2.0.0")
public class JourneyMapClientHook implements IClientPlugin {
    @Override
    public String getModId() {
        return MiddleManagement.MODID;
    }

    @Override
    public void initialize(IClientAPI api) {
        try {
            ClientEventRegistry.ENTITY_RADAR_UPDATE_EVENT.subscribe(MiddleManagement.MODID, JourneyMapClientHook::onRadar);
        } catch (Throwable t) {
            MiddleManagement.LOGGER.warn("JourneyMap radar hook unavailable: {}", t.toString());
        }
    }

    private static void onRadar(EntityRadarUpdateEvent event) {
        if (event.getType() != EntityRadarUpdateEvent.EntityType.PLAYER || event.getWrappedEntity() == null) return;
        var ref = event.getWrappedEntity().getEntityRef();
        Object entity = ref == null ? null : ref.get();
        if (entity instanceof Player player && ClientJammed.isJammed(player.getUUID())) {
            event.cancel();
        }
    }
}
