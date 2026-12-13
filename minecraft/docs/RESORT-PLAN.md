# NEBUNIRU resort: plan of the big update (2026-12-13)

The shared contract for everyone, people and agents, who works on this update. What is on the server now **stays as it is**;
everything here is added on top. Change this file in the same commit if you change something others rely on.

## Words in the game
1. The place is **NEBUNIRU, a resort** (`statiune`). Never "festival", never "NIBIRU" or "Beach, Please!" in anything a player sees:
   chat, signs, menus, screens, models, NPC lines, the website, command help. Code names (`ro.nibiru`, `/ne`, file names) stay.
2. **No diacritics** in anything a player sees, in Romanian or English. Write `statiune`, `masinute`, `kurtos`.
3. Texts in Romanian and English where the module already has both; otherwise Romanian.
4. Brands, shops and artists are **caricatures with their own logo and colours**. No real logo, no copied artwork, no real artist name.

## Look
[TEXTURE-STYLE.md](TEXTURE-STYLE.md) and the rules in [models/README.md](../models/README.md) are binding: 16 texels per block, 3-5 tones per
colour, hard pixels, light from above, nothing thinner than 1 unit. `tools/bbkit.py` must report 0 rule breaks. Bright and playful,
not grey. Blocks carry the architecture, models carry what blocks can't show.

## Land
World coordinates, inclusive. Players stand at y 80 (the ground block is y 79), one block = 1 m, north = -Z, sea to the east.
The site on the server is X -343..420, Z -285..230. Beyond it is void, and that is where we grow.

| Box | X | Z | Owner |
|---|---|---|---|
| Food boulevard, 10 restaurants | -90..110 | 236..372 | food |
| NEBUNIRU Shop with IRL Rewards | 114..160 | 236..296 | shop |
| Games corner and zipline tower | 164..230 | 236..296 | rides |
| Busculada, bumper car game ([BUMPER-GAME.md](BUMPER-GAME.md)) | -137..-94 | -277..-245 | rides |
| Big hammer at the Lunapark | -239..-230 | -222..-209 | rides |
| Brand plaza | 114..230 | 300..372 | brands |
| Skatepark, around the bowl at 128 140 | 95..185 | 124..228 | skate |
| Promenade that links Hype Play with the new district | 188..200 | 130..235 | coast |
| Beach street between the arena and the district | -100..186 | 191..235, outside the skatepark | coast |
| Beach and shallow sea on **all** sides, and the streets between the boxes above | the rest outside the site | | coast |

The zipline from the games corner flies south along X 206..208 and lands on the beach: keep X 206..208 free above y 88 from Z 264 to 400, and
X 200..214, Z 373..414 free of buildings ([ZIPLINES.md](ZIPLINES.md)).

Nobody writes blocks outside their box. Existing venues inside the site belong to overlays with a saved original
([STAGE-OVERLAY.md](STAGE-OVERLAY.md), `plugins/NibiruEvents/data/`): don't paste over them and never regenerate the whole site on the server.

## How a building gets into the world
- Blocks come from a generator class in `plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen/resort/`, one class or package per
  box, registered in `GenCommand`, so `/nebuniru gen <box> paste` builds it with a backup. Generators are free of Bukkit calls and can be
  previewed offline. Connect panes, bars, fences, walls and stairs in the generator.
- Models come from `models/<pack>/make.py` through `tools/bbkit.py`.
- What code needs to know goes to `layouts/<box>.json`, absolute world coordinates:

```json
{
  "models":  [{"id": "food_kiosk", "at": [12.5, 80, 250.5], "yaw": 180}],
  "points":  {"minedonalds.kiosk.1": [12.5, 80, 250.5, 180]},
  "boxes":   {"minedonalds.inside": [0, 80, 240, 20, 90, 258]}
}
```
  Yaw is where the front looks: 0 south, 90 west, 180 north, -90 east. Point names are lowercase with dots.

## Interfaces between plugins
All in the core API (`plugins/nibiru-core/api`, 0.4.4), each with a `find()` that is empty while its plugin is missing:

| Interface | What | Kept by |
|---|---|---|
| `menu.Menus` | Full-screen pages in the style of the main menu | NibiruUI |
| `points.PointsBank` | Balance, earning with the daily cap, spending once per order, refunds | NibiruEvents |
| `reward.Rewards` | What a player owns, shown in `/inventar` | NibiruShop |
| `path.PathFinder` | A walkable route around walls, for couriers and waiters | NibiruCore, written with the courier game |

Card pictures: `plugins/nibiru-ui/art/cards/<art>.png`, 48 x 48, hard pixels.

## Who writes what
| Part | Models and buildings | Code |
|---|---|---|
| Coast, colour, sunrise sky with ships | `gen/resort/Coast`, `models/sky` | recolour command in NibiruCore |
| Food boulevard | `gen/resort/food`, `models/food10`, `layouts/food.json` | `plugins/nibiru-food` |
| NEBUNIRU Shop, merch, IRL Rewards, `/inventar` | `gen/resort/shop`, `models/shop`, `layouts/shop.json` | `plugins/nibiru-shop` |
| Skatepark | `gen/resort/skate`, `models/skate`, `layouts/skate.json` | `plugins/nibiru-skate` |
| Brand plaza and new brand identities | `gen/resort/brands`, `models/brands`, `layouts/brands.json` | NibiruEvents |
| eMagie parcels | `models/courier` | `plugins/nibiru-courier` |
| Lunapark rides | `models/rides` | NibiruEvents `rides` |
| Busculada and the big hammer | `gen/resort/lunapark`, `models/busculada`, `models/fair`, `layouts/lunapark.json` | NibiruEvents `rides`, `fair` |
| Stage programme, sponsored moments, your own show | | NibiruEvents, NibiruUI |
| Menus, sky in the menus, `/warp` | `plugins/nibiru-ui/art` | NibiruUI |
| Big Top and quiet zones | `models/circus`, `models/decor` | `plugins/nibiru-circus` |

## Working rules
For new experiences, the [shared Claude Code and Codex skill](../../.claude/skills/nebuniru-experience/SKILL.md) maps each brief to the relevant guides, plugins and playtests.

1. Your own worktree and branch, small commits, push the branch. Only the coordinator merges to `main` and touches the live server.
2. `git fetch` and merge `origin/main` before you finish: teammates push there all day.
3. No Java on the team's Mac: Gradle, test servers and clients run on the host through `tools/rt` (run it without arguments for help).
   The test slots are shared: plan your checks, then `rt rig up`, look, `rt rig down`. Never hold one while you write code.
4. Every change ships with its doc in `docs/` in the same commit. The coordinator writes `TIMELINE.md` and `docs/SERVER.md`.
5. Done means played: built, tested, seen in the real client on 26.4, with screenshots.
