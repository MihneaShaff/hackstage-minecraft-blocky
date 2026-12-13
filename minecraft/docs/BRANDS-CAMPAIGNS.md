# Brands, campaigns and analytics

The commercial side of the platform. Brands run **campaigns**: goals for players, paid out in rewards. Each campaign is measured so we can report back to the brand.

Code: `SimpleBrandService`, `SimpleCampaignService`, `JsonlAnalyticsService` · API: `BrandService`, `CampaignService`, `AnalyticsService`.

> The examples use **fictional brands** (`demo-energy`, `demo-bank`). Add real brand names or logos only once the brand has agreed.

## `brands.yml`

```yaml
brands:
  demo-energy:
    name: "Demo Energy"
    color: "#ffd166"          # used in countdowns and messages
    logo-glyph: ""      # character in the nibiru:logos font (resource pack)
```

## `campaigns.yml`

```yaml
campaigns:
  demo-energy-summer:
    brand: demo-energy
    name: "Demo Energy: Summer on Nibiru"
    starts: "2026-01-01T00:00"      # config timezone, or explicit offset
    ends: "2027-12-31T23:59"
    objectives:                      # ALL must be done to complete the campaign
      - id: lounge
        type: VISIT_ZONE
        target: demo-energy-lounge   # zone id
        description: "Visit the Demo Energy Lounge"
      - id: reveal
        type: ATTEND_EVENT
        target: artist-reveal-demo   # event id
        description: "Be there for the surprise artist reveal"
      - id: cans
        type: COLLECT
        target: demo-energy-can
        amount: 5
        description: "Find 5 hidden cans around Nibiru"
    rewards:                         # granted once, on completion
      - type: MESSAGE
        value: "<gold>Well done, <player>!</gold>"
      - type: COSMETIC
        value: "nibiru:cosmetic/demo_cap"     # item model from the resource pack
      - type: COMMAND
        value: "give {player} minecraft:cake"
```

### Objective types

| Type | Reported by | `target` |
|---|---|---|
| `VISIT_ZONE` | core (entering a zone) | zone id |
| `ATTEND_EVENT` | core (present in the venue while the event is LIVE) | event id |
| `INTERACT` | brand activations ([ACTIVATIONS.md](ACTIVATIONS.md), target = activation id), brand plugins, NPCs | free id |
| `COLLECT` | brand plugins / scavenger hunts | free id |
| `CUSTOM` | anything else | free id |

Other plugins report progress with:

```java
NibiruEvents.api().campaigns().progress(player, ObjectiveType.COLLECT, "demo-energy-can");
```

Players check their progress with `/ne progress`. Progress is saved to `plugins/NibiruEvents/data/campaign-progress.yml` every 5 minutes and on shutdown. A database is on the roadmap. Listen to `CampaignCompleteEvent` for custom payouts.

## Analytics

Every measurement is one JSON line in `plugins/NibiruEvents/analytics/YYYY-MM-DD.jsonl`, written off the main thread. A line looks like this:

```json
{"ts":"2027-07-17T18:00:03Z","event":"eveniment.prezenta","player":"<uuid>","props":{"eveniment":"artist-reveal-demo","rulare":"premiere"}}
```

| `event` | When | `props` |
|---|---|---|
| `zona.intrare` / `zona.iesire` | entering or leaving a zone | `zona`, plus `secunde` on exit (**dwell time**) |
| `eveniment.stare` | any event state change | `eveniment`, `rulare`, `stare` |
| `eveniment.prezenta` | first time a player is seen at a LIVE run | `eveniment`, `rulare` |
| `eveniment.final` | run ended or cancelled | `eveniment`, `rulare`, `stare`, `prezenta` (unique attendees) |
| `show.pornit` / `show.final` | playback started / finished | `show`, `start` / `sarite` (skipped cues) |
| `campanie.progres` / `campanie.completa` | objective progress / campaign done | `campanie`, `obiectiv`, `valoare` / `brand` |
| `pack.status` | resource pack accepted, declined or failed | `status` |

The event names and keys are in Romanian, because that's how the code writes them. Treat them as stable identifiers.

**What a brand report can say:** unique visitors to their zone, average dwell time, attendance per show run, campaign completion funnel (how many players finished each objective), and rewards granted. JSONL loads straight into pandas, BigQuery or Excel (Power Query).

> Player UUIDs are personal data under GDPR. Reports to brands should be aggregated, never per player.
