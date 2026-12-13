# Path finder

Gives the way a guest would walk between two places: around walls, up the stairs, along the paths. Couriers, waiters and
guides use it. Part of NibiruCore since 0.4.5.

API: `ro.nibiru.core.api.path` (`PathFinder`, `Route`, `RouteOptions`, `RoutePoint`) · Code: `ro.nibiru.core.service.path` ·
Config: `path-finder` in `plugins/NibiruCore/config.yml`.

## Use it

```java
PathFinder.find().ifPresent(paths ->
    paths.route(player.getLocation(), table, RouteOptions.DEFAULT.withReach(3)).thenAccept(route -> {
        if (!player.isOnline()) return;
        if (!route.found()) { player.sendMessage("Nu se poate ajunge acolo"); return; }
        for (double at = 0; at < route.length(); at += 0.5) {
            RoutePoint p = route.at(at);                 // floor height: add 0.2 for particles
        }
        Route.Spot me = route.nearest(x, y, z);          // me.at() metres walked, me.offset() blocks off the line
    }));
```

1. Call `route(...)` on the main thread. The future also completes there, and never with an exception.
2. Look at `route.status()`:

| Status | Meaning |
|---|---|
| `FOUND` | `points()` are the corners at floor height, `length()` the metres to walk. The line between two points never cuts through a block. |
| `NO_ROUTE` | Everything that can be reached was searched |
| `START_BLOCKED` | Nobody can stand within 6 blocks of the start |
| `GOAL_BLOCKED` | Nobody can stand within `reach` of the goal |
| `TIMED_OUT` | Not ready within `limit`; ask again, what was loaded is kept |

3. `reach` (2.5 blocks by default, 0.5 to 6) is how far from the goal the route may end: use 3 for somebody behind a counter.
4. `RouteOptions.DEFAULT.withGentle(true)` uses only slabs and stairs, no jumps and no drops: for a waiter with a tray.
5. After you paste or change many blocks, call `paths.changed(world, x1, z1, x2, z2)`.

To follow a moving player, ask for a new route only when `nearest(...).offset()` grows past a few blocks, not every tick.

## What counts as walkable

- The player's real size (0.6 x 1.8) against the real collision boxes of every block: full blocks, slabs, stairs, carpets,
  panes, fences, trapdoors, barriers.
- Steps up of one block, when there is room overhead to jump. Drops of at most 3 blocks.
- Wooden and copper doors and fence gates count as open, because a hand can open them. Iron doors do not.
- Never through or into water, lava, fire, cobwebs, powder snow, berry bushes; never onto magma, cactus or campfires.
- No squeezing between two blocks that touch at the corners.
- Paving is cheapest, then sand, then grass (1.8 times), and places next to a wall or an edge cost a little extra, and so does every jump and low step: benches are walked around. So routes
  follow the paths and keep to the middle where there is room. Leaves, barriers, posts and lanterns are a last resort.
- Entities are not obstacles. Ladders, boats and ziplines are not used.

**Closed areas.** Routes never enter the boxes in `path-finder.avoid` (by default the VIP decks, the backstage yard, the main stage with the pit, the
crew lane and the runway: places where NibiruEvents sends guests back) or a core zone tagged
`no-route` (`/nebuniru zone tag <id> no-route`). `RouteOptions.withAvoid(...)` adds boxes for one request.

## How it works

1. Each chunk becomes a small table: every place where a player can stand, its height, the kind of floor and the free room
   in five directions. The main thread only takes a snapshot (at most 1.5 ms per tick); the table is built on a worker thread.
2. After a start the whole site is read slowly, one chunk per tick (`path-finder.warm-up`, about 2 minutes). Until then, a
   route asks for the chunks it needs first. Chunks are loaded asynchronously and never generated.
3. A* runs over the tables between start and goal plus 48 blocks around them, then 160, then 544 if there is no way. A second
   search from the goal finds out quickly when the goal is in a closed room.
4. The result is pulled straight over open ground, with 0.8 of a block kept to the sides where possible, and follows stairs as
   a slope and ledges as a step.
5. Blocks that players place and break are noticed at once. Blocks set by plugins are picked up by a second look at the chunks
   under a route, at most every 2 minutes.

## Timings

Measured on the copy of the live world on 2026-12-13 (2295 chunks, 370,000 places to stand), on a test host that was busy with
other work (load 35 to 40). All of it on the worker thread:

| From | To | Walk | Search |
|---|---|---:|---:|
| Entrance (-277, -223) | eMagie stand (124, 36) | 491 m | 88 ms |
| eMagie stand | Beraria (-277, -144) | 466 m | 116 ms |
| eMagie stand | Food Corner (-123, -170) | 338 m | 120 ms |
| Spawn | Lunapark (-203, -213) | 316 m | 27 ms |
| eMagie stand | Central Stage (192, -150) | 208 m | 16 ms |
| eMagie stand | OPA! stand | 46 m | 0.7 ms |
| Next to Hype Play (100, 60) | Its upper floor (128, 85, 62), up the stairs | 76 m | 9 ms |

## Commands (`nibiru.admin`)

| Command | What it does |
|---|---|
| `/nebuniru path <x y z>` | Route from you to a place, drawn as green dust for 20 seconds, with its length and timings |
| `/nebuniru path <x y z> <x y z>` | Route between two places; also from the console |
| `/nebuniru path` | Size of the map in memory, the last search, and the main thread's share |
