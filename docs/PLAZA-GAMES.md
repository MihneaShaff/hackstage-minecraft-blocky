# Brand plaza games

Every pavilion of the [brand plaza](BRAND-PLAZA.md) has a game on its 9 x 9 court. A round lasts 40 to 55 seconds, works alone or with up to 8 people, and ends with the payoff from the activation team's brief. Plugin `plugins/nibiru-plaza`, core module `plaza`.

![The LED wall during a round, at the big ending and in the countdown](img/plaza/boards.png)

## How a round goes

1. **Talk to the host** behind the counter of the pavilion. Every round starts at that person: the organizers want every action to start at somebody you can see. A ring of sparks at the host's feet and a sign over the court say so.
2. The host says a line and the **countdown** starts: 8 seconds. Everybody who steps on the court or clicks the host meanwhile plays. The title says what to do in one line.
3. **The round.** The action bar shows your score, the time left and what to do now. Good moves sound a note one step higher each time; mistakes a soft low knock. The LED wall behind the court shows the team score, the time and a mark for every try.
4. **The ending.** At the end everybody sees their place and score. If the team reached the goal, the big ending plays (bubbles, coins, confetti...) and the brand's prop from `models/brands` rises over the court.
5. The court is empty again. For another round, click the host.

Leaving the court for more than 4 seconds, leaving the server or changing world takes you out of the round. Anybody who did nothing during a round has to step off once before playing again, so nobody plays for ever while away.

## The ten games

| Pavilion | Game | What the body does | How it plays | Big ending |
|---|---|---|---|---|
| Bulbuc | Sari in bula! (45 s) | **jump** | Two shadows slide in from the tasting tanks and meet under a bubble. Be in the air right there, on the beat: 2 for a perfect jump, 1 for a good one. More players, more bubbles at once | Both jets of bubbles shoot up |
| Transilvampira | Cifrul cu colti (50 s) | **step a sequence** | Four pads light up in an order; step on them in that order. Every third code the fangs appear: step it backwards. A wrong pad starts you from the beginning | Each solved code lights a spire, the fourth showers coins |
| eMagie | Banda nebuna (45 s) | **carry and sort** | Parcels ride the belt. Walk into one to pick it up, carry it to the lane of its colour. Glass parcels break if you run or jump: carry them at a walk for 3 | Stars over the lanes |
| Ladita | Arunca-n lada! (50 s) | **aim** | The sign asks for a fruit. Take it from the side bins, aim at the crate that slides along the back and click to throw. A wrong fruit shakes the crate; the rotten bin costs a point | The two fruit towers in the corners grow, then a fruit rain |
| OPA! | Nu clipi! (40 s) | **freeze** | A frame appears on the floor. Get in, take the pose (crouch, look up, back to the screen) and do not move when the two lenses flash | Flashes and confetti |
| AloLO | Nu pierde semnalul! (45 s) | **surf** | A route of tiles lights up between the two signal bars. A pulse runs along it; somebody has to stand on each tile when it arrives. In a group it runs faster, so you spread out | Both signal arcs sparkle |
| Talpici | Leaga siretul! (45 s) | **trace** | Ten eyelets, crossing like a real shoe. Run to the one that glows for you (each player sees their own), before the next colour comes | A knot grows over the court and snaps tight |
| VinAcu | Taxi, taxi! (50 s) | **dodge** | Pick up a passenger at the kerb, cross three lanes of taxis, drop them at the stop of their colour. A car knocks you and the passenger runs off; you can jump over a car | Coins over the stops; the wall shows the streak |
| Puf de Plaja | Fuga la umbra! (55 s) | **race** | Touch the sea at the back, then get under a parasol before the sun comes out. There is one place fewer than players; the last parasol holds two | Splashes all over the court |
| IncaUnu | Cadrul lipsa (50 s) | **read and run** | A film strip shows a pattern with one picture missing. The shutter closes, three pictures light up on the floor: run to the missing one | The found pictures play again, one after the other |

The brief had Puf's race start on the ladders behind the pavilion and down the ice lanes. Those are outside the court, so the race stays on the court.

## Points

- Through `PointsBank` as `plaza.<game>`, so the resort's daily cap counts too.
- By your own score: a round as good as the game's "par" pays all 8 points, at least 1 for any score. The big ending gives everybody 2 more: at most 10.
- Each game pays 2 rounds a day per player (`daily`), after that it is for fun. Ten games: at most 200 a day, under the cap of 300.
- **Cei mai buni azi**: the best 5 scores of the day per game, in `/nebuniru plaza`, and the best one on the sign over the court.

## Players see

- `/nebuniru plaza`: a page with the ten games, what each pays today and the best of the day. Through NibiruUI's menus, or as a window of the game without it.
- Texts: Romanian, no diacritics, "statiune", never real brand names (`python3 tools/check_texts.py`).

## Settings: `plugins/NibiruCore/modules/plaza/plaza.yml`

Written on the first start. Courts, names and colours come from `layouts/brands.json` and `layouts/brands.yml` inside the jar.

```yaml
rules:
  lobby-seconds: 8          # countdown
  result-seconds: 7         # the ending and the ranking
  most-players: 8
  start: host               # host: only the host opens a round; court: standing on the court is enough
  leave-seconds: 4          # off the court for longer = out
  near: 40                  # farther away from a pavilion nothing of it runs
games:
  bulbuc:
    title: "Sari in bula!"
    how: "Sari cand cele doua umbre se ating"
    points: 8               # for a round at par
    bonus: 2                # for everybody at the big ending
    daily: 2                # paid rounds a day
    art: shop_g_bubbles     # picture of the menu card (docs/MENUS.md)
    sound: xylophone        # note block instrument of this game
    host: "Sifonel Bulbuc"
    skin: bulbuc            # docs/ZONE-LIFE.md, "Cast"
    lines: ["Poc! Scuze, ma antrenez."]
    open: true              # false closes the court
```

After editing: `/nebuniru plaza reload`.

## Commands

| Command | Who | What |
|---|---|---|
| `/nebuniru plaza` | everybody | The page of the ten games |
| `/nebuniru plaza tp <game>` | `nibiru.plaza.admin` | Stand at the back of that court |
| `/nebuniru plaza stop <game>` | admin | End the round, no points |
| `/nebuniru plaza status` | admin | Every court: phase, who plays, how many things it shows |
| `/nebuniru plaza reload` | admin | Read plaza.yml again; every round ends |

## How it is built

- **One engine, ten rules.** `Round` does the host, the countdown, the round, the results and the clean-up. A game (`ro.nibiru.plaza.games`) only has rules. It sees the court in its own measures: `u` to the right, `v` towards the screen, -4.5 to 4.5. So the same game plays in both rows of the plaza and is tested without a server.
- **Time from the clock.** The engine gives the games the seconds since the start (`Instant`, the core clock), so a slow server never makes a round longer.
- **Nothing in the world changes.** Everything is display entities (lit patches, blocks, items, texts) that are never saved, plus particles and sounds. Each court sends them only to the people within 16 blocks, and the displays are seen up to about 30 blocks. They go when the round ends, at a stop, reload, leave or disable, and anything a crash left is swept at the next start. Nothing goes outside a court, so the doors, the queues and the courier's people stay free.
- **Light.** Once a second the module looks who is within 40 blocks of a pavilion. Only then do that court and its host run, every tick. Nobody near: nothing runs.
- **The LED wall.** NibiruEvents 0.8.2 lends its screens through `NibiruEvents.api().screens()` ([SCREENS.md](SCREENS.md#your-own-picture)). The plaza draws the board itself (`Board`), at most about twice a second, and the screen sends only the pixels that changed. With an older NibiruEvents the games play without the board.
- **Hosts**: mannequins with the cast's skins, only while somebody is within 48 blocks.
- **Telemetry**: `plaza.start` (game, players), `plaza.finish` (game, score, place, players, points, full, seconds).
- **Saved**: daily counts in the core's player data (namespace `plaza`), the best of the day in `best.yml` next to `plaza.yml`.

## Install

1. Build: `./gradlew build` in `plugins/nibiru-plaza` (JDK 25, on the test host: `tools/rt sh 'cd plugins/nibiru-plaza && ./gradlew build'`) → `build/libs/NibiruPlaza-0.1.0.jar`. The 45 tests cover the engine and the rules of every game.
2. Also build NibiruEvents 0.8.2 for the score on the LED walls.
3. Put both jars in `plugins/`, next to NibiruCore 0.5.0. NibiruUI and BetterModel are optional (menus, the rising brand prop).
4. The brand plaza must be built (`/nebuniru gen brands paste`); a court that is not there stays asleep.
5. Copy `models/brands/*.bbmodel` to `BetterModel/models` (already done if the plaza models are installed).
6. Restart. The log says `10 plaza games`.

The board of this page comes from `tools/PlazaBoards.java` (how to run it is at the top of the file).
