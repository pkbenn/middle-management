package journeymap.api.v2.server.event;

public class PlayerRadarUpdateEvent extends journeymap.api.v2.common.event.impl.CommonEvent {
    public java.util.UUID getRemoteId() {
        throw new UnsupportedOperationException();
    }

    public Action getAction() {
        throw new UnsupportedOperationException();
    }

    public void setVisible(boolean visible) {
        throw new UnsupportedOperationException();
    }

    public enum Action {
        UPDATE,
        REMOVE
    }
}
