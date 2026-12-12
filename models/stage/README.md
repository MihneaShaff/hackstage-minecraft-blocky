# NEBUNIRU main stage

Run `python3 models/stage/make.py` with NumPy and Pillow. It generates 36 standalone models and their previews, reloads each exported file, checks the bounds and overlapping faces in the rest pose, and runs bbkit lint. The screen art also goes through lint frame by frame.

Copy only the `.bbmodel` files to `plugins/BetterModel/models/`. Include BetterModel's generated assets and texture metadata in the merged client pack. Face north (−Z, BetterModel yaw 180°). Anchor at bottom centre except for the line arrays and banners, which hang from top centre. The flag pole runs along one edge of the flag’s footprint. Bone names begin with the model ID.

| Model | W × H × D in blocks | Cubes | Bones | Animations | Use |
|---|---|---:|---:|---|---|
| `stage_screen_main` | 24 × 12 × 1 | 34 | 6 | idle, bars, wave, strobe, drop, off | Video wall |
| `stage_screen_side` | 10 × 14 × 1 | 20 | 6 | idle, bars, wave, strobe, drop, off | Portrait wing screen |
| `stage_logo` | 18 × 5 × 1 | 70 | 1 | — | Neon header |
| `stage_planet` | 12 × 11 × 9 | 54 | 2 | idle | Floating mascot |
| `stage_desk_light` | 4 × 1.5 × 1.5 | 32 | 1 | — | Front of house · operator at −Z |
| `stage_desk_sound` | 4 × 1.5 × 1.5 | 30 | 1 | — | Front of house · operator at −Z |
| `stage_dj_booth` | 7 × 3 × 3 | 45 | 1 | — | Decks · DJ at +Z |
| `stage_linearray` | 2 × 8 × 2 | 52 | 1 | — | Hang above audience |
| `stage_delay_array` | 1.5 × 4 × 1.5 | 28 | 1 | — | Hang above audience |
| `stage_sub` | 3 × 2 × 2 | 15 | 1 | — | Dual front-loaded sub |
| `stage_monitor` | 1.5 × 1 × 1 | 5 | 1 | — | Stage lip · aim at DJ |
| `stage_banner_a` | 3 × 9 × 0.25 | 4 | 2 | idle | Hang from truss |
| `stage_banner_b` | 3 × 9 × 0.25 | 4 | 2 | idle | Hang from truss |
| `stage_banner_c` | 3 × 9 × 0.25 | 4 | 2 | idle | Hang from truss |
| `stage_flag` | 2 × 5 × 0.25 | 6 | 4 | idle | Base of pole |
| `stage_placard_1` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · MAMĂ, SUNT BINE! |
| `stage_placard_2` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · UNDE-I BAIA? |
| `stage_placard_3` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · ÎNCĂ UNA! |
| `stage_placard_4` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · N-AM VOCE! |
| `stage_placard_5` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · DĂ-I BAS! |
| `stage_placard_6` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · MI-E FOAME! |
| `stage_placard_7` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · CÂNT PE MUT |
| `stage_placard_8` | 1.5 × 2 × 0.25 | 2 | 1 | — | Crowd · ȘI EU SUNT DJ! |
| `stage_rack` | 1 × 2 × 1 | 26 | 1 | — | Amp rack |
| `stage_flightcase` | 1.5 × 1 × 1 | 20 | 1 | — | Road case |
| `stage_spot` | 1 × 2 × 1.5 | 13 | 1 | — | Follow spot |
| `stage_mirror` | 2 × 2 × 1 | 24 | 1 | — | Dressing room vanity |
| `stage_wardrobe` | 2 × 2 × 1 | 22 | 1 | — | Costume rail |
| `stage_photowall` | 8 × 4 × 1 | 9 | 1 | — | Photo call |
| `stage_golfcart` | 2 × 2 × 3.5 | 36 | 1 | — | Crew transport |
| `stage_head` | 1 × 1.125 × 0.90625 | 13 | 3 | idle, sweep, park | Motorised head |
| `stage_laser` | 1 × 0.625 × 0.875 | 9 | 1 | — | Laser projector |
| `stage_flame` | 0.75 × 1 × 0.75 | 8 | 1 | — | Vertical effect · warm trim |
| `stage_co2` | 0.75 × 1 × 0.75 | 9 | 1 | — | Vertical effect · cold trim |
| `stage_firework` | 1.125 × 0.75 × 0.75 | 17 | 1 | — | Show rack |
| `stage_blinder` | 1.125 × 0.75 × 0.625 | 12 | 1 | — | Four warm lamps |

## Placement and animation

Dimensions are the placement boxes at rest, rounded to the nearest texel. The planet fills its box over an eight-second bob and a gentle turn of the elliptical gold ring. Leave clearance for the swinging fabric, the flag folds and the moving head. Start `idle` on spawn for each moving model.

For NibiruEvents, use the six fixture IDs as the `model` field in `fixtures.yml`. On the moving head set `animations: {"on": idle, sweep: sweep, "off": park}`. The pan and tilt loops run for eight and four seconds respectively. Park holds the lowered pose. The five other bodies are static. The plugin supplies all beams and effects.

## Video walls

Play exactly one loop at a time. Both aspect ratios use the same cue names.

- `idle` shows the bobbing planet and NEBUNIRU wordmark.
- `bars` animates the equaliser.
- `wave` moves the reflection under the sunset.
- `strobe` flashes once per second. Use `off` for a dark panel.
- `drop` pulses “SĂRIȚI!” over a spinning burst.

BetterModel 3.9.0 reads position, rotation and scale channels. Its raw keyframe enum has no visibility channel. Each screen has a dark cabinet and five single-face layers. Scale keys leave the selected layer at normal size and halve only the Z coordinate of the others about the cabinet centre. That puts them behind the opaque front. In `off` all five retract. The small fixed depth differences give the logo priority even before a cue starts.

The animation itself runs on the client. The embedded PNG stacks four square frames above one another and keeps a single square UV space. BetterModel's `BlueprintTexture.isAnimatedTexture` detects the height ratio and `toMcmeta` emits the animation metadata with `frame_time` set to five ticks and interpolation disabled. This costs six bones per wall regardless of the frame count. Switching cues does not rewind the texture clock.

Use `light=15` in the generator. bbkit writes `light_emission: 15` on the individual cubes and BetterModel carries it into item-model JSON. The jar also recognises emissive textures and the `_e` suffix. Per-cube emission lets the metal and luminous parts share an atlas. It does not illuminate adjacent blocks.

For spectators 90 blocks away, set BetterModel `max-sight: 128` and give the screens and mascot a matching viewer radius in the placing plugin (NibiruProps `view: 128`). Check server and client view distances too. The default `max-sight: -1` follows server view distance. A shorter tracker radius can hide a wall entirely, and a shorter animation range can freeze cue changes.

## Previews

![Stage models arranged at the same scale on a sample riser](preview/lineup.png)

The riser and support rails in this arrangement are for scale only. The block build supplies its own structure.

[Wall cues](preview/video.png) · [Wing cues](preview/wings.png) · [Mascot](preview/stage_planet.png) · [Marquee](preview/stage_logo.png) · [Booth](preview/stage_dj_booth.png) · [DJ view](preview/stage_dj_booth_scale.png) · [Audio](preview/audio.png) · [Cloth](preview/textiles.png) · [Crowd](preview/crowd.png) · [Backstage](preview/backstage.png) · [Fixtures](preview/fixtures.png)

Each model also has a second angle with bbkit’s scale figure in `preview/<id>_scale.png`. Video contact sheets show the first texture frame of each cue.
