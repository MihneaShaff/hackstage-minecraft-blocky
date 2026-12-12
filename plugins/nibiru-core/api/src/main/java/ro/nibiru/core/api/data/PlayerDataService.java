package ro.nibiru.core.api.data;

/**
 * Per-player key/value data, persisted by the core in {@code plugins/NibiruCore/playerdata/<uuid>.yml}, one section
 * per namespace. Use your module id as the namespace so modules never collide.
 */
public interface PlayerDataService {

    /**
     * The store for a namespace.
     *
     * @throws IllegalArgumentException if the namespace is not a valid id
     */
    PlayerStore namespace(String namespace);
}
