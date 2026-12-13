# Sports courts

![Goals, hoop, net, board, bench, racket and balls](img/sports/lineup.png)

## Open the venue

Install the nine `sport_*.bbmodel` files from [grounds](../models/grounds/) in BetterModel and distribute the regenerated pack. Merge the following `zones.yml` anchors on upgrades. All use world Y 80 and fixed world axes.

| Anchor | X | Z | Changes |
|---|---:|---:|---|
| football | -95.5 | -150.5 | New 27 by 17 pitch north of O, scoreboard to the north and team benches to the south |
| basketball | -97.5 | -126.5 | Court O, open the north gate and replace both block hoops |
| padel_north | -69.5 | -130.5 | Court P, west gate and centre net |
| padel_south | -69.5 | -118.5 | Second P court, west gate and centre net |

The site generator supplies basketball and padel. Football uses the adjacent strip. Check that the pitch, gates and goal mouths are clear on the live map. Run `/ne reload`, then `/ne sports build` and `/ne sports status` as an admin. Build saves the changed blocks in `data/sports/original.bin`. Keep that file. Use `/ne sports restore` before moving anchors or regenerating the site. Restore stops games and replaces the saved blocks, including the original gates, hoops and nets.

## How to play

Right-click a bench or a racket, or a referee: Arbitrul Fluieras north of the football pitch puts you in the smaller team (click again to leave), Cosmin Cos outside the north gate of the basketball court starts the shooting duel. The basketball court has no centre marker any more ([ZONE-LIFE.md](ZONE-LIFE.md#operators-npcs-that-do-the-action)). The five-second lobby gives another player time to join. If a side is empty at kickoff, a temporary coach mannequin fills it. Watch for “Joci contra unui NPC.” Click a sports marker again to leave. Leaving range, disconnecting, restoring or stopping the venue cancels an incomplete duel without paying. The coach uses the existing life skin. It has no player account or rewards.

- **Football** — Choose the west or east bench. West attacks east (+X). Walk into the ball to dribble, left-click to shoot or sneak and left-click to chip. The board shows the score and two-minute clock. Goals and 20 seconds without a touch reset the ball at centre. The NPC chases at limited speed and shoots with aim error. Teams can still have multiple players.
- **Basketball** — Aim at either rim and swing when power reaches the target. Each side has five shots and 30 seconds. Shots from seven blocks or farther earn three, closer shots two. The coach shoots from the southeast using the same power tolerance. Highest score wins.
- **Padel** — Both players join at the west racket. The game positions them facing each other on opposite sides. West serves first, then service alternates every point. Stand near the ball and left-click on green within six seconds. Aim left or right to place the shot. Looking steeply down drives low and risks the net. Stay on your half. Volley or play the rebound before the second bounce. Corners are harder for the coach to cover. First to five wins, or the higher score after two minutes. Ties count as participation.

Finish with at least one football touch or three basketball shots or padel hits for **8 points**, or **25 total for a win**. Each sport pays at most three times daily with ten minutes between rewards. Both padel courts share a limit. The [global cap](POINTS.md) also applies. Limits persist in `data/sports/limits.yml`.

## Court geometry and rehearsal

The old padel drill tested one swing per fixed time slot and animated a predetermined path. The current simulation checks receiver, distance, height and actual crossing of the net. Relative to the net anchor, pane centres are at X -11 and +10, Z -6 and +5. Both glass and mesh reflect the ball. The west doorway behaves as a closed wall for the ball. A net fault or expired serve awards the receiver a point.

![Top and side views of the simulated trajectories](img/sports/padel.png)

To regenerate with JDK 25 from the repository root, run

```
javac -d plugins/nibiru-events/build/preview tools/PadelPreview.java plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/grounds/Padel.java
java -cp plugins/nibiru-events/build/preview ro.nibiru.events.grounds.PadelPreview
```

On the server, try both courts together. Check a last-second human join, a missed serve, green return, glass rebound, net fault and final score. Try both football benches, idle reset, both rims and a replay during cooldown. Check nearby and distant viewers, then disconnect or reload during each match and verify removal. The balls have vanilla item fallbacks. Existing overlays and YAML need no changes.
