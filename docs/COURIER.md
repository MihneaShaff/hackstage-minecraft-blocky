# eMagie deliveries

A game on foot through the whole resort. At the eMagie stand the player takes parcels into a delivery backpack and brings them to people all over the map, led by a stream of sparks that only they see. Plugin `plugins/nibiru-courier`, core module `courier`.

| The dispatcher at the stand | The menu |
|---|---|
| ![](img/courier/stand.jpg) | ![](img/courier/menu.jpg) |
| **On the way** | **Delivered** |
| ![](img/courier/start.jpg) | ![](img/courier/delivered.jpg) |

## How it plays

1. Click the dispatcher **Viorica Viteza** or the eMagie stand. The menu shows the four tours and what each can still pay today.
2. Pick a tour. The backpack appears on the player's back, for everybody around.
3. Follow the sparks. The action bar shows who is next, the metres left, the time and the parcel count. Within 120 blocks an arrow floats over the person's head.
4. Walk up to the person, or click them. The parcel lands at their side and they say something. The sparks turn to the next one.
5. After the last parcel the points arrive, all at once.

| Tour | Parcels | What is different | Most points |
|---|---:|---|---:|
| Tura usoara | 1 | Close to the stand | 9 |
| Tura normala | 3 | Through the whole resort | 25 |
| Tura express | 5 | One clock for all five | 47 |
| Colet fragil | 2 | Three knocks and it breaks: a jump is one, a fall of 2 blocks is one, of 3 blocks two | 22 |

The older sorting game (`emagie-flash-deals`) is still there as the button **Sortarea coletelor** in the same menu.

## Points

- Every delivered parcel pays, also when the tour is stopped halfway. The bonus for a whole tour only when it is complete.
- **Tip**: full at a run (5 m/s along the route), nothing at half that speed.
- **Combo**: quick deliveries in a row pay 1, 2, then 3 extra.
- A teleport, a warp from the menu, flying for a second, dying or reconnecting cancels tip and combo. The tour goes on and the parcels still pay.
- Points go through `PointsBank` as `courier.<tour>`, so the resort's daily cap counts too. Each tour pays 2 or 3 times a day (`daily`), after that it is for fun.
- **Cei mai rapizi azi**: the best five per tour, by average speed, because everybody gets other addresses. Only complete tours on foot.

## The trail

The route comes from the [path finder](PATHFINDER.md): it goes where a player can walk, around walls and fences, up stairs and through doors. The sparks run on that line for the next 26 metres, a hand above the floor.

- A spark always ends at the next corner, stair or ledge of the route, so no spark takes a short cut through a wall.
- More than 5 blocks off the trail, or on another floor, for 0.7 seconds: a new route from where the player is. The old one stays until the new one is there.
- Not walkable right now (in the pool, on a ride, in the air): the bar says `intoarce-te pe alee` and it tries again every 2.5 seconds.
- The fragile tour asks for a *gentle* route: no jumps and no drops.

| Around a wall: the person is 11 m away, the trail is 27 m long | Through a door |
|---|---|
| ![](img/courier/around-the-wall.jpg) | ![](img/courier/door.jpg) |
| **Up the stairs of Hype Play** | **Into the new district** |
| ![](img/courier/stairs.jpg) | ![](img/courier/shop.jpg) |

(The hut and the people called "Test" stood only in the test world.)

## What can go wrong on the way

| What | What happens |
|---|---|
| `Renunt la tura` in the menu, `/nebuniru courier stop` | Delivered parcels are paid, the backpack goes |
| Death | The tour goes on after the respawn. A fragile parcel breaks |
| Leaving the server | The tour waits 5 minutes (`reconnect-minutes`). Later than that, delivered parcels are paid at the next join |
| Teleport or warp | New route from there, no speed bonus |
| A zone intro or a cinematic takes the camera | The tour and its clocks wait, the tip stays |
| Another world | The trail waits until the player is back |
| Reload or restart | Every tour ends, delivered parcels are paid |
| The path finder finds no way to somebody | Somebody else gets the parcel, chosen before the tour starts |
| No BetterModel, or the models are missing | Everything works without the backpack; the log says which model |

## Addresses

`plugins/NibiruCore/modules/courier/courier.yml`, written on the first start. 42 people in all zones, 7 of them in the new district, with the cast of [ZONE-LIFE.md](ZONE-LIFE.md) as skins.

```yaml
addresses:
  costel:
    name: "Nea Costel"
    place: "Intrare"
    at: [-289.5, 80, -241.5, 40]     # x, y, z, where they look
    skin: staff_1
    wait: "Aici, la bratari!"         # when the courier comes close
    thanks: "In sfarsit, bratari noi. Astea vechi ma strang!"
    late: "Am imbatranit asteptand. Uite, am barba!"
```

**A new address, about 2 minutes:**
1. Add the entry, with any `at`.
2. `/nebuniru courier reload`, then stand on the spot, look where the person should look: `/nebuniru courier place <id>`.
3. `/nebuniru courier check`. It walks from the stand to everybody and back, and once more the gentle way. Red means nobody gets sent there.

The same check runs by itself a minute after the start. Player texts: no diacritics, lines up to 62 characters (a test looks at both).

## Commands

| Command | Who | What |
|---|---|---|
| `/nebuniru courier` | everybody | The menu. Tours start only at the stand |
| `/nebuniru courier stop` / `top` | everybody | Stop the tour / the fastest of the day |
| `/nebuniru courier check` / `list` / `reload` | `nibiru.courier.admin` | Walk every address on paper / show them / read the file again |
| `/nebuniru courier place <id>` / `depot here` | admin | Move an address / the dispatcher to where you stand |
| `/nebuniru courier tp <id>` | admin | Go to an address |
| `/nebuniru courier start <tour> [ids]` | admin | Start from anywhere, with chosen addresses |
| `/nebuniru courier status` | admin | Who is on a tour, and the corners of their route |

## Parts

- **Menu**: `Menus` of the core (NibiruUI, cards `courier_easy`, `courier_normal`, `courier_express`, `courier_fragile`). Without it, the same page as one of Minecraft's own windows.
- **Stand**: `command` in [activations.yml](ACTIVATIONS.md#a-stand-that-opens-another-menu-0712) sends the click on the eMagie stand here.
- **Models**: [models/courier](../models/courier/README.md), through BetterModel.
- **Telemetry**: `courier.start` (tour, metres), `courier.delivery` (tour, address, metres, seconds), `courier.finish` (tour, end, delivered, points, seconds, on_foot).
- **Saved**: daily counts in the core's player data (namespace `courier`), the list of the day in `best.yml` next to `courier.yml`.
- **Build**: `./gradlew build` in `plugins/nibiru-courier`, against the core next door.

## Played

In the real 26.4 client on a copy of the live map with the new district, on 13 December 2026. The player was steered by a script that walks the corners of the route, with the keys a person would use.

| Tour | Stops | Way | Time | Points |
|---|---|---:|---:|---:|
| Usoara | Nea Costel at the entrance, across the whole map | 515 m | 1:48 | 9 |
| Normala | labirint, linistita, galileo | 435 m | 1:49 | 16 |
| Normala | opa, hanorak, taquito | 297 m | 1:00 | daily limit reached |
| Express | opa, hanorak, contor, taquito, ronel | 489 m | 1:39 of 2:54 | 47, the most |
| Fragil | opa, hype | 106 m | 0:32 | 20 |

Also seen: a broken fragile parcel, death and respawn, a teleport, flying, stopping from the menu, the daily limit, and a client that left and came back within the 5 minutes (backpack, parcel and trail return, the bonus is gone).

`/nebuniru courier check` walks 126 routes in 10 seconds: **42 of 42 addresses** can be reached and left again.

## Deploy (0.1.1 on top of what is live)

1. Jars: `NibiruCore-0.5.1.jar` (path finder walks around benches and kerbs) and `NibiruCourier-0.1.1.jar` (another floor is off the trail, the parcel lands beside the person); remove 0.5.0 and 0.1.0.
2. In `plugins/NibiruCore/modules/courier/courier.yml`, set `hanorak` to `at: [143.5, 80, 241.5, 180]` (a file already on the server is never overwritten).
3. Restart, then `/nebuniru courier check`: it should say 42 of 42.
