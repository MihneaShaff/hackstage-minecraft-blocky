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

- **Football** — Right-click the west or east bench. Once both sides have players, others have ten seconds to join. West attacks east (+X). Walk into the ball to dribble, left-click to shoot or sneak and left-click to chip. The board shows the score and two-minute clock. Goals and 20 seconds without a touch reset the ball at centre. Click again to leave. Leaving the area or disconnecting removes you. An empty team ends the match without payouts.
- **Basketball** — Right-click the centre marker. Aim at either rim and swing when the power reaches the target. Five shots in 30 seconds. Shots from seven blocks or farther earn three, closer shots two. Reach eight to win.
- **Padel** — Right-click by a racket. Stay within three blocks of the return point and swing once per incoming ball when the prompt turns green. Return eight of twelve in 30 seconds to win. Each court hosts one player.

Finish with at least one football touch or three drill attempts for **8 points**, or **25 total for a win**. Each sport pays at most three times daily with ten minutes between rewards. Both padel courts share a limit. The [global cap](POINTS.md) also applies. Limits persist in `data/sports/limits.yml`.

Rehearse joins, a chip over the bar, both goal directions, a disconnect, simultaneous drills and the idle reset. Check alignment of moving models and hitboxes with the production pack. The balls have vanilla display fallbacks. Venue props clear when the area empties.
