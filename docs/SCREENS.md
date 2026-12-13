# LED screens

Screens made of maps in invisible glowing item frames, with real pixels (128 per block). Every client shows them without mods. Use them for:
- the programme;
- the clock;
- "next on stage";
- brand ads;
- welcome texts;
- flashes and texts in sync with a show.

Code: `ro.nibiru.events.screen` (`ScreenService`, `Slides`, `PixelFont`, `ScreenCue`) · Config: `plugins/NibiruEvents/screens.yml`, images in `plugins/NibiruEvents/screens/`.

> Two kinds of screens. The **LED wall on the main stage** is a BetterModel model with an animated texture ([STAGE-OVERLAY.md](STAGE-OVERLAY.md)): free on the network, good for looping visuals. The **map screens** here show real content that changes (text, times, brands), and anything we draw.

## `screens.yml`

```yaml
settings:
  view-distance: 96     # frames exist only while a player is this close
  max-fps: 4            # cap for animated slides

screens:
  entrance-board:
    anchor: screen_entrance     # zones.yml; the screen faces the anchor's yaw
    offset: [0, 0, 0]           # [right, up, forward]
    width: 6                    # blocks (max 16)
    height: 3                   # blocks (max 10)
    fps: 1
    playlist:
      - {type: text, text: "Bine ai venit la NIBIRU", color: "#ff5fb0", duration: 8s}
      - {type: next-event, title: "Urmeaza", duration: 8s}
      - {type: brand, brand: demo-bulbuc, tagline: "Agita sticla!", duration: 6s}
```

The anchor is the middle of the screen's bottom row. Use a block centre and a cardinal yaw. Set `double-sided: true` to hang a second face two blocks behind the first, around a one-block core. The rear columns run in reverse order so text reads normally. The two sides share map IDs and renderers. Leave the frame positions clear on both sides. The five booth screens and the entrance board use this setting.

The [brand screens](ACTIVATIONS.md) use three illustrated image slides with eight seconds per slide. A win overrides both sides for three seconds. The plugin installs the bundled art in `screens/brands/` on first use.

Pictures for a moment come in with `takeOver`: the [artists](PROGRAMME.md) (`screens/acts/*.png`, four frames each), the brand of a sponsored moment and the [player on stage](YOUR-SHOW.md), whose poster with the face of their skin is drawn into `screens/yourshow/` and cleared at every start.

### Arena A live side screens

`imag-west` and `imag-east` use `stage-only: true`, so their frames disappear during edits and after restore. Each 9 × 5 panel uses 45 maps. A complete change of both panels can cost 1,440 KB per nearby viewer. The playlist runs for 12, 8 and 6 seconds at 1 fps. Unchanged track, next act and clock text skip redraws. Updated tiles only repaint changed pixels. Long animated loops use BetterModel. See the [FOH guide](FOH-CORRIDOR-RUNWAY.md) for rehearsal controls.

### Slide types

| `type` | Parameters | Shows |
|---|---|---|
| `text` | `text` (`\n` = new line), `color`, `background` | Text in our pixel font, as large as fits |
| `image` | `file` (PNG in `screens/`), `background` | A picture, scaled without blur |
| `frames` | `file` (vertical strip), `frames`, `fps` | An animation |
| `brand` | `brand`, `tagline` | The brand's colours and name, or its logo `screens/brands/<brand>.png` |
| `clock` | `label`, `color` | The time (server clock and timezone) |
| `now-playing` | `color` | Current artist and track from tracks.yml. Uses the show name when artist metadata is absent and NIBIRU during standby. |
| `next-stage` | `title`, `empty`, `color` | Next mainstage event and its local start time |
| `next-event` | `title`, `empty`, `color` | The next scheduled event from `events.yml` and its time |
| `pulse` | `color`, `text` | A breathing colour (stand-by) |
| `color` | `color` | A flat colour (flash) |

Every slide also takes `duration` (default `8s`) and `background`.

The font is drawn pixel by pixel: uppercase letters, digits and punctuation. Romanian diacritics show as their base letter (Ă → A). It doesn't need any font installed on the server.

## In shows: cue `screen`

```yaml
- {at: "1:04.200", type: screen, screen: all, show: color, color: "#ff5fb0", duration: 0.4s}   # flash on the drop
- {at: "1:10", type: screen, screen: arena-info, show: text, text: "DROP!", duration: 3s}
- {at: "1:20", type: screen, screen: arena-info, show: next}                                     # back to the playlist
```

`show` is any slide type; the other parameters belong to the slide. After `duration`, the playlist continues.

## Commands (admin)

| Command | What it does |
|---|---|
| `/ne screen list` | Screens, size, slides, whether they are visible now |
| `/ne screen next <screen>` | Next slide |
| `/ne screen flash <screen\|all> <#color>` | One-second colour flash |
| `/ne screen text <screen\|all> <text>` | A text for 10 seconds |

## Limits and costs

- **Network.** Each block is a map. A slide change sends up to 16 KB per block to every player nearby. A 6×3 screen is about 290 KB per change, so:
  - keep slides at 6–10 s;
  - keep animations (`frames`, `clock`) small and low fps;
  - put long looping visuals on the stage LED wall model instead.
- **Maps.** Map ids are reused across restarts (`data/screen-maps.yml`), so no new maps pile up in the world.
- **Placement.** The frames need no wall behind them, but nothing should stand in the blocks they occupy. Players can't break, rotate or take them.
