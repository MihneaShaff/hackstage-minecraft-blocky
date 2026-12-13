# Living zones: NPCs, scenes and zone intros

Every zone of the site has something going on. When a player arrives, they get a short intro showing what happens there. After it, NPCs keep the place busy. At the stand-up corner a comedian tells jokes and the audience laughs. At the Food Corner the grill man shouts about his mici. At the Arena the crowd jumps.

Code: `ro.nibiru.events.life` (`LifeService`, `LifeSpec`, `IntroPlayer`, `CameraPath`, `Animations`) · Config: `plugins/NibiruEvents/life.yml`.

## What a player sees

1. **The intro.** It plays on the first visit, or on the first visit each day (`repeat`), and lasts about 7 seconds:
   - a title and subtitle with the zone's name;
   - narration lines in the action bar;
   - a camera flight around the place.

   During the flight the player is in spectator mode and looks through an invisible camera that glides along a smooth curve. **SHIFT skips the flight.** Afterwards they get their position and game mode back.
2. **The scene.** The zone's NPCs play a short scene in a loop: lines in speech bubbles, gestures (jump, clap, dance, eat, bow…), sounds and particles. When an intro starts, the zone's scene restarts from the beginning, so the newcomer sees it whole.
3. **Talking to NPCs.** Right-click an NPC that has `talk:` lines and it answers with one of them. NPCs also turn their head toward a player standing close by.

Notes:
- `/ne intro off` turns intros off for that player; `/ne intro on` turns them back on.
- Players in creative or spectator (builders) never get intros.
- The way back is also saved on the player. A crash or a disconnect in the middle of a flight can't leave anyone stuck in spectator: they are put back the next time they join.

## How it works

- **NPCs** are *mannequins*: player-shaped entities from Minecraft 26.x, with no AI and no entry in the player list.
  - They are invulnerable, they don't collide, and they are never saved with the world.
  - They exist only while a player is within `view-distance` (64 blocks) of the zone, so zones nobody is in cost nothing.
- **Skins** come from 25 original 64×64 textures. Each bundled NPC has a `skin` and a `model` in `life.yml`. If omitted, the role (or NPC id) and id select a consistent outfit and arm width. Full texture keys and the old `slim` flag still work.
- **Speech** uses one text display per speaker. A new line updates it and renews its lifetime. The first row clears the name tag at 2.62 blocks above the feet. Other active speakers within six blocks in the same scene reserve separate height bands. The scale is 0.62, with a 124-pixel line width and up to three short rows. Opacity and the background fade over eight ticks. The display is removed at 76 ticks or when the area unloads. Keep each line within three rows of 20 characters to avoid an ellipsis.
- **Intro triggers:**
  - `trigger.zone`: entering a zone of ours (`zones.yml`) or of NibiruCore (for example `arena`, `foodcourt`);
  - `trigger.radius`: coming within that many blocks of the zone's centre.

## `life.yml`

```yaml
settings:
  intros: true          # zone intros on/off for everyone
  intro-camera: true    # false = only the title and the narration, no camera flight

areas:
  standup:
    name: "Coltul de Stand-up"
    center: standup_stage           # anchor (zones.yml) or NibiruCore point (/wp)
    at: [-212.5, 80, -152.5, -90]   # fallback [x, y, z, yaw] when the anchor/point doesn't exist
    trigger: {radius: 12}           # and/or {zone: arena}
    view-distance: 64
    intro:
      repeat: daily                 # once | daily | always (always = at most every 10 min)
      title: "<#ffd05a><b>Stand-up</b></#ffd05a>"
      subtitle: "<gray>Glume de buzunar, aplauze sincere</gray>"
      sound: "minecraft:ui.toast.in"
      lines:
        - {at: 1s, text: "<white>Open mic in fiecare seara.</white>"}
      camera:                       # keyframes; offsets [right, up, forward] from the centre
        - {at: 0s, offset: [5, 3, -6], look: [0, 1.5, 3]}
        - {at: 6s, offset: [-4, 2.5, -4], look: [0, 1.8, 3]}
    npcs:
      comedian:
        offset: [0, 0, 3]           # [right, up, forward] from the centre, in the centre's yaw
        look-at: [0, 1.6, -3]       # point the NPC faces (default: the centre)
        name: "<#ffd05a>Ionut Gluma</#ffd05a>"
        show-name: true
        skin: artist_1              # short id under nibiru:entity/npc/
        model: wide                 # wide or slim
        item: "minecraft:lightning_rod"   # main hand; "minecraft:paper@nibiru:prop/ticket" = custom item model
        offhand: ""
        head: ""                    # helmet slot, e.g. minecraft:leather_helmet
        pose: standing              # standing | sneaking | sleeping | swimming ...
        talk: ["Ai bilet de VIP? Si eu. La autobuz."]
    scene:
      every: 24s                    # loop length
      beats:
        - {at: 0s, npc: comedian, say: "Stiti de ce n-am cort?", anim: swing}
        - {at: 5s, npc: "audience*", say: "HAHAHA", anim: clap, sound: "minecraft:entity.villager.celebrate"}
```

- **Directions.** "Forward" is the centre's yaw. For zones that use a festival point, that is the way a player faces after teleporting there, into the attraction. For brand corners the anchor faces the visitors, so forward is in front of the stand.
- **`npc` in a beat:**
  - one id;
  - `prefix*` for a group (`fan*`, `audience*`);
  - `*` for every NPC of the zone.
- **`anim`:** `swing`, `wave`, `jump`, `cheer`, `clap`, `dance`, `sneak`, `spin`, `eat`, `nod`, `bow`.
- **`particle`:** a Bukkit particle without extra data (`NOTE`, `HEART`, `END_ROD`, `HAPPY_VILLAGER`…).

### Dancing on the beat (`groove`) and zone lights (`lights`)

```yaml
    groove: {bpm: 124, npcs: [dj, "dancer*"]}       # who dances, and how fast
    lights: {targets: [disco], colors: [blue, green, red], radius: 22, every: 8s, swing: 25}
```

- **`groove`:** the selected NPCs (`*`, an id, or `prefix*`) dance continuously while the zone is spawned. The beat comes from the clock (`bpm`, 40 to 200, default 120), so every dancer stays in time without a music track. Each dancer gets one of four styles from its id (hop and arm swing, knee bounce, fist pump, side sway); an id starting with `dj` nods and works the decks. A dancer that is talking pauses; grooving NPCs don't turn to look at guests. Scene beats still work on them (`say`, `particle`), but keep `anim` for the others.
- **`lights`:** fixture ids or groups from `fixtures.yml`, lit only for non-spectator players within `radius` blocks of the centre (the fixture's own viewer list, nobody else sees the beam). Every `every` (at least 2s) the colours rotate one step across the fixtures and each head sweeps `swing` degrees left and right around the yaw it has in `fixtures.yml`. With no one near, the lights go off. Colours are the [stage colour names](STAGE-FX.md) or `#rrggbb`.

### Silent disco

The `silentdisco` zone sits on NibiruCore's silent disco floor (glass ring of radius 10 around 78, 82; DJ booth at z 69..71), with the anchor `silent_disco` (78.5, 80, 82.5, yaw 180, facing the booth):

- **DJ Nibi** behind the decks at offset [0, 1, 13] (on the booth floor), red headphones, nodding on the beat.
- **Six dancers** on the glass, each wearing headphones in the colour of the channel they listen to: blue, green or red. They dance at 124 BPM in four styles, so the floor is never in sync, which is the joke of a silent disco.
- **The host** by the rack at offset [12, 0, 0], holding green headphones, inviting guests to pick a channel.
- **Four moving heads** (`disco-ne`, `disco-nw`, `disco-se`, `disco-sw`, group `disco`, model `fx_moving_head`) on the four corner speaker stacks, 4.1 blocks up, aimed at the centre. Only players within 22 blocks see them; they cycle blue, green and red and sweep every 8 seconds.
- **Headphones** are item models `nibiru:cosmetic/headphones_blue|green|red` (`minecraft:paper@nibiru:cosmetic/headphones_<colour>` in `life.yml`): a graphite band over two glowing cups, 16x16 textures in `resourcepack/assets/nibiru/textures/item/cosmetic/`. Worn on the head they sit over the ears; any plugin can give them as items.

## Zones in the default file

The default file has 104 NPCs in 38 ordinary areas, plus 13 customers in the separate `food-row` overlay. Each has a visible name and three or four click replies. The original areas include the entrance, Arena A, stand-up, Food Corner, Beer Garden, Hype Play, Silent Disco, Lunapark, the beach, Space Theatre, Planets, sports and the five [brand corners](ACTIVATIONS.md).

### Ambient cast added on 2026-12-13

The 21 new areas add 42 people. Each pair has a short exchange. They are seen from 36 blocks (`view-distance`) and start their scene when a player comes within 14 blocks (`trigger: {radius: 14}`). They have no intro or game action. Each of the five older brand corners also gains a spectator, bringing the addition to **47 people**. The first click line doubles as a nearby greeting. References to dawn, the programme, the wheel and food are scripted. The dialogue system does not query the clock or the running show.

| Area | New NPCs / new scenes | Cast and scene IDs |
|---|---:|---|
| North beach | 6 / 3 | Doru and Mira build a castle (`nord-castel`). Vera and Gelu wave at the wheel (`nord-terasa`). Mimi and Vivi take a fish portrait (`nord-ponton`). |
| West beach | 4 / 2 | Sandu and Lili spot a runaway float (`vest-foisor`). Nea Fir Intins and Ica catch a slipper (`vest-ponton`). |
| Southwest and west of the boulevard | 4 / 2 | DJ Sambure and Costel take requests (`sud-vest-radio`). Nelu and Maricica haggle over boiled corn (`sud-porumb`). |
| South beach | 4 / 2 | Titi and Dora argue about sunscreen (`sud-umbra`). Bibi and Nicu juggle summer snacks (`sud-bar`). |
| East beach by the plaza | 2 / 1 | DJ Felie and Ina mix a citrus request (`est-radio`). |
| Food boulevard | 6 / 3 | Gica and Ana order a small bite (`bulevard-foame`). Radu and Didi review lunch (`bulevard-critic`). Tavi and Lia look for the right striped towel (`bulevard-livrare`). |
| Shop forecourt | 2 / 1 | Iris frames a selfie while Dad holds both bags (`shop-poze`). |
| Brand plaza | 6 / 3 | Pufi and Beni bank a bubble (`plaza-bule`). Dan and Lulu open an eMagie parcel (`plaza-colete`). Nina and Oana photograph fruit (`plaza-poze`). |
| Skatepark | 4 / 2 | Dinu and Oana applaud a turn (`tribuna-skate`). Ion and Nela time a jump (`tribuna-sud`). Both pairs stand on the east terraces. |
| Zipline tower | 2 / 1 | Bia tries to persuade Vali to go up (`turn-curaj`). They stay east of the stairs. |
| Big Top | 2 / 1 | Teo and his mother count hoops east of the mast (`circ-public`). |
| Original stands | 5 / 0 | Suciu, Fina, Riri, Puiu and Marcel answer the existing hosts in `corner-bulbuc`, `corner-transilvampira`, `corner-emagie`, `corner-ladita` and `corner-opa`. They use the outer edge of the crowd rectangle. |

The old beach, dome, sports courts and burger queue also have reply beats. The two lifeguards use a flute note as a whistle. The overlay file `venue-staff.yml` adds dialogue to the dome host, comedy club cast and trampoline spectator, keeping their original homes and registration.

**Fixed before going live (06:20).** The first version of these 21 areas had no `trigger`, and `LifeSpec` never starts an area without a radius or a zone, so they would have stood still. Each now has `trigger: {radius: 14}`, and `tools/validate_life.py` fails on any area without a trigger. Seen on the test server, a copy of the live map:

| | |
|---|---|
| ![Doru and Mira at the sand castle](img/resort/life_castel.jpg) | ![Gica and Ana on the food boulevard](img/resort/life_foame.jpg) |
| ![Pufi and Beni at the brand plaza](img/resort/life_bule.jpg) | ![Dana on the skate stands](img/resort/life_skate.jpg) |

Run `python3 tools/validate_life.py` with PyYAML installed, then `python3 tools/check_texts.py`. The first checks the default cast and the three edited staff sections, including duplicate keys, selectors, skin files, bubble length, repeated lines, home spacing and courier conflicts. It compares new placements with layout points, models, activity boxes and clear strips surveyed in the generators. Revisit those strips when the coast or buildings change. After merging both YAML files with server overrides, use `/ne life check` with the overlays active. In the client check the west lookout roof, seated pair on the sand, sightlines from the skate seats and the two eMagie locations.

## Placement and movement

Run `/ne life check` after a site paste, an overlay build or a change to an anchor. It lists missing centres, invalid configured homes, bad active positions and blocked route segments, including the return home. It can load chunks. A flagged home still needs attention even when the actor found a safe nearby position.

Each actor needs a solid top surface with dry, unobstructed feet and head space across its width. A blocked spawn tries the nearest available block centre within four blocks along each horizontal axis and one level vertically. If none works, the actor stays absent and retries. The live world takes precedence over the planned positions.

Write `path: [[5, 0, 18]]` for a single waypoint. Each triple is right, up and forward from the area centre, like `offset`. Keep each leg level and at most eight blocks long. Staff pause at stops and return home. Each short movement checks the intervening blocks and nearby cast members. A blocked actor waits. Omit `path` for a fixed role. Actors turn to visible guests within four blocks. Those with `talk` lines can greet guests every 30 seconds. A new line replaces the existing bubble and renews its lifetime.

## Cast audit

The audit compared all 51 original homes against the generated site using the shipped anchors and fallback coordinates. The original scenes used gestures and jumps without walking routes. That revision had 49 actors and five short patrols, before Silent Disco and the ambient expansion. Six more staff appear with the [central](CENTRAL-STAGE.md) and [VIP](VIP.md) overlays, including two walking bartenders. Run the live check for local anchor overrides and subsequent builds.

| Area | Finding and change |
|---|---|
| Entrance | Both controllers and fans stood short of the gate. Moved them into a check and queue, with a separate directions attendant. |
| Arena | Fan 4 occupied iron bars. The loose group also used the control booth footprint. Removed fan 5, formed two pairs clear of FOH and gave security a short patrol. |
| Stand-up | Audience 1 stood in a fern. Moved the listener, removed the fourth extra and kept the comedian and two other listeners. The corner uses `standup_stage` beside the Beer Garden. |
| Food Corner | The chef intersected a fence and the bread seller stood on litter. Moved both back a row and kept the three customers. |
| Beer Garden | Friends were scattered and one wore the bartender skin. Grouped all three, moved the bartender to the counter and gave the waiter a table route. |
| Hype Play | The DJ, host and three dancers were away from the hall. Placed the DJ and a pair near the dance pad and the host on the entrance approach. |
| Lunapark | The barker and children had clear homes. Added a parent to the queue. |
| Beach | Both sunbathers, the lifeguard and volley player 2 lacked support at the configured height. Moved inland, kept one beach spectator, paired the two players and set a shoreline watch route. |
| Space Theatre | Both viewers were sleeping. They now look up at the show. The guide stays in place. |
| Planets and sports | The astronomer and photographer, two players and coach had clear positions and relevant partners. Kept their homes. |
| Brand corners | The OPA photographer straddled a polished tuff and glass wall. Moved the actor clear. The Bulbuc promoter, Transilvampira banker, eMagie courier and Ladita cashier had clear footprints, including across block seams. |

## Placing things in-game (admin)

| Command | What it does |
|---|---|
| `/ne life list` | Zones, NPC count, whether they are active, and zones without a position |
| `/ne life intro <zone>` | Play a zone's intro for yourself (`… text` = without the camera) |
| `/ne life place <zone> <npc>` | Move an NPC to where you stand, facing where you look; saved to `life.yml` or `venue-staff.yml` for overlay staff. Recheck the route after moving |
| `/ne life respawn <zone>` | Respawn a zone's NPCs |
| `/ne anchor set <anchor>` | Move a zone centre (for example `standup_stage`) |
| `/ne intro on\|off` | Players: zone intros on or off for yourself |

## Operators: NPCs that do the action

The organizers' rule: wherever a player right-clicks to do something, they click a person, never the air. Every action that used to start on an invisible click box with a floating label now starts on an **operator**: an NPC who stands there, turns to the player, has a name tag, says 3 to 6 `talk` lines to passers-by (one every 30 seconds, in turn) and a line when the action starts. Things you can see stay clickable as they were: chairs, tables, kiosk screens, game machines, targets, the zipline harness, the football benches.

**How it works.** An operator is an area of `life.yml` under `operators:` (same format as `areas:`), plus two NPC keys: `start` (said when the action starts) and `closed` (said while the system is closed). The system that owns the action registers a *duty* for the area in code (`LifeService.duty(area, npc, Duty)`):

- **present:** the NPC exists only while its system is there (the ride is loaded, the overlay is built, the tower is pasted). Otherwise as every life NPC: a mannequin that exists only while a player is within `view-distance`, never saved in the world, placed on a free floor block (`/ne life check`).
- **open:** false makes the NPC say its `closed` line (a closed ride). The action still runs, so the action bar says why.
- **use:** the action. When it starts, the NPC says `start`; when it is refused (busy, too far), the action bar explains and the NPC stays quiet.
- **label:** the old floating text, now over the NPC's head (2.5 blocks up, under the speech bubble).

A click counts from up to 6 blocks. Analytics: `npc.operator` with `zona`, `npc`, `pornit`.

| Operator | Where (world) | Who | What a click does |
|---|---|---|---|
| `op-carousel` | west of the arch, -205.5 80 -224.5 | Tanti Lili Calut (`parent_2`) | boards the carousel |
| `op-drop` | west of the arch, -227.5 80 -246.5 | Costel Gravitatie (`security_1`) | boards the drop tower |
| `op-bumper` | west of the arch, -187.5 80 -211.5 | Ionel Volan (`teen_3`) | gives a bumper car |
| `op-coaster` | south of the east arch, -171.5 80 -253.5 | Dorel Looping (`coach_1`) | boards the roller coaster |
| `op-swing` | west of the arch, -129.5 80 -234.5 | Gica Lantisor (`staff_2`) | boards the swing ride |
| `op-rink` | west of the north gate, -270.5 80 -90.5 | Roxana Rotila (`teen_4`) | gives skates; a skater who clicks gives them back |
| `op-zip-beach` | beach tower launch deck, 204.5 104 259.5 | Sorin Ham (`lifeguard_1`) | sends the player down the beach line |
| `op-zip-west` | west tower deck corner, -144.5 97 -81.5 | Vali Cablu (`security_1`) | sends the player down the west line |
| `op-zip-east` | east tower deck corner, 122.5 99 -183.5 | Marcel Coarda (`coach_1`) | sends the player down the east line |
| `op-fair-balloons` | behind the east end of the counter, 183.5 80 250.5 | Nea Fane Balon (`waiter_1`) | starts a balloon round (the counter still takes the shots) |
| `op-fair-striker` | east of the pad, 181.5 80 282.5 | Gigi Ciocan (`parent_1`) | starts a high striker round |
| `op-sports-football` | north of the pitch, -90.5 80 -159.5 | Arbitrul Fluieras (`coach_1`) | puts the player in the smaller team, or takes them out |
| `op-sports-basketball` | outside the court's north gate, -95.5 80 -137.5 | Cosmin Cos (`teen_1`) | starts the basketball duel |
| `op-chess` | west of the board, 91.5 80 80.5 | Nea Rege (`artist_1`) | seats the player on the free side; seated: leave or resign |
| `op-hypeplay` | behind the prize desk, 129.5 80 97.5 | Pusa Premiu (`staff_2`) | balance, daily cap and the tournament board in chat |

Existing NPCs that took over the action of a click box next to them:

| NPC | Where | What a click does now |
|---|---|---|
| Brand promoters (`corner-*` in `areas:`: Bianca Bulbuc, Contele Dobanda, Curierul Magic, Lidia Ladita, Olga OPA!) | brand corners | starts the stand's game or menu ([ACTIVATIONS.md](ACTIVATIONS.md)); the stand's click box is gone where a promoter stands |
| Bartenders (`vip-west`, `vip-east`, `beraria-bars` in venue-staff.yml) | VIP decks, Beraria | opens the menu of the nearest bar; the bar click boxes are gone |
| The cook of each Food Corner stall | Food Corner | the order window; the ten boxes over each counter are gone |
| Food boulevard staff | restaurants | hand over a waiting tray or the number (the box over the pass is gone; the pass counter block still works) |
| Bogdan de la placi | skatepark shop | the shop, with a spoken line; the counter box is gone |

The Ferris wheel needs no attendant: players board by standing in its lit zone, and Nea Volt at the control desk (a visible model) answers clicks ([RIDES.md](RIDES.md#the-ferris-wheel)); its entrance keeps only the floating label, without a click box. Not changed here: Arena A and Your Show (the stage agent), the NEBUNIRU Shop and its wheel (the shop agent), the FOH crew doors and consoles at Arena A, the whack-a-mole cabinets and the props chairs (visible things).

**Placing.** Move an operator to where you stand with `/ne life place op-carousel attendant`. On a server whose `life.yml` has no `operators:` section, the command first copies the shipped entry, then saves the new position under `operators.op-carousel`. An operator that does not fit on its spot stands on the nearest free block and logs `Operatorul ... nu incape` once.

**Install (config merges).** A new jar never overwrites the server's configs:
1. `life.yml`: nothing to do. Operators missing from the server copy come from the jar. To change one, copy its entry from the jar's `life.yml` under `operators:`; `off: true` turns it off.
2. `fair.yml`: the boards still say "Click dreapta pe tejghea", "Click dreapta pe tinta" and "Sus, click dreapta pe ham:". Replace them with "Vorbeste cu Nea Fane", "Vorbeste cu Gigi Ciocan" and "Sus, vorbeste cu Sorin:", as in the jar.
3. `activations.yml`: a custom `command-hint` that says "Click pe stand" should say "Click pe gazda standului".
4. `rides.yml`, `ziplines.yml`, `venue-staff.yml`, `hypeplay.yml`: no change.
5. Then `/ne reload` and `/ne life check`.


**Checked in the game on 2026-12-13 (07:05), on a copy of the live map.** The five ride operators first stood at `x = 2`, inside the leg of each ride's entrance arch, so the arch caught the click (and on the carousel the horses swept through Tanti Lili). They now stand on the other side of the entrance, away from the exit: carousel, swing ride, bumper cars and rink at `x = -4`, drop tower at `x = -6`. Nea Rege (chess) was inside a column and moved one block forward (`[2.5, 0, 7.5]`). Clicking Tanti Lili as a non-op adventure player seats you and starts the carousel.

| | |
|---|---|
| ![Gica Lantisor at the swing ride](img/resort/op_swing.jpg) | ![Costel Gravitatie at the drop tower](img/resort/op_drop.jpg) |
| ![On the carousel after clicking Tanti Lili](img/resort/op_carousel_ride.jpg) | ![The Bulbuc pavilion game, started at its host](img/resort/plaza_bulbuc.jpg) |

## Analytics

| `event` | `props` |
|---|---|
| `zona.intro` | `zona`, `camera` |
| `npc.vorbit` | `zona`, `npc` (a player talked to an NPC) |
| `npc.operator` | `zona`, `npc`, `pornit` (a player clicked an operator; `pornit` = the action started) |

## Cast and pack installation

![The festival cast](img/npc/cast.png)

| Arms | Skin IDs |
|---|---|
| Wide | `staff_1`, `waiter_1`, `security_1`, `chef_1`, `lifeguard_1`, `coach_1`, `artist_1`, `parent_1`, `kid_1`, `teen_1`, `teen_3`, `transilvampira`, `emagie` |
| Slim | `staff_2`, `waiter_2`, `bartender_1`, `dj_1`, `artist_2`, `parent_2`, `kid_2`, `teen_2`, `teen_4`, `bulbuc`, `ladita`, `opa` |

Run `python tools/make_npc_skins.py` with Pillow and NumPy to regenerate the sheet and `resourcepack/assets/nibiru/textures/entity/npc/`. Build and serve the updated pack or merge it with ItemsAdder. Paper 26.3 applies the body texture and arm model through a resolvable profile skin patch. No skin uploads are needed. An unavailable API leaves the default profile and logs a warning once. Clients need the current pack to see the cast.

Merge existing server-side edits to `life.yml` before reloading. The supplied Romanian dialogue uses plain letters. The shared formatter also converts older Romanian messages, including stage command replies. The [Core and UI handoff](EY-DIACRITICS.md) lists text owned by ey.
