# NibiruWhack

Paper 26.4 build 64, JDK 25, NibiruCore 0.4.0 and optional BetterModel 3.9.0. Build in this directory with the adjacent core checkout.

```sh
JAVA_HOME=/opt/homebrew/opt/openjdk@25 ./gradlew --offline build \
  -PbetterModelJar=/absolute/path/to/BetterModel-3.9.0-paper.jar
```

Omit the property if the jar is in `~/.t3/userdata/attachments/nibiru-ui/`. Omit `--offline` to populate an empty Gradle cache. BetterModel is compile-only. The output is `build/libs/NibiruWhack-0.1.0.jar`. Install alongside Core. For custom visuals use the [model pack](../../models/whack/README.md) with BetterModel and the festival resource pack. Without BetterModel or an individual model the corresponding vanilla displays are used. Brown wool is a mole, gold is a bonus and TNT is the crab. The mallet is an optional prop and play needs no inventory changes.

## Operators

With `nibiru.admin`, stand at the centre of a clear 5 × 4 area, look toward the intended back wall and use `/nibiru whack place`. Orientation snaps to the nearest cardinal direction. Step backwards to play. Leave 5.5 blocks between centres. Use `/nibiru whack list` for IDs and positions. `/nibiru whack remove` removes the closest machine within six blocks and its scores.

Locations and the ten highest personal bests per cabinet live in `plugins/NibiruCore/modules/whack/machines.yml`. Reloading the module cancels current games and rereads this file. Machines are shown to players within 32 blocks. Sounds and particles have a 16-block audience.

## Play

Right-click the cabinet or marquee. After the three-second countdown, hit targets with either mouse button for 45 seconds. Move around the deck to reach the back row. A mole scores one point, gold scores five and a crab costs three. Every fifth consecutive success adds two. Missing a mole or hitting a crab resets the streak. Only completed games count. Disconnecting, dying or moving over six blocks from the centre ends the game. Romanian clients get Romanian messages and other locales get English. The shared sign uses symbols and numbers.
