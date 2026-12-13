# NibiruProps

Puts the models from [`models/`](../../models) into the resort world: furniture, plants, signs, the Ferris wheel and the entrance gates. It is a NibiruCore module (`props`). The models are drawn by BetterModel 3.9 or newer.

## Build

```sh
JAVA_HOME=/opt/homebrew/opt/openjdk@25 ./gradlew build
```

The jar is `build/libs/NibiruProps-0.1.0.jar`. BetterModel is read from `~/.t3/userdata/attachments/nibiru-ui/BetterModel-3.9.0-paper.jar`; use `-PbetterModelJar=<path>` for another place. The `.bbmodel` files must be in BetterModel's `models` folder on the server.

## First use

`props.yml` starts empty, so installing the plugin changes nothing.

1. `/nibiru props plan` lists the shipped layout by group and names the spots that are taken in the live world.
2. `/nibiru props plan apply beach` places one group. `/nibiru props plan apply` places everything that is missing.
3. `/nibiru props swap wheel`, then `gate1` and `gate2`, replaces the block-built landmarks.

## Commands

All of them need `nibiru.admin`.

| `/nibiru props …` | What it does |
|---|---|
| `place <model>` | Places a model on the block you look at, facing you |
| `remove` | Removes the nearest prop within 8 blocks |
| `list` | Counts by group, and the 10 nearest props |
| `move` | Moves the nearest prop to where you stand |
| `move <dx> <dy> <dz>` | Nudges it |
| `turn <degrees>` | Turns it clockwise |
| `reload` | Reads `props.yml` again |
| `plan` / `plan apply [group]` | Compares the shipped layout with the world / places what is missing |
| `swap` / `unswap <wheel\|gate1\|gate2>` | Model instead of blocks / the blocks back |

## props.yml

In the module folder of NibiruCore. Commands rewrite it, so comments in it are lost.

```yaml
world: world
props:
  - {id: beach-lounger-1, model: fur_lounger, x: 270.5, y: 80, z: 5, yaw: -90, scale: 1, seats: auto}
```

- `yaw`: where the front looks. 0 south, 90 west, 180 north, -90 east.
- `animation`: optional. Without it, `idle` plays when the model has one. `none` plays nothing.
- `solid`: optional barrier blocks. `true` uses the footprint in `models.yml`, `[width, height, depth]` sets your own.
- `seats`: `auto`, or `none` to switch sitting off.

Models are sent as packets to nearby players only. The world never stores them, so a crash cannot leave copies behind. Barrier blocks are real: `barriers.txt` lists the ones this plugin placed, and only those are ever removed. They only go into air.

A model that BetterModel does not know gives one warning in the console and is skipped.

## Sitting

Right-click a seat to sit, sneak to get up. You return to where you stood. If there is no floor there, you get a free spot next to the seat. Seat positions are in [`models.yml`](src/main/resources/models.yml), taken from the model READMEs.

The Ferris wheel takes passengers too. Right-click its foot to board the lowest gondola with a free seat. The seat follows the moving gondola 20 times a second. Sneaking out at any height puts you back on the ground.

## The shipped layout

120 props in [`layout.yml`](src/main/resources/layout.yml):

| Group | Props | Where |
|---|---:|---|
| `beach` | 37 | Sunbeds, parasols, chairs, lifeguards, flamingos, palms and dune plants, plus two mascots by the PLAJA logo |
| `food` | 18 | Stalls, menus, bins and picnic tables in the Crescent and along the northern stall street |
| `bar` | 12 | Three high tables with stools by the eastern stall row |
| `chill` | 17 | DJ booth, speakers, sofas, beanbags and festoons on the lawn north of the arena |
| `arrows` | 7 | Junctions between the zones |
| `green` | 29 | Lavender, oleanders, palms, vines and other plants on lawns and path edges |

The resort update took some of these spots. Run `plan` first and skip the groups it reports as taken. The `wheel` swap is replaced by `/ne rides swap wheel`: use only one of them.

The spots come from the world generator, not from guesses. The tests run `SiteBuilder`, which builds the same 1,799,051 blocks as the live ground, and check every prop against it:

- it stands on a solid block inside the ground, and vines hang under one
- none of its cubes is inside a generated block, and no two props overlap
- all 20 places in the `/meniu` guide can still be walked to from the entrance along a lane three blocks wide

The sign arrows have no text. That is how the model is made.

## Swapping the wheel and the gates

`swap/<id>.txt` in the jar lists the exact blocks of each landmark: 1,022 for the wheel and 980 for each gate. The list comes from running only that landmark's generator method. The floor is not part of it.

1. `swap` compares each listed block with the world. Blocks that a builder has changed are left alone and counted in the reply.
2. The rest are saved with their exact state to `swap/<id>.txt` in the module folder, and the file is read back to check it.
3. Only then are those blocks cleared and the model placed. The gate's old lettering is hidden, because the model has its own.

`unswap` puts every saved block and the lettering back, then renames the file to `<id>.restored.txt`. Anything built in those exact cells in the meantime is overwritten.

- After `/nibiru gen site paste` the old blocks are back inside the model. Run `unswap` and `swap` again.
- The model gates and wheel have no collision. Players can walk through the gate pylons.
- After changing the generator, run `./gradlew test -PwriteSwaps` to write new lists. A normal build fails while they are out of date.
