# Beraria (zone C)

The beer garden in zone C now has a program: three alcohol-free bars with free orders, a small acoustic stage where a house band plays a looping set, tidy picnic tables players can sit at, hay-bale lounges with seated guests, high tables and a lit entrance arch. It is an overlay of NibiruEvents, like [Central Stage](CENTRAL-STAGE.md) and the [VIP lounges](VIP.md). ey's build in NibiruCore (`FoodCourt.beerGarden`) does not change. `/ne beraria restore` puts his garden back exactly as it was.

![Layout, top view](img/beraria/layout.png)

![The garden](img/beraria/scene.png)

| Stage and dance floor | Bars |
|---|---|
| ![Stage](img/beraria/stage.png) | ![Bars](img/beraria/bars.png) |

## Commands

| Command | What |
|---|---|
| `/ne beraria build` | Backs up the garden to `data/venues/beraria.gz`, places the blocks, spawns the models and starts the crew. |
| `/ne beraria status` | Shows whether the overlay is live and whether the plan changed since the build. |
| `/ne beraria restore` | Restores the backup, removes the models and NPCs and closes the bars. |

The overlay never writes a block with an inventory or block-entity data (barrels, campfires, signs and so on). `VenueOverlay` refuses to overwrite those, on build and on restore. If the plan changes after a build (a new version of the plugin), `status` reports `Planul s-a schimbat`. Run `restore` and then `build` again.

## What is where

All positions are in ey's garden: deck x -286..-228, z -176..-114 with an inlay border. The hall north of z -179 (barrel counter, kegs, the BERARIA text) and ey's string-light posts on the two border rows stay untouched. His 99 picnic tables and parasols inside the border are cleared and come back on restore. The plan is `venue/BerariaPlan.java`.

| Area | Where | What |
|---|---|---|
| Bars | north edge, centred on x -262, -248, -234 (counter row z -172) | Bar Halba, Limonaderie, Fresh si ceai rece. Each has a seven-block counter, a back wall, a floor for the bartender and a `beraria_bar_<id>` model (lit name sign, valance, festoon bulbs, taps or jars, menu board with prices). Right click the bartender behind the counter to order (no click box over the counter). |
| Bar forecourt | packed mud, z -171..-168 | The NPC queues, with a walk down to the tables (x -250..-246). |
| Stage | west edge, riser x -284..-279, z -151..-139, standing level y 81 | Wooden riser with a glowing front edge, stairs at both ends, a dark back wall with froglight caps and a `beraria_backdrop` (curtain of bulbs, BERARIA LIVE sign, truss with two warm spots). Two `beraria_speaker`, two `beraria_mic`, a `beraria_drums` kit with its cymbals moving at 120 BPM. Invisible light blocks warm the band. |
| Dance floor | x -278..-269 in front of the riser | Cherry and spruce squares with froglight studs and lantern posts on the corners. |
| Main aisle | x -268..-229, z -147..-143 | Spruce boardwalk from the arch to the dance floor, lantern posts every six blocks. |
| Picnic tables | 26 tables in rows around the aisles | Slab top, stair benches north and south, a `beraria_parasol`. Every bench block is a seat: right click to sit, facing the table. SHIFT to stand up. |
| Lounges | 10 stump tables with four hay bales | Seated guests on the bales, parasol on top. |
| High tables | 6, near the bars | Fence leg and trapdoor top. Guests stand at them with a drink. |
| Greenery | azalea hedge on the west and south edges, 12 moss planters | Breaks for the stage and the south walkway. |
| Arch | east border, z -149..-141 | Dark oak posts with froglight caps, hanging lanterns and a double-sided `beraria_arch` sign with bulbs. |

Everything stays below ey's festoon beads (they sag to y 84.2). The test and the preview check that no block and no model touches a bead.

## Bars and the menu (beraria.yml)

```yaml
menu:
  - "halba | bere0 | Bere fara alcool | 15 lei"
  - "limonada | limonada | Limonada clasica | 14 lei"
  - "fresh | cola | Bulbuc Cola | 10 lei"
```

- **Row format:** `bar | id | display name | fictional price lei`. Bars are `halba`, `limonada` and `fresh`, with one to four drinks each.
- **Ids:** they pick the glass sprite (`nibiru:drink/<id>`). Allowed ids: `bere0`, `radler0`, `apa`, `limonada`, `menta`, `zmeura`, `portocale`, `mere`, `ceai`, `cola`.
- **Alcohol-free only.** A name with a wine, spirit or cocktail word is refused. A beer or radler must say `fara alcool`.
- **Brands:** only fictional `demo-*` ones (Bulbuc Cola is `demo-bulbuc`).

**How an order works:**
1. Right click a bartender. The menu of the nearest bar, a one-row menu, with the drinks centred.
2. Left click a drink. The player gets a drinkable item (drink animation, a little food).
3. The bartender line and a receipt (`platit 0 lei`) go to chat.

**Limits:** one drink every 20 seconds and 12 a day (`data/beraria/limits.yml`, Romania time). The player must stay within 6 blocks of the counter. The first drink at each bar each day gives 1 NIBIRU point.

If `beraria.yml` has an error, the bars stay closed and the console says why. The rest of the overlay still works.

## The house band

The band plays an original folk-pop tune in G at 120 BPM: 16 bars (verse G D Em C, chorus C G D Em), then two bars of applause, a 36-second loop (`venue/BandSet.java`).

- **Instruments:** flute melody (with a bell doubling in the chorus), strummed guitar chords, bass on root and fifth, bass drum, snare, hi-hat, and a snare fill at the end of each half.
- **Clock-driven:** the step is `epochMillis / 250 ms`, so every listener hears the same bar and the NPC groove (`bpm: 120`) dances on the same beat. Late steps are skipped, never played in a burst.
- **Audience only:** sounds (category `RECORDS`), note particles over the singer, guitarist and drummer, and two warm dust beams from the backdrop spots go to players within 48 blocks of the stage anchor.
- **Scene sync:** at the first note of every song the plugin restarts the band's scene, so the singer's lines, the claps, the cheer on the chorus and the applause land on the music.

## People (venue-staff.yml)

| Area | Centre | Who |
|---|---|---|
| `beraria-band` | `beraria_stage` | Singer Ilinca, guitarist Matei and drummer Sergiu (named, with mic, guitar and sticks), five dancers grooving on the floor, three fans who clap, cheer and call for an encore. |
| `beraria-bars` | `beraria_bars` | Three bartenders walking behind their counters, a queue of three at each bar picking up drinks, five guests at the high tables, a waiter. |
| `beraria-guests` | `beraria_stage` | Twelve guests seated on the hay bales, three standing at the picnic tables, a second waiter. |

Every area has an `at` fallback, so the crew works on a server whose `zones.yml` or `venue-staff.yml` predates the Beraria. When the server copy of `venue-staff.yml` has no `beraria-*` section, the plugin uses the sections shipped in the jar. `BerariaTest` checks every home and path the way `/ne life check` does: a full floor under each column of the 0.6-wide footprint, feet and head free, legs of at most 8 blocks on one level. The base `beergarden` cast from `life.yml` (the friends and the waiter in the garden) is checked against the overlay too.

## Models and resource pack

`models/beraria/make.py` writes the nine models, the drink and prop sprites, previews and `docs/img/beraria/lineup.png`. It refuses to save a model in which two cube faces lie in the same plane, point the same way and overlap, because those faces z-fight. `models/beraria/preview.py` renders the plan from the Java code (through `tools/BerariaDump.java`) into `layout.png` and `scene.png`. It also stops if a model would touch one of ey's beads.

![Models](img/beraria/lineup.png)

![Drinks](img/beraria/drinks.png)

**Deploy:**
- Copy `models/beraria/*.bbmodel` flat into `plugins/BetterModel/models/` and reload BetterModel.
- Ship the resource pack (`.\gradlew.bat packZip` or `itemsAdderContents`). The drinks use `items/drink/*.json` and the band's props use `items/prop/{mic,guitar,sticks}.json`.
- Optional: copy the `beraria_stage` and `beraria_bars` anchors from the jar's `zones.yml` into the server's copy. The NPCs, the music and the spot beams follow these anchors; the blocks and models do not, so keep them where they are.

**In-game checks:**
1. Run `/ne beraria build`, then `/ne beraria status`.
2. Run `/ne life check`. It should report 0 problems.
3. Right click each bartender and order a drink.
4. Sit at a picnic bench.
5. Stand by the dance floor for one 36-second loop.
6. Run `/ne beraria restore`.
