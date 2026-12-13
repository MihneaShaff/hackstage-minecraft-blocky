# Events

An **event** says *what* happens: which show, in which zone, sponsored by whom. Its **runs** say *when*. A single event can have several runs, for example a premiere at 21:00 and a replay the next day for another audience, the way Fortnite repeated its concerts across time zones.

Defined in `plugins/NibiruEvents/events.yml` · code: `SimpleEventService` · API: `EventService`.

## Lifecycle

```mermaid
stateDiagram-v2
    [*] --> SCHEDULED
    SCHEDULED --> WARMUP: startsAt − warmup
    WARMUP --> LIVE: startsAt
    LIVE --> ENDED: startsAt + show duration
    SCHEDULED --> CANCELLED: /ne event cancel
    WARMUP --> CANCELLED
    LIVE --> CANCELLED
```

| State | What happens |
|---|---|
| `SCHEDULED` | Nothing visible yet. |
| `WARMUP` | A chat announcement goes to everyone (can be turned off). A **boss bar countdown** shows for players in the venue zone, with the event name, the sponsor brand and the time left. With the pack it is a line under the top-left panel ([HUD.md](HUD.md)). The show is **armed**: it waits and fires its first cue exactly at `startsAt`. |
| `LIVE` | The show runs for everyone in the venue zone. Anyone who walks in mid-show sees it from that point. **Attendance** is checked every 5s, and each player is counted once per run. |
| `ENDED` / `CANCELLED` | The boss bar is removed. A cancelled run also stops its show. Final attendance goes to analytics. |

State is computed **from the clock** on every tick. After a restart in the middle of a show, the plugin picks it up at the right place and skips the cues it missed (see [SHOW-ENGINE.md](SHOW-ENGINE.md#catch-up-rule)).

## `events.yml`

```yaml
events:
  artist-reveal-demo:                 # event id
    name: "<gradient:#ff4fd8:#7a5cff>Surprise artist</gradient>"   # MiniMessage
    type: ARTIST_ANNOUNCEMENT          # CONCERT | ARTIST_ANNOUNCEMENT | BRAND_ACTIVATION | FESTIVAL | MEET_AND_GREET
    show: artist-reveal-demo           # id of a show in shows/
    venue: mainstage                   # zone id from zones.yml; the audience = players in this zone
    brand: demo-energy                 # optional sponsor, shown in the countdown
    warmup: 5m                         # pre-show length
    runs:
      - id: premiere
        start: "2027-07-17T21:00"      # local time in config.yml `timezone` (Europe/Bucharest)
      - id: replay
        start: "2027-07-18T15:00:00Z"  # or an explicit offset / UTC
```

Times without an offset are read in `timezone` from `config.yml` (default `Europe/Bucharest`). Durations accept `90`, `1:30`, `1m30s`, `500ms`, `40t` (see [SHOW-ENGINE.md](SHOW-ENGINE.md#time-formats)).

## Rehearsals and manual runs

```
/ne event start artist-reveal-demo 30   # adds a run starting in 30s (countdown included)
/ne events                              # every event, run and current state
/ne event cancel artist-reveal-demo manual-1797070000
```

Manual runs live in memory only. `/ne reload` or a restart forgets them.

## For other plugins

Listen to `EventStateChangeEvent` to hook into the lifecycle, for example to open a brand minigame when a concert ends:

```java
@EventHandler
public void onState(EventStateChangeEvent e) {
    if (e.to() == EventState.ENDED && e.event().id().equals("concert-demo")) {
        // open the after-party minigame...
    }
}
```

Attendance also counts toward campaigns: every attendee gets an `ATTEND_EVENT` objective for the event id (see [BRANDS-CAMPAIGNS.md](BRANDS-CAMPAIGNS.md)).
