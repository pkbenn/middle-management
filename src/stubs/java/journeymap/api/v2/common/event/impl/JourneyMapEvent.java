package journeymap.api.v2.common.event.impl;

public abstract class JourneyMapEvent {
    public boolean isCancelled() {
        throw new UnsupportedOperationException();
    }

    public void cancel() {
        throw new UnsupportedOperationException();
    }
}
