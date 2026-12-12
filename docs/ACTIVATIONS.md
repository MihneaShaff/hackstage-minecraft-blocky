# Brand activations

The brand corners each have a stand with a short mini-game, under a minute long. Players earn **NIBIRU points** ([POINTS.md](POINTS.md)), which they can later exchange on the website for ticket discounts or free tickets.

Code: `ro.nibiru.events.activation` (`ActivationService`, `Activation`, `Games`) · Config: `plugins/NibiruEvents/activations.yml`.

## Parody brands

The real festival has corners for partner brands. We may not use their names or logos without their agreement, so the corners use **parody brands** (`brands.yml`, ids `demo-*`):

| Corner | Parody brand | Game |
|---|---|---|
| soft drink | **Bulbuc Cola** (`demo-bulbuc`) | *Agită sticla!* (`clicker`) |
| bank | **Banca Transilvampira** (`demo-transilvampira`) | *Seiful cu colți* (`safe`) |
| online shop | **eMagie** (`demo-emagie`) | *Oferte fulger* (`catch`) |
| supermarket | **Lădița** (`demo-ladita`) | *Lista de cumpărături* (`memory`) |
| phones | **OPA!** (`demo-opa`) | *Selfie fulger* (`reaction`) |

The names are proposals and the organizers decide the final ones. Change them in `brands.yml`: the screens, signs and messages follow. Logos are our own drawings (`screens/brands/<id>.png`), never the real ones.

Each corner has:
- the stand: a prop, a sign, and the click area;
- a promoter NPC ([ZONE-LIFE.md](ZONE-LIFE.md));
- a small LED screen ([SCREENS.md](SCREENS.md)).

## How a play goes

1. The stand appears when a player is within 48 blocks: a sign with the brand, the game and the points, plus the prop.
2. **Clicking the stand** starts the game for that player. Others can watch; anyone else who clicks is told who is playing.
3. The game reports a score from 0 to 1 and the player gets `points × score`, at least 1 point for any result.
4. Moving more than 12 blocks away, or leaving the server, ends the game with 0.
5. A finished game with a score above 0 also counts for campaigns: `INTERACT`, target = activation id ([BRANDS-CAMPAIGNS.md](BRANDS-CAMPAIGNS.md)).

**Limits** (anti-farming):
- `cooldown` between two paid plays;
- `daily-limit` paid plays per day at that stand;
- the global `points.daily-cap`.

After a limit, players can keep playing for fun, without points.

## The games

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
    type: clicker
    name: "Agită sticla!"
    brand: demo-bulbuc
    anchor: brand_bulbuc          # zones.yml; the anchor faces the visitors
    offset: [0, 0, 0]             # [right, up, forward]
    prop: "minecraft:honey_bottle"   # item on the stand; "item@nibiru:model" for a custom model
    points: 30                    # for a perfect result
    cooldown: 10m
    daily-limit: 3
    how-to:                       # sent to the player at the start (MiniMessage)
      - "<white>Agită sticla:</white> <gray>click pe stand de 20 de ori în 8 secunde.</gray>"
    clicks: 20                    # game parameters
    time: 8s
```

## Placing the corners

The anchors `brand_bulbuc`, `brand_transilvampira`, `brand_emagie`, `brand_ladita` and `brand_opa` are **provisional** (next to Food Corner, the entrance, Hype Play, the Crescent and the selfie wall). To move a stand:
1. Stand where it should be, **facing the visitors**.
2. Run `/ne anchor set brand_<name>`. The stand, its screen and its promoter follow.

## Commands (admin)

| Command | What it does |
|---|---|
| `/ne activation list` | Activations, type, points, missing anchors, who is playing |
| `/ne activation test <id>` | Start a game for yourself |
| `/ne activation reset <player>` | Clear a player's cooldowns and daily counts |

## Analytics

| `event` | `props` |
|---|---|
| `activare.start` | `activare`, `brand` |
| `activare.final` | `activare`, `brand`, `scor`, `puncte` |
| `puncte.castig` | `sursa`, `cerut`, `primit` |

Per brand, these give the brand report: plays, unique players, average score, and points given. Reports to brands stay aggregated (GDPR).
