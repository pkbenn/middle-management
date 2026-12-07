package journeymap.api.v2.client.event;

public class EntityRadarUpdateEvent extends ClientEvent {
    public EntityType getType() {
        throw new UnsupportedOperationException();
    }

    public journeymap.api.v2.client.entity.WrappedEntity getWrappedEntity() {
        throw new UnsupportedOperationException();
    }

    public enum EntityType {
        MOB,
        PLAYER
    }
}
