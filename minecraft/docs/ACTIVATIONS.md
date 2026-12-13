# Brand activations

The brand corners each have a stand with a short mini-game, under a minute long. Players earn **NIBIRU points** ([POINTS.md](POINTS.md)), which they can later exchange on the website for ticket discounts or free tickets.

Code: `ro.nibiru.events.activation` (`ActivationService`, `Activation`, `Games`) · Config: `plugins/NibiruEvents/activations.yml`.

## Parody brands

The real festival has corners for partner brands. We may not use their names or logos without their agreement, so the corners use **parody brands** (`brands.yml`, ids `demo-*`):

| Corner | Parody brand | Game |
|---|---|---|
| Soft drink | Bulbuc Cola (`demo-bulbuc`) | Banda cu bule (`conveyor`) |
| Bank | Banca Transilvampira (`demo-transilvampira`) | Aur la miezul noptii (`vault`) |
| Online shop | eMagie (`demo-emagie`) | Curierul magic (`dispatch`) |
| Supermarket | Ladita (`demo-ladita`) | Turnul pietei (`stack`) |
| Phones | OPA! (`demo-opa`) | Studio OPA! (`studio`) |

The names are proposals and the organizers decide the final ones. Change live labels in `brands.yml`. To rename printed artwork, edit the generator below and rebuild the art and models. Logos are our own drawings (`screens/brands/<id>.png`), never the real ones.

Each corner has:
- the stand: a prop, a sign, and the click area (only where no promoter stands: the corner promoters of `life.yml` run the game, see [ZONE-LIFE.md](ZONE-LIFE.md#operators-npcs-that-do-the-action));
- a promoter NPC ([ZONE-LIFE.md](ZONE-LIFE.md));
- a small LED screen ([SCREENS.md](SCREENS.md)).

## Booths and screens

![Logo, game, points and win artwork for the five booths](img/brand-loops.png)

| Booth | Original emblem | Dressing |
|---|---|---|
| Bulbuc | Mint soda flask and bubbles | Twin bottles under a striped shade |
| Transilvampira | Lavender winged vault and fangs | Safe and twin lit towers |
| eMagie | Apricot parcel with a spark | Stacks of taped parcels |
| Ladita | Lime fruit in a wooden crate | Market canopy and produce boxes |
| OPA! | Pink camera with a star flash | Camera and twin studio light strips |

Each counter has a logo wall, roof sign, flags and illuminated side boxes. Copy the [festival models](../models/festival/README.md) into BetterModel and regenerate the merged resource pack. Without BetterModel the click areas, item props, signs, map screens and games still work.

### The booth stays put (0.8.6)

Every second the plugin checks each stand: it builds it when a player comes near and removes it when nobody is left. It builds a stand again only when one of its own pieces is gone. A stand with a promoter has two pieces (sign and item prop, no click box, since the promoter takes the click). A stand without one has three. Up to 0.8.5 the check expected three pieces from every stand, so the five booths with a promoter were torn down and rebuilt every second. Players saw the big booth model vanish for one frame about once a second, with the small map screen showing through. Rule and test: `ActivationService.Stand.rebuild`, `StandTest`.

Every model the events plugin places (booths, stage kit, venues, fixtures) also keeps its live model when it is placed again with the same model, spot and facing (`Placement.same`, `PlacementTest`). Only a different model or spot makes a new one, so placing the same piece twice can't make it blink.

The 3×2 screens loop through three illustrated slides, eight seconds each. The decorative pixel tile carries no link. Both faces use the same maps with reversed rear column order. A positive result in a signature game shows the win artwork for three seconds, including during points cooldowns. The entrance screen also shows the brands on both sides.

For an existing server, merge `screens.yml`, `activations.yml`, `brands.yml` and `life.yml` and check the five anchors. Keep the centre of the bottom row one block above and one behind the stand. Leave room for the wall two blocks behind the anchor and the rear frames three blocks behind it. Use a cardinal yaw. The plugin extracts missing images to `screens/brands/` without overwriting local edits. Run `/ne reload` after replacing art.

To regenerate, run `python tools/make_brand_art.py` and then `python models/festival/make.py`. Each logo starts as a 24-pixel badge, exported at 192 pixels. The screens double each 192×128 slide to 384×256 without smoothing.

## How a play goes

1. The stand appears when a player is within 48 blocks: a sign with the brand, the game and the points, plus the prop.
2. **Clicking the promoter** (Bianca Bulbuc, Contele Dobanda, Curierul Magic, Lidia Ladita, Olga OPA!) starts the game for that player; a stand without a promoter in `life.yml` still takes the click itself. Private game controls appear for the player. Others see the booth effects and get a busy message if they click.
3. The game reports a score from 0 to 1 and the player gets `points × score`, at least 1 point for a positive result.
4. Moving more than 12 blocks away, or leaving the server, ends the game with 0.
5. A finished game with a score above 0 also counts for campaigns: `INTERACT`, target = activation id ([BRANDS-CAMPAIGNS.md](BRANDS-CAMPAIGNS.md)).

**Limits** (anti-farming):
- `cooldown` between two paid plays;
- `daily-limit` paid plays per day at that stand;
- the global `points.daily-cap`.

After a limit, players can keep playing for fun, without points.

## The games

See [Brand Quest](BRAND-EXPERIENCES.md) for all five current games, directions, payout rules and organizer reports. The older types below remain available for custom configurations.

| `type` | Game | Parameters |
|---|---|---|
| `clicker` | After 3-2-1, click the stand `clicks` times in `time`. On success: a fizz fountain in the brand's colour. | `clicks` (20), `time` (8s), `verb`, `game-item` |
| `reaction` | `rounds` rounds: the screen says "get ready", then flashes `cue`; click within `window`. Clicking early loses the round. Shows the reaction time. | `rounds` (5), `window` (0.8s), `cue` |
| `memory` | Products light up in order; click them in the same order. Each round adds one, from `start` to `max`. | `start` (3), `max` (6), `products`, `slots` (offsets) |
| `safe` | 3 dials (right click +1, left click −1) and DESCHIDE. Each try shows ▲ ▼ ✔ per digit. Fewer tries = more points. | `attempts` (6), `time` (90s) |
| `catch` | Packages pop up on `spots` for `window`; click them before they vanish. Gold ones count 3. | `time` (20s), `window` (1.2s), `goal` (12), `spots` |

## `activations.yml`

```yaml
points:
  unit: "puncte"
  daily-cap: 300
  link-code-minutes: 10

settings:
  view-distance: 48
  leave-distance: 12

activations:
  bulbuc-shake:
    type: conveyor
    name: "Banda cu bule"
    sign: route_bulbuc
    slogan: "Bule la fiecare pas!"
    brand: demo-bulbuc
    anchor: brand_bulbuc          # zones.yml; the anchor faces the visitors
    offset: [0, 0, 0]             # [right, up, forward]
    prop: "minecraft:honey_bottle"   # item on the stand; "item@nibiru:model" for a custom model
    points: 30                    # for a perfect result
    cooldown: 10m
    daily-limit: 3
    how-to:                       # sent to the player at the start (MiniMessage)
      - "Prinde sticla plina la mijloc. Evita sticla goala!"
```

## Placing the corners

The anchors `brand_bulbuc`, `brand_transilvampira`, `brand_emagie`, `brand_ladita` and `brand_opa` sit on open paving by main paths (positions and reasons in [Brand Quest](BRAND-EXPERIENCES.md#walking-route)). To move a stand:
1. Stand where it should be, **facing the visitors**.
2. Run `/ne brands move <name> here`. The stand, its sign, its screen and its promoter follow, and the new spot is checked.
3. `/ne brands check` lists blocked floor, scenery in the game or crowd area and a missing walking route, with coordinates.

## A stand that opens another menu (0.7.12)

With `command`, a click on the stand runs that command as the player instead of starting the game. eMagie uses it for the delivery tours ([COURIER.md](COURIER.md)); the sorting game is a button in that menu.

```yaml
    command: "nebuniru courier"
    command-plugin: NibiruCourier          # only while this plugin runs; otherwise the stand starts its own game
    command-title: "Devino curier!"        # on the stand's sign instead of the game's name
    command-hint: "Click: ia colete si du-le prin statiune"
```

`/ne play <id>` (everybody, standing at the stand) starts the stand's own game, with the usual limits.

## Commands

All but the first are for admins.

| Command | What it does |
|---|---|
| `/ne play <id>` | Play the game of the stand you are standing at |
| `/ne activation list` | Activations, type, points, missing anchors, who is playing |
| `/ne activation test <id>` | Start a game for yourself |
| `/ne activation reset <player>` | Clear a player's cooldowns and daily counts |

## Analytics

| `event` | `props` |
|---|---|
| `activare.start` | `activare`, `brand` |
| `activare.final` | `activare`, `brand`, `scor` (0 to 1), `puncte`, `secunde` (length of the round), `complet` (finished, not abandoned), `nume` |
| `activare.impresie` | `activare`, `brand`: a player came within 10 blocks of the stand (once per visit) |
| `activare.vizita` | `activare`, `brand`, `secunde`: the player walked away; time spent near the stand |
| `brand.quest` | `brand`, `activare`, `nume`: this round completed the player's Brand Quest |
| `puncte.castig` | `sursa`, `cerut`, `primit` |

Per brand, these give the [campaign report](BRAND-REPORTS.md) (`/ne report`): plays, unique players, dwell time, completion rate, scores, points, peak hours, Brand Quest completions and impressions. Reports to brands stay aggregated (GDPR), except the top 5, which shows player names: share that part only with the players' agreement.
