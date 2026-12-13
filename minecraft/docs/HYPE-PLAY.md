# Hype Play

The pink hall in zone E has three arcade cabinets, a claw machine, table football, a dance pad, a photo booth and a prize counter. The lounge upstairs has two consoles, two VR seats and a daily tournament board. Basketball is outside the west entrance.

![Hype Play floor plan](img/hypeplay/layout.png)

## Opening the hall

1. Generate zone E in the festival world first. Check that the north wall runs from X 116 to 142 at Z 56 and the south wall is at Z 104. The walking heights are 80 and 84. Each floor has three blocks of headroom.
2. Install NibiruEvents and copy the [festival models](../models/festival/README.md) to BetterModel. Rebuild and deliver the merged pack. The games work without BetterModel but players will only see the floor pads, signs and prompts.
3. On an existing server, merge the three new anchors from `zones.yml` and keep the new `hypeplay.yml`. Run `/ne reload`. Check the world and positions before building.
4. With the hall empty, run `/ne hypeplay build` and then `/ne hypeplay status`. Both require `nibiru.events.admin`. Players need no permission to play. Right-click a station and follow the prompts. Left and right clicks mean the corresponding arrows.

The generator encloses both floors and supplies no entrances or stairs. The overlay opens a north entrance at X 128–130, Z 56 and a west entrance at X 116, Z 67–69. The staircase starts at X 120–122, Z 87 and climbs south to Z 90. Leave the approach, headroom and upper landing at Z 91 clear.

## Where to play

Positions are X, Y, Z in `world`. Each X and Z ends in .5 at the block centre. Station offsets in `hypeplay.yml` use **world X and Z**, independent of yaw. Yaw points from the model toward visitors.

| Anchor | Centre | Purpose |
|---|---|---|
| `hp_hall` | 129.5, 80, 80.5 | Building centre and ground floor |
| `hp_lounge` | 129.5, 84, 80.5 | Upper floor |
| `hp_court` | 111.5, 80, 72.5 | Outdoor hoop |

| Station | Position | How to play |
|---|---|---|
| Reflex | 120.5, 80, 64.5 | Wait for ACUM, then click fast. An early click scores zero. |
| Memory | 124.5, 80, 64.5 | Watch five arrows. Repeat the sequence with left and right clicks. |
| Turbo | 134.5, 80, 64.5 | Score as many clicks as possible in eight seconds. |
| Claw | 138.5, 80, 64.5 | Click once when the moving diamond reaches O. Dead centre wins the rare prize, one step away earns a smaller prize. |
| Table football | 123.5, 80, 76.5 | Join the table. A second player can join for five seconds. Otherwise a coach NPC takes the opposite side and commits to a random direction before each click. Choose left or right secretly. The keeper saves a matching shot. Swap roles after each ball for six balls. The table times out after 30 seconds. |
| Dance pad | 135.5, 80, 76.5 | Tap A or D, or click left or right, on the high note. Release between steps. Nine arrows use the beat length from the selected music sync track. The game plays local note-block music because the sample audio in `tracks.yml` has a different tempo. |
| Photo | 137.5, 80, 88.5 | Pose during the countdown. Crouch or hold an item to change the pose. A flash gives a framed NIBIRU pixel portrait with your name. The server draws a stylized avatar from your name and pose. Leave one slot free. Each new print updates that player's existing map, including copies. |
| Prizes | 129.5, 80, 96.5 | See balance and daily earnings. Use `/ne site` for the configured rewards site. |
| Basketball | 111.5, 80, 72.5 | Aim at the rim and click when the diamond crosses O. Five shots in 16 seconds. An accurate shot scores two or three. The hoop shows the daily leaders. |
| Consoles | 123.5 and 135.5, Y 84, Z 71.5 | Match the arrows for eight seconds. Each correct click adds five, each miss loses five. Both consoles share a tournament. |
| VR | 132.5 and 137.5, Y 84, Z 90.5 | Click a seat for a seven-second aerial ride. SHIFT exits early. The intro system restores position and game mode. |
| Tournament board | 129.5, 84, 62.5 | Read the top three for every scored game. Pusa Premiu, the host behind the prize desk (129.5, 80, 97.5), sends it to chat with your balance. |

## Scores and daily limits

Each player gets private game prompts. Leaving the server or moving over six blocks away cancels play. Table football starts its 30-second clock when paired. All human participants must stay until the last ball. The same goal scoring, daily board and payout rules apply against the coach. Only human scores are recorded. The other tournaments are asynchronous and already accept individual plays. Photo, VR, the board and the prize counter have no score or payout.

The best score in each game counts for that day in the event timezone. Replays always count for the board. A full result normally pays 30 points through [PointsService](POINTS.md). The defaults in `hypeplay.yml` allow three paid results per player per game per day, with 600 seconds between payouts even across midnight. The shared daily cap also applies. Scores and cooldowns live in `data/hypeplay/scores.yml`. Photo PNGs and reusable map IDs live in `data/hypeplay/photos/`.

## Closing, moving or repairing the hall

Use `/ne hypeplay restore` with the hall empty **before** moving anchors, editing the layout or regenerating the building. This also requires `nibiru.events.admin`. It stops the games, removes the furniture and reinstates the saved blocks.

The overlay saves the world UUID, absolute positions and original block data in `data/hypeplay/original.bin` before changing anything. It refuses to overwrite a backup or replace a block entity such as a chest. Restoration overwrites later edits to those saved positions. Keep the backup until restore succeeds. The layout and backup survive a restart. Changed coordinates prevent automatic reactivation until restore. Reload stops active rounds and recreates the nearby stations.

To redraw this plan, run `python tools/render_hypeplay.py` with Pillow. The anchors and station positions come from the bundled YAML.

## Rehearsal checklist

Walk both doors and the staircase. Check visibility of each sign and click area from the visitor side. Try a full two-player match, a departure, a rare drop, a saved photo after reconnect, a VR skip and a disconnect in flight. Compare the pad timing to the configured BPM. Verify the scoreboard, limits and a build/restore cycle on a copy of the world.
