# What the events module needs from the NibiruCore API

**Team decision (2026-12-12):** NibiruCore becomes *the* core and exposes an API. Feature modules plug into it through that API, which keeps the project flexible and modular. The events module ([NibiruEvents](EVENTS-MODULE.md)) is the first such module.

This page lists what the events module does on its own today and what it would like the core API to provide. It was the **proposal for whoever designs the core API**.

> **Update (2026-12-12, 15:30):** ey shipped the core API v1 (NibiruCore 0.4.0, [CORE-API.md](CORE-API.md)), and **NibiruEvents is now connected to it** as the module `events`. What is used and what is still pending: [EVENTS-MODULE.md → With NibiruCore](EVENTS-MODULE.md#with-nibirucore-the-events-module). The tables below are kept as the original proposal.

## Today: NibiruEvents stands alone

NibiruEvents 0.1.0 is a separate plugin (`softdepend: [NibiruCore]`) that brings its own versions of a few shared services. Each one sits behind an interface, so switching it to the core API later only means writing an adapter. Shows, effects and events don't change.

| Service in NibiruEvents | Interface | Proposal |
|---|---|---|
| Zones + enter/exit tracking + dwell time | `ZoneService`, `ZoneEnterEvent`/`ZoneExitEvent` | **Move to core.** The map is the core's territory, and minigames and food stalls will need zones too. |
| Anchors (named stage points, `/ne anchor set`) | `ZoneService.anchor(id)` | **Move to core**, next to the existing waypoints. An anchor is a waypoint with a facing. One registry for every module. Stage fixtures are placed as anchor + `[right, up, forward]` offset, so the facing (yaw) matters. |
| Brands registry | `BrandService` | **Move to core.** Minigames, food stalls and events are all branded. |
| Analytics (JSONL per day) | `AnalyticsService` | **Move to core** as a single telemetry sink every module writes to. |
| Resource pack delivery | `ResourcePackService` (internal) | **Move to core.** There can be only one server pack. Modules contribute assets, and the core zips and sends it. |
| Campaigns, objectives, rewards | `CampaignService` | Core or a separate "campaigns" module. Rewards should share the **festival token economy** (ROADMAP Phase 3). |
| Events, show engine, stage FX, fixtures, music sync | `EventService`, `ShowService`, `EffectService`, `FixtureService`, `MusicService` | **Stay in the events module.** |
| `/ne` commands | Brigadier tree | Could become `/nebuniru events ...` if the core offers command registration. |

## Proposed core API surface

A sketch of what the events module (and probably every module) would call:

```java
// Implemented by each module (events, minigames, food, ...)
public interface NibiruModule {
    String id();                              // "events"
    void enable(NibiruCoreApi core);          // core calls this once it's ready
    void disable();
    default void reload() {}                  // on /nebuniru reload
}

public interface NibiruCoreApi {
    void registerModule(NibiruModule module);

    // Map
    Optional<Location> point(String id);      // waypoints + anchors, one namespace
    void setPoint(String id, Location location);
    ZoneRegistry zones();                     // zones, playersIn(zone), Zone enter/exit events

    // Shared services
    BrandRegistry brands();
    Telemetry telemetry();                    // track(name, player?, props)
    PlayerData playerData(String moduleId);   // per-player key/value, persisted by core
    ResourcePack resourcePack();              // contribute assets, current URL/hash

    // Plumbing
    void registerSubcommand(String name, LiteralCommandNode<CommandSourceStack> node); // /nebuniru <name> ...
    File dataFolder(String moduleId);         // plugins/NibiruCore/modules/<id>/
}
```

Things the events module relies on, which would be good to keep in the core's design:

- **Per-player audiences.** The events module sends particles and display entities only to the audience, so the core shouldn't force effects to be global.
- **Clock-based time.** Shows sync on `Instant`, not tick counts. The core shouldn't freeze or slow the server clock. Locked gamerule time is fine, because shows use per-player time.
- **Zone events on the main thread**, fired on block change, teleport, join, quit and respawn. That's what NibiruEvents does now.
- **Stable ids** (`kebab-case` or `snake_case`) for zones, points and brands, because YAML files refer to them.

## Migration plan

1. **Core API ships.** NibiruEvents adds a `compileOnly` dependency on it.
2. **Adapters:** `CoreZoneService implements ZoneService` and the other services delegate to the core. The local implementations are deleted. Shows and YAML don't change.
3. **Register as a module.** `/ne` becomes `/nebuniru events` if the core offers subcommands. Its config moves to `plugins/NibiruCore/modules/events/`.
4. **Move `zones.yml` anchors** into the core's point registry (one-time import).

Until step 1, NibiruEvents keeps working as a standalone plugin, so it can be tested on blocky right away.
