package journeymap.api.v2.server;

public interface IServerPlugin extends journeymap.api.v2.common.IJourneyMapPlugin<IServerAPI> {
    @Override
    void initialize(IServerAPI api);
}
