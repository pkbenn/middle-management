package journeymap.api.v2.client;

public interface IClientPlugin extends journeymap.api.v2.common.IJourneyMapPlugin<IClientAPI> {
    @Override
    void initialize(IClientAPI api);
}
