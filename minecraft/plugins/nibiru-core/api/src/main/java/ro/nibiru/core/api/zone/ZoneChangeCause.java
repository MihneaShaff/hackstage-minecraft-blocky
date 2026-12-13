package ro.nibiru.core.api.zone;

/** Why a player's zone set changed. */
public enum ZoneChangeCause {
    /** Walked, flew or rode into another block. */
    MOVE,
    /** Teleported (commands, portals, plugins). */
    TELEPORT,
    /** Joined the server. */
    JOIN,
    /** Left the server (only {@link ZoneExitEvent}). */
    QUIT,
    /** Respawned. */
    RESPAWN,
    /** A zone was created, edited, deleted or reloaded. */
    ZONES_CHANGED
}
