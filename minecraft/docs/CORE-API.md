# NibiruCore API v1 — building a module

NibiruCore is the **core** of the project. Features (events, minigames, food, …) are **modules**: small plugins that
use the core's shared services instead of each re-inventing waypoints, zones, data files or a resource pack.

- API package: `ro.nibiru.core.api` (subproject `plugins/nibiru-core/api`)
- Implementation: `plugins/nibiru-core/plugin` → one server jar, `NibiruCore-<version>.jar`, which already contains
  the API classes
- API version: `NibiruCoreApi.API_VERSION = 1` (plugin 0.4.1)

Contents: [1. Make a module](#1-make-a-module-step-by-step) · [2. Build against the API](#2-build-against-the-api) ·
[3. Services](#3-services) · [4. Rules for modules](#4-rules-for-modules) · [5. Files on the server](#5-files-on-the-server)

---

## 1. Make a module, step by step

### Step 1: create a Gradle project next to the core

```
plugins/
  nibiru-core/        ← the core (api + plugin)
  nibiru-hello/       ← your module
    settings.gradle.kts
    build.gradle.kts
    src/main/resources/plugin.yml
    src/main/java/ro/nibiru/hello/HelloPlugin.java
    src/main/java/ro/nibiru/hello/HelloModule.java
```

### Step 2: point Gradle at the core API

`settings.gradle.kts`:

```kotlin
rootProject.name = "NibiruHello"

// Use the core API straight from the repo: no publish step, always in sync with the core sources.
includeBuild("../nibiru-core") {
    dependencySubstitution {
        substitute(module("ro.nibiru:nibiru-core-api")).using(project(":api"))
    }
}
```

`build.gradle.kts`:

```kotlin
plugins { java }

group = "ro.nibiru"
version = "0.1.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.4.build.64-alpha")
    compileOnly("ro.nibiru:nibiru-core-api:0.4.1")   // compileOnly: NibiruCore provides it at runtime
}

java { toolchain.languageVersion.set(JavaLanguageVersion.of(25)) }
```

Build with the core's wrapper (Gradle 9.7.1, JDK 25): `../nibiru-core/gradlew build`, or copy the wrapper files
(`gradlew`, `gradlew.bat`, `gradle/wrapper/`) into your module.

### Step 3: `plugin.yml`

```yaml
name: NibiruHello
version: '0.1.0'
main: ro.nibiru.hello.HelloPlugin
api-version: '26.3'
depend: [NibiruCore]     # loads after the core, so the API is ready in onEnable
```

### Step 4: the plugin class registers the module

```java
package ro.nibiru.hello;

import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.Nibiru;

public final class HelloPlugin extends JavaPlugin {
    @Override
    public void onEnable() {
        Nibiru.api().modules().register(this, new HelloModule(this));
    }
}
```

`Nibiru.api()` is a shortcut for the Bukkit ServicesManager:
`Bukkit.getServicesManager().load(NibiruCoreApi.class)`. Either works.

You do **not** need an `onDisable`: when your plugin disables, the core calls `module.disable()` for you and removes
your `/nebuniru` subcommands and resource-pack folder.

### Step 5: the module

```java
package ro.nibiru.hello;

import com.mojang.brigadier.Command;
import io.papermc.paper.command.brigadier.Commands;
import net.kyori.adventure.text.Component;
import org.bukkit.Particle;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.clock.WallTask;
import ro.nibiru.core.api.data.PlayerStore;
import ro.nibiru.core.api.module.NibiruModule;
import ro.nibiru.core.api.zone.ZoneEnterEvent;

import java.time.Duration;
import java.util.Map;

public final class HelloModule implements NibiruModule, Listener {

    private final JavaPlugin plugin;
    private NibiruCoreApi api;
    private PlayerStore data;
    private WallTask pulse;

    public HelloModule(JavaPlugin plugin) { this.plugin = plugin; }

    @Override public String id() { return "hello"; }   // stable id: data folder, namespace, telemetry prefix

    @Override
    public void enable(NibiruCoreApi api) {
        this.api = api;
        this.data = api.playerData().namespace(id());
        plugin.getServer().getPluginManager().registerEvents(this, plugin);

        // /nebuniru hello
        api.commands().register(id(), Commands.literal("hello").executes(ctx -> {
            ctx.getSource().getSender().sendMessage(Component.text("Hello from a module!"));
            return Command.SINGLE_SUCCESS;
        }));

        // Every 30 s of wall-clock time, hearts at the "arena" point, only for players in the "arena" zone.
        pulse = api.clock().every(plugin, api.clock().now(), Duration.ofSeconds(30), () ->
                api.points().location("arena").ifPresent(loc ->
                        api.audiences().particle(api.audiences().inZone("arena"), Particle.HEART, loc, 5, 1, 1, 1, 0, null)));
    }

    @EventHandler
    public void onEnter(ZoneEnterEvent event) {
        long visits = data.increment(event.getPlayer().getUniqueId(), "visits." + event.getZoneId(), 1);
        api.telemetry().track("hello.zone_visit", event.getPlayer().getUniqueId(),
                Map.of("zone", event.getZoneId(), "visits", visits));
    }

    @Override public void reload() { /* re-read your files in api.moduleDataFolder(id()) */ }

    @Override
    public void disable() {
        HandlerList.unregisterAll(this);
        if (pulse != null) pulse.cancel();
    }
}
```

This exact example was compiled against the API with `includeBuild` while v1 was written.

### Step 6: deploy

Put `NibiruHello-0.1.0.jar` next to `NibiruCore-<version>.jar` in `plugins/` and restart. Check with
`/nebuniru modules`. Your data folder is `plugins/NibiruCore/modules/hello/`.

### Lifecycle

| When | Core calls |
|---|---|
| `modules().register(owner, module)` | `module.enable(api)` immediately (main thread). If it throws, the module is `FAILED` and gets no other calls. |
| `/nebuniru reload` | Core reloads config, points, zones and brands first, then `module.reload()` on every module. A module that never enabled gets `enable()` again. |
| `/nebuniru modules reload <id>` | `module.reload()` on that module only. |
| Owner plugin disables, core shuts down, or `modules().unregister(id)` | `module.disable()`, then the core removes the module's `/nebuniru` subcommands and pack folder, and cancels its wall-clock tasks. |

---

## 2. Build against the API

Modules compile with `compileOnly` against `ro.nibiru:nibiru-core-api`. NibiruCore's jar contains the API classes at
runtime, so **never shade the API into a module**.

**Recommended: `includeBuild`** (shown in step 2). Gradle builds the API from `plugins/nibiru-core/api` as part of
your build. There is no publish step, and a change to the API is visible to every module immediately. This is the
choice for modules in this repo.

**Alternative: Maven Local.** For a project outside the repo:

```bash
cd plugins/nibiru-core
./gradlew :api:publishToMavenLocal      # ~/.m2/repository/ro/nibiru/nibiru-core-api/0.4.1/
```

```kotlin
repositories { mavenLocal() }
dependencies { compileOnly("ro.nibiru:nibiru-core-api:0.4.1") }
```

Re-run the publish after every API change.

Core build: `cd plugins/nibiru-core && ./gradlew build` (add `--offline` once dependencies are cached).
Outputs:

- `plugin/build/libs/NibiruCore-<version>.jar`: the server jar
- `api/build/libs/nibiru-core-api-<version>.jar` and `-sources.jar`: the API jar and its sources

---

## 3. Services

Everything hangs off `NibiruCoreApi` (from `Nibiru.api()` or `enable(api)`). Call services on the **main thread**,
except `telemetry()` and `playerData()`, which are safe from any thread.

| Accessor | Interface | What |
|---|---|---|
| `modules()` | `ModuleRegistry` | register / unregister / reload / list modules, data folders |
| `points()` | `PointService` | named locations (shared with `/wp`) |
| `zones()` | `ZoneService` | cuboid zones, who is inside, `ZoneEnterEvent` / `ZoneExitEvent` |
| `brands()` | `BrandService` | brand id → name, colour, logo glyph |
| `telemetry()` | `Telemetry` | analytics events → daily JSONL files |
| `playerData()` | `PlayerDataService` | per-player key/value, namespaced per module |
| `resourcePack()` | `ResourcePackService` | the one server pack: module asset folders, sending |
| `commands()` | `CommandService` | Brigadier subcommands under `/nebuniru` |
| `audiences()` | `Audiences` | zone/nearby audiences, per-player particles and entities |
| `clock()` | `WallClock` | wall-clock time and scheduling |
| `moduleDataFolder(id)` | — | `plugins/NibiruCore/modules/<id>/` |

### Ids

Point, zone, brand, module, tag and namespace ids are **stable ids**: 1–64 characters of `a-z 0-9 - _`, starting and
ending with a letter or digit (`arena`, `beach-please`, `food_court`). YAML files reference them, so the core
**rejects** an invalid id rather than silently rewriting it.

```java
Ids.isValid("beach-please");            // true
Ids.require(id, "zone");                // returns id or throws IllegalArgumentException
Ids.normalize("  ARENA ");              // Optional["arena"]: for user input
Ids.slugify("Beach, Please!");          // "beach-please": best effort, for generating ids
Ids.isValidKey("events.show_start");    // telemetry names and player-data keys may also contain dots
```

### Points

One registry of named locations (world + x/y/z + yaw/pitch), stored in `plugins/NibiruCore/points.yml`. `/wp` reads and
writes the same registry, so a builder's `/wp set stage-left` is a point every module can use.

```java
PointService points = api.points();
Optional<Location> arena = points.location("arena");           // empty if unknown or world not loaded
Point p = points.set("events-stage-left", player.getLocation(), "events");
points.get("beach").ifPresent(pt -> log(pt.world() + " " + pt.x() + " " + pt.y() + " " + pt.z()));
List<Point> mine = points.withPrefix("events-");
points.delete("events-stage-left");
```

**Migration:** on first start of 0.4.0, the old `plugins/NibiruCore/waypoints.yml`
(`<name>: {location: <Bukkit Location>, by: <creator>}`) is imported into `points.yml`, and the old file is renamed
to `waypoints.yml.migrated`. This includes the 12 zone waypoints: arena, foodcourt, crescent, beergarden, lunapark,
hypeplay, planets, sports, centralstage, entrance, spacetheatre, beach. Existing points win on a name clash. Names
that can't become ids are logged and skipped.

### Zones

Named cuboids with a name, world, tags, optional brand and priority, in `plugins/NibiruCore/zones.yml`.

```java
ZoneService zones = api.zones();
List<Zone> here = zones.zonesAt(player.getLocation());     // highest priority first, then smallest
Collection<Player> crowd = zones.playersIn("arena");
boolean inside = zones.isIn(player, "foodcourt");
List<Zone> stages = zones.withTag("stage");

zones.save(new Zone("arena", "Arena A", "world", Cuboid.of(-95, 60, 120, 95, 140, 350),
        Set.of("stage"), "beach-please", 0));
```

**Events:** `ZoneEnterEvent` and `ZoneExitEvent` (both extend `ZoneEvent` → `PlayerEvent`). They fire on the main
thread and can't be cancelled. When one change leaves some zones and enters others, all exits fire before the enters.

| `getCause()` | When |
|---|---|
| `MOVE` | the player moved into another block (walking, flying, riding; plus a 1-second safety sweep) |
| `TELEPORT` | teleport, before arrival: use `event.getLocation()` |
| `JOIN` / `QUIT` | join / quit (quit fires exits only) |
| `RESPAWN` | respawn, before arrival: use `event.getLocation()` |
| `ZONES_CHANGED` | a zone was created, edited, deleted or reloaded |

```java
@EventHandler
public void onEnter(ZoneEnterEvent e) {
    if (e.getZone().hasTag("stage")) e.getPlayer().sendActionBar(Component.text("Welcome to " + e.getZone().name()));
}
```

**YAML** (`zones.yml`; run `/nebuniru reload` after editing by hand):

```yaml
zones:
  arena:
    name: Arena A - Beach, Please!
    world: world
    min: [-95, 60, 120]
    max: [95, 140, 350]
    tags: [stage]
    brand: beach-please
    priority: 0      # higher wins where zones overlap
```

**Commands** (editing needs `nibiru.admin`):

| Command | What |
|---|---|
| `/nebuniru zone list` | all zones |
| `/nebuniru zone here` | zones at your position |
| `/nebuniru zone info <id>` / `who <id>` | details / players inside |
| `/nebuniru zone define <id>` | from your WorldEdit/FAWE selection |
| `/nebuniru zone define <id> <x y z> <x y z>` | from two corners (`~` works) |
| `/nebuniru zone name <id> <name…>` | display name |
| `/nebuniru zone tag <id> <tag>` | toggle a tag |
| `/nebuniru zone brand <id> <brand\|none>` | link a brand |
| `/nebuniru zone priority <id> <n>` | overlap priority |
| `/nebuniru zone delete <id>` | delete |

### Brands

```java
Optional<Brand> bp = api.brands().get("beach-please");
bp.ifPresent(b -> player.sendMessage(b.displayName()));    // logo glyph + name in the brand colour
TextColor c = bp.map(Brand::textColor).orElse(NamedTextColor.WHITE);
api.brands().save(new Brand("beach-please", "Beach, Please!", "#00C2A8", null));
```

`plugins/NibiruCore/brands.yml` (comes with `nibiru` #FF4FD8):

```yaml
brands:
  beach-please:
    name: Beach, Please!
    color: '#00C2A8'
    logo: ""     # optional: a font glyph from the resource pack
```

Commands: `/nebuniru brand list`, `/nebuniru brand set <id> #RRGGBB <name…>`, `/nebuniru brand logo <id> <glyph|none>`,
`/nebuniru brand delete <id>`.

### Telemetry

```java
api.telemetry().track("events.show_start", Map.of("show", "opening", "zone", "arena"));
api.telemetry().track("food.order", player.getUniqueId(), Map.of("item", "langos", "price", 12));
```

Each call adds one line to `plugins/NibiruCore/telemetry/<yyyy-MM-dd>.jsonl`. The day follows `clock.zone`. Writing
happens on a background thread, so it never blocks the server.

```json
{"ts":"2026-12-12T18:00:00.123Z","event":"food.order","player":"…uuid…","props":{"item":"langos","price":12}}
```

- Prefix event names with your module id.
- Props can be strings, numbers, booleans, UUIDs, Instants, enums (written lower-case), lists and maps. Anything else
  is written with `toString()`.
- `ts` is real UTC time, never the rehearsal offset.
- The core itself logs `core.join`, `core.quit`, `core.zone_enter` and `core.zone_exit`. Turn off the zone events with
  `telemetry.zone-events: false`, or all telemetry with `telemetry.enabled: false`.

### Player data

```java
PlayerStore data = api.playerData().namespace("events");     // use your module id
UUID id = player.getUniqueId();
data.set(id, "stats.last_show", "opening");
long seen = data.increment(id, "stats.shows_seen", 1);
boolean vip = data.getBoolean(id, "vip", false);
List<String> badges = data.getStringList(id, "badges");
data.remove(id, "vip");
```

- Values: `String`, integer types (stored as long), `Double`/`Float`, `Boolean`, `List<String>`. Anything else
  throws.
- Stored in `plugins/NibiruCore/playerdata/<uuid>.yml`, one section per namespace.
- Loaded off the main thread at login and saved in the background (every `player-data.autosave-seconds`, on quit,
  and at shutdown).

### Resource pack

The server has **one** pack. The repo's `resourcepack/` folder is the base. Modules add asset folders laid out like a
pack root, using their module id as the asset namespace (`assets/events/…`):

```java
Path assets = api.moduleDataFolder(id()).resolve("pack");   // e.g. extracted from your jar on enable
api.resourcePack().contribute(id(), assets);
```

Workflow:

1. Copy the repo's `resourcepack/` to `plugins/NibiruCore/resourcepack/base/`. The core creates a minimal base if
   it's missing.
2. Run `/nebuniru pack build`. It merges the base, every contribution and the included packs (below) into
   `plugins/NibiruCore/resourcepack/build/nibiru-pack.zip` and prints the SHA-1.
   - On a path clash, the earlier source wins: the base first, then modules in registration order, then includes.
     Clashes and skipped sources are logged.
   - JSON that the client stacks across packs is merged instead: `atlases/*.json`, `font/*.json`, `sounds.json` and
     `lang/*.json`. For a language key set twice, the earlier source wins.
   - Only the base may provide root files such as `pack.png`. Its `pack.mcmeta` keeps its description and formats.
3. Upload the zip to a public https host. Set `resource-pack.url` and `resource-pack.sha1` in `config.yml`, then run
   `/nebuniru reload`.
4. Players get the pack while they log in, before the world appears (see below). `/nebuniru pack` shows the status,
   and `/nebuniru pack send [players]` pushes it to players already online (after a new build and `/nebuniru reload`).

**When the pack is sent** (0.5.3). With `resource-pack.at-login: true` (the default) the core sends the pack in the
login's configuration phase, like vanilla's `resource-pack=` in `server.properties`: the client shows the download
screen and enters the world with the pack loaded. The login waits for the client's answer, at most
`login-timeout-seconds` (120); after that the player gets in and the download goes on in the world.

- Paper reports answers given during login only to the request's callback, not as `PlayerResourcePackStatusEvent`.
  So the core **replays** them as `PlayerResourcePackStatusEvent`s (same pack id, same order: `ACCEPTED`,
  `DOWNLOADED`, `SUCCESSFULLY_LOADED` ...) one tick after `PlayerJoinEvent`. Listeners that track who has the pack
  keep working unchanged. `Player#hasResourcePack()` stays false for a pack loaded during login: track the events.
- No second send on join. The core sends on join only if the login send did not happen: the server has no
  `AsyncPlayerConnectionConfigureEvent`, the send failed, `at-login` is false, or `/nebuniru reload` changed the
  sha1 while the player was logging in.
- `required: true` and the client declines: disconnected with vanilla's message, as with `require-resource-pack`.

**Overlays** (files for some client versions only). Put a `pack.mcmeta` in your folder that declares them; only its
`overlays.entries` are used, and only `assets/` inside each directory:

```json
{ "overlays": { "entries": [ { "directory": "overlay_26_3", "min_format": 97, "max_format": 98 } ] } }
```

- Resource formats: 26.3 clients are 97.1, 26.4 clients are 104.0. `"max_format": 98` includes every 98.x.
- The entries are added to the base's `pack.mcmeta`. Its supported range only grows, and only if an overlay reaches
  outside it.
- If two sources use the same directory name, the later one is renamed (`overlay_26_3_2`) and logged.
- Names may only contain `A-Z a-z 0-9 . _ -`. Anything else, `.`, `..` and `assets` are refused and logged.
- Formats up to 64 are cut off: an entry that covers them would need legacy keys in every other entry too.

**Packs from other plugins.** `resource-pack.include` in `config.yml` lists zips or folders, relative to
`plugins/NibiruCore`. They are merged last, overlays included. The default is BetterModel's generated pack:

```yaml
resource-pack:
  include:
    - ../BetterModel/build.zip     # or ../BetterModel/build with BetterModel's pack-type: folder
```

A missing one is skipped with a warning. Build again after the other plugin regenerates its pack.

`resource-pack.mode`:

| Mode | Behaviour |
|---|---|
| `core` (default) | NibiruCore sends url + sha1 while the player logs in (on join with `at-login: false`). It does nothing while url/sha1 are empty. |
| `external` | Another plugin owns the pack, e.g. **ItemsAdder**, which generates and hosts its own. NibiruCore never sends. Contributions are still listed by `/nebuniru pack`: copy the base and module folders into that plugin's pack sources (for ItemsAdder, its `contents/<namespace>/` folders). |
| `off` | No server pack. |

Modules should check `api.resourcePack().mode()` only if they need to tell players something. They must not send
packs themselves.

### Commands

Modules add Brigadier subcommands under `/nebuniru` (Paper's `Commands` API):

```java
api.commands().register(id(), Commands.literal("events")
        .requires(src -> src.getSender().hasPermission("nibiru.events.admin"))
        .then(Commands.literal("start")
                .then(Commands.argument("show", StringArgumentType.word())
                        .executes(ctx -> { start(StringArgumentType.getString(ctx, "show")); return Command.SINGLE_SUCCESS; }))));
```

- The literal must be a valid id, and it can't be a core name (`api.commands().reserved()`: info, help, reload,
  anchor, gen, modules, zone, brand, pack, point, …).
- The `/nebuniru` tree is built when Paper loads commands.
  - Register in `enable()` during start-up and the subcommand is there right away.
  - Registering later (a plugin loaded by hand) takes effect after `/minecraft:reload` or a restart.
- Your subcommands are removed when your module disables.

Core subcommands: `/nebuniru` (info), `reload`, `anchor`, `gen …` (unchanged), `modules [reload <id>]`, `zone …`,
`brand …`, `pack [build|send]`.

### Audiences

Effects go to **an audience, never the whole server**.

```java
Audiences a = api.audiences();
Collection<Player> viewers = a.inZone("arena");          // or a.inZonesTagged("stage"), a.near(loc, 48)
a.of(viewers).showTitle(Title.title(Component.text("Opening show"), Component.empty()));
a.of(viewers).playSound(Sound.sound(Key.key("events:intro"), Sound.Source.RECORD, 1f, 1f));
a.particle(viewers, Particle.FIREWORK, stageCentre, 40, 2, 4, 2, 0.05, null);

// Entities only these players see: spawned hidden and non-persistent, then shown to the viewers.
TextDisplay label = a.spawnFor(plugin, loc, TextDisplay.class, viewers, d -> d.text(Component.text("LIVE")));

// Show it to players who arrive later:
@EventHandler void onEnter(ZoneEnterEvent e) {
    if (e.getZoneId().equals("arena")) a.show(plugin, label, List.of(e.getPlayer()));
}
```

### Wall clock

Shows are timed against **wall-clock `Instant`s, never tick counts**. A lagging server runs fewer than 20 ticks per
second, so a tick-based timeline drifts.

```java
WallClock clock = api.clock();
Instant start = LocalDateTime.of(2026, 12, 12, 21, 0).atZone(clock.zone()).toInstant();
WallTask show = clock.at(plugin, start, this::startOpeningShow);                        // once
WallTask beat = clock.every(plugin, start, Duration.ofMillis(500), this::onBeat);        // aligned to start + n·500ms
long msIntoShow = Duration.between(start, clock.now()).toMillis();                       // derive position from time
show.cancel();
```

- Tasks run on the main thread on the first tick where `now >= time`. A late task still runs, once. A repeating task
  skips occurrences it missed during a stall instead of running them in a burst.
- Tasks are cancelled automatically when the owning plugin disables.
- `clock.offset` (ISO-8601, e.g. `PT-3H`) shifts `now()` for rehearsals: a 21:00 show then starts at 18:00.
  `clock.zone` defaults to `Europe/Bucharest`.
- The in-game sky stays locked by the world gamerules. That's fine, because it's unrelated to show timing.

---

### Menus, points bank, rewards (0.4.4)
Pages in our own menu style, with a copy-paste example: [MENUS.md](MENUS.md).


Interfaces that another module implements, so you can use them without depending on that plugin:

```java
Menus.find().ifPresent(m -> m.open(player, new MenuPage("shop-hats", title, text, cards, buttons, back)));   // NibiruUI
boolean paid = PointsBank.find().map(b -> b.spend(player, 30, UUID.randomUUID().toString(), "Sapca")).orElse(false); // NibiruEvents
Rewards.find().ifPresent(r -> r.grant(player, reward));                                                             // NibiruShop, /inventar
```

Ask `find()` when you need it, not at start-up: the other plugin may load later.

### Path finder (0.4.5)

`PathFinder` gives the way a guest would walk between two places, around walls and up the stairs. It searches off the main
thread and answers on it. Details, rules and timings: [PATHFINDER.md](PATHFINDER.md).

```java
PathFinder.find().ifPresent(paths -> paths.route(waiter.getLocation(), table).thenAccept(route -> {
    if (!route.found()) return;                                   // route.status() says why
    RoutePoint p = route.at(walkedMetres);                        // where to put the waiter now
}));
```

---

## 4. Rules for modules

1. **Never make an effect global.** Send particles, sounds, titles and entities to an audience (`Audiences`), never
   to `World#spawnParticle` or every online player.
2. **Never time things with ticks.** Use `WallClock` and derive positions from `Instant`s.
3. **Keep ids stable.** Zone, point and brand ids are referenced from YAML files. Prefix the points your module owns
   with its id (`events-stage-left`).
4. **Use the shared services.** One points registry, one zones registry, one resource pack, one player-data store.
5. **Clean up in `disable()`.** Unregister listeners, cancel tasks, remove entities. Commands, pack folders and
   wall-clock tasks are removed for you.
6. **Put your files in `api.moduleDataFolder(id())`** (`plugins/NibiruCore/modules/<id>/`).

---

## 5. Files on the server

```
plugins/NibiruCore/
  config.yml                 core config (clock, telemetry, player-data, resource-pack sections added in 0.4.0)
  points.yml                 points (was waypoints.yml → waypoints.yml.migrated)
  zones.yml                  zones
  brands.yml                 brands
  playerdata/<uuid>.yml      per-player data, one section per module
  telemetry/<date>.jsonl     analytics
  resourcepack/base/         base pack (copy of the repo's resourcepack/)
  resourcepack/build/        built zip
  modules/<id>/              module data folders
  blueprints/                /bp reference images (unchanged)
```
