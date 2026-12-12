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
    name: "Colțul de Stand-up"
    center: standup_stage           # anchor (zones.yml) or NibiruCore point (/wp)
    at: [-212.5, 80, -152.5, -90]   # fallback [x, y, z, yaw] when the anchor/point doesn't exist
    trigger: {radius: 12}           # and/or {zone: arena}
    view-distance: 64
    intro:
      repeat: daily                 # once | daily | always (always = at most every 10 min)
      title: "<#ffd05a><b>Stand-up</b></#ffd05a>"
      subtitle: "<gray>Glume proaste, aplauze sincere</gray>"
      sound: "minecraft:ui.toast.in"
      lines:
        - {at: 1s, text: "<white>Open mic în fiecare seară.</white>"}
      camera:                       # keyframes; offsets [right, up, forward] from the centre
        - {at: 0s, offset: [5, 3, -6], look: [0, 1.5, 3]}
        - {at: 6s, offset: [-4, 2.5, -4], look: [0, 1.8, 3]}
    npcs:
      comedian:
        offset: [0, 0, 3]           # [right, up, forward] from the centre, in the centre's yaw
        look-at: [0, 1.6, -3]       # point the NPC faces (default: the centre)
        name: "<#ffd05a>Ionuț Glumă</#ffd05a>"
        show-name: true
        skin: artist_1              # short id under nibiru:entity/npc/
        model: wide                 # wide or slim
        item: "minecraft:lightning_rod"   # main hand; "minecraft:paper@nibiru:prop/ticket" = custom item model
        offhand: ""
        head: ""                    # helmet slot, e.g. minecraft:leather_helmet
        pose: standing              # standing | sneaking | sleeping | swimming ...
        talk: ["Ai bilet de VIP? Și eu. La autobuz."]
    scene:
      every: 24s                    # loop length
      beats:
        - {at: 0s, npc: comedian, say: "Știți de ce n-am cort?", anim: swing}
        - {at: 5s, npc: "audience*", say: "HAHAHA", anim: clap, sound: "minecraft:entity.villager.celebrate"}
```

- **Directions.** "Forward" is the centre's yaw. For zones that use a festival point, that is the way a player faces after teleporting there, into the attraction. For brand corners the anchor faces the visitors, so forward is in front of the stand.
- **`npc` in a beat:**
  - one id;
  - `prefix*` for a group (`fan*`, `audience*`);
  - `*` for every NPC of the zone.
- **`anim`:** `swing`, `wave`, `jump`, `cheer`, `clap`, `dance`, `sneak`, `spin`, `eat`, `nod`, `bow`.
- **`particle`:** a Bukkit particle without extra data (`NOTE`, `HEART`, `END_ROD`, `HAPPY_VILLAGER`…).

## Zones in the default file

The entrance, Arena A, stand-up, Food Corner, Beer Garden, Hype Play, Lunapark, the beach, Space Theatre, the Planets and the sports courts. It also has the five brand corners (a promoter NPC each, see [ACTIVATIONS.md](ACTIVATIONS.md)).

> **Provisional:** the NPC positions are estimates from the site map, and the stand-up corner is not on the map yet: its anchor `standup_stage` sits next to the Beer Garden. Check them in-game and move them (below).

## Placing things in-game (admin)

| Command | What it does |
|---|---|
| `/ne life list` | Zones, NPC count, whether they are active, and zones without a position |
| `/ne life intro <zone>` | Play a zone's intro for yourself (`… text` = without the camera) |
| `/ne life place <zone> <npc>` | Move an NPC to where you stand, facing where you look; saved to `life.yml` |
| `/ne life respawn <zone>` | Respawn a zone's NPCs |
| `/ne anchor set <anchor>` | Move a zone centre (for example `standup_stage`) |
| `/ne intro on\|off` | Players: zone intros on or off for yourself |

## Analytics

| `event` | `props` |
|---|---|
| `zona.intro` | `zona`, `camera` |
| `npc.vorbit` | `zona`, `npc` (a player talked to an NPC) |

## Cast and pack installation

![The festival cast](img/npc/cast.png)

| Arms | Skin IDs |
|---|---|
| Wide | `staff_1`, `waiter_1`, `security_1`, `chef_1`, `lifeguard_1`, `coach_1`, `artist_1`, `parent_1`, `kid_1`, `teen_1`, `teen_3`, `transilvampira`, `emagie` |
| Slim | `staff_2`, `waiter_2`, `bartender_1`, `dj_1`, `artist_2`, `parent_2`, `kid_2`, `teen_2`, `teen_4`, `bulbuc`, `ladita`, `opa` |

Run `python tools/make_npc_skins.py` with Pillow and NumPy to regenerate the sheet and `resourcepack/assets/nibiru/textures/entity/npc/`. Build and serve the updated pack or merge it with ItemsAdder. Paper 26.3 applies the body texture and arm model through a resolvable profile skin patch. No skin uploads are needed. An unavailable API leaves the default profile and logs a warning once. Clients need the current pack to see the cast.

Merge existing server-side edits to `life.yml` before reloading. The supplied Romanian dialogue uses plain letters. The shared formatter also converts older Romanian messages, including stage command replies. The [Core and UI handoff](EY-DIACRITICS.md) lists text owned by ey.
