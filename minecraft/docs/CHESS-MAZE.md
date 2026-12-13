# Giant chess and the hedge maze

ey's site generator builds two attractions in zone E that used to be decoration only: the **SAH GIGANT** board (`Fun.chess(s, 94, 72)`) and the **LABIRINT** hedge maze (`Fun.maze(s, 60, 100)`). NibiruEvents now makes both of them playable. Nothing in `plugins/nibiru-core` changes. NibiruEvents reads ey's geometry, edits a handful of world blocks through a backed-up overlay that you can restore, and adds everything else as display entities that only nearby players see.

Code: `ro.nibiru.events.grounds.Chess`, `ro.nibiru.events.grounds.Maze`, the chess engine in `ro.nibiru.events.grounds.chess`, and the maze layout in `ro.nibiru.events.grounds.maze`.

## Opening them on a server

1. Generate the site with NibiruCore so the board and the maze exist.
2. Merge the two new anchors from the bundled `zones.yml` into the server's `plugins/NibiruEvents/zones.yml`. Both use the north-west corner block, exactly as ey's generator does. Then run `/ne reload`.

   ```yaml
   chess: {world: world, x: 94, y: 80, z: 72, yaw: 0, pitch: 0}
   maze: {world: world, x: 60, y: 80, z: 100, yaw: 0, pitch: 0}
   ```
3. Run `/ne chess build` and `/ne maze build`, then check each one with `status` (admin, `nibiru.events.admin`).
4. Before moving an anchor or regenerating the site, run `/ne chess restore` or `/ne maze restore`.

No BetterModel models and no resource pack changes are needed. The pieces are stacks of vanilla block displays. The maze crystals are vanilla amethyst shards, and the NPCs use the existing cast skins.

| Overlay | Blocks changed (backup in `data/<id>/original.bin`) |
|---|---|
| `chess` | ey's 32 block pieces are cleared (128 positions, Y 80–83, in the tile columns where the pieces stood). |
| `maze` | Verdant froglight start mats in the west entrance and the east exit, plus a pearlescent froglight pad under ey's goal light (12 floor blocks). |

The overlay is the same kind the sports courts use. It saves the world UUID and the original block states, refuses to overwrite a block entity, and stays active across restarts. Restore puts ey's blocks back exactly. While an overlay is active, survival and adventure players can't break or place blocks on the board or in the maze. Creative builders still can.

## SAH GIGANT (giant chess)

### How to play

- **Join:** right-click Nea Rege, the host west of the board: he gives you the free side (white first). A podium still works for whoever stands on it. The white podium is north of the board (Z 69.5) and the black podium is south (Z 90.5). If a second player takes the other podium, the game starts at once. If nobody joins within **10 seconds**, an NPC opponent (a coach mannequin) steps onto the empty podium and plays that side.
- **Move:** click one of your pieces. It glows gold, and its legal moves show as particles that only you can see: green for a quiet move, red for a capture. Then click the target square. Right-click and left-click both work from anywhere around the board. While you play, your block reach is raised by 20 blocks, so a right-click on a far tile registers. The bonus is removed when the game ends, when you leave, or when the server stops (the modifier is transient).
- **Rules:** these are full chess rules: check, checkmate, stalemate, castling (the rook slides too), en passant and promotion. On the board a pawn always promotes to a queen. Draws by threefold repetition, the fifty-move rule and insufficient material end the game automatically.
- **Clock:** you have 60 seconds per move, shown on your action bar and on the two score boards beside the board. If the time runs out, you lose.
- **Resign:** click your own podium (or Nea Rege) twice within 4 seconds, or use `/ne chess resign`. Leaving the server, or walking more than 30 blocks from the board, also counts as resigning. In the lobby, the same click or command just frees your seat.
- **After the game:** the result goes to everyone nearby. The winner's king gets fireworks. Eight seconds later the board resets to the starting position.

Spectators within 40 blocks see every move on their action bar, for example `Alb: Cal g1-f3 • SAH!`. The last move's squares are marked with grey particles for 4 seconds. A king in check gets a red outline. Pieces are named in Romanian on the action bar, and the bishop is the **Alfil** there.

### Board and pieces

White plays from the north towards +Z. File **a** is at the **east** end, so a1 is a dark tile and the queen starts on her own colour, as on a real board. ey's block pieces were mirrored (the king stood on the d file). The display pieces use the correct setup.

| Piece | Height | Shape |
|---|---|---|
| Pion (pawn) | 1.8 | Column, collar, square head |
| Turn (rook) | 2.3 | Wide tower, four merlons |
| Cal (knight) | 2.1 | Neck, a long head facing the opponent, two ears, a mane |
| Alfil (bishop) | 2.6 | Tapered body, collar, a mitre turned 45° |
| Regina (queen) | 2.6 | Tall body, crown with four gold points and a gold jewel |
| Rege (king) | 3.3 | Tallest body, cap, gold cross |

White pieces are smooth quartz and black pieces are polished blackstone, with gold for the royal crowns. Each piece is 4 to 10 block displays standing on a 1.3-block foot, about 180 displays in all. A unit test checks that no two boxes of a piece share a face plane with overlapping area, so nothing flickers. A move animates in three steps: the piece lifts, slides and sets down, and the knight hops higher. A captured piece is knocked up and off the board and disappears in a puff. All displays are hidden by default and shown only to players within 40 blocks. The Venue base spawns them when a player comes within 56 blocks and removes them when nobody is near, on reload, on restore and on disable.

### The NPC opponent

`ChessBot` searches two plies: its own move and the best reply. It scores material, mobility, centralised minor pieces and pawn advancement. When ahead it also drives the losing king towards the edge, so endgames finish. A few centipawns of noise make games vary. It always takes a mate in one and sees every reply to its own move, so it rarely leaves a piece to be taken for free. It doesn't look deeper than that, so a guest who plans two moves ahead can beat it. The search runs off the main thread and takes a few milliseconds. The move is applied 1.6 seconds after the human's move, and only if the game is still the same one.

### Points

Points go through [PointsService](POINTS.md) under the source `games:chess`, and the shared daily cap applies. A win against a person earns **40**, a win against the NPC **30**, a draw **15** and a lost game **8**. A game pays only when it lasted at least 10 half-moves or ended on the board (mate or a draw). Resigning or timing out pays the loser nothing. Each player is paid at most **3 times a day**, with **10 minutes** between payouts. Limits live in `data/chess/limits.yml`. Analytics record `sah.final` with `rezultat`, `npc`, `mutari` and `motiv`.

## LABIRINT (hedge maze)

### How to play

- **Start:** step onto the green start mat in the west entrance, or the one in the east exit. The timer starts on your action bar, for example `LABIRINT 0:42.3 • Cristale 1/3`.
- **Crystals:** three glowing purple amethyst crystals wait in **real dead ends** of the hedges. Each run picks three dead ends at random, spread at least 8 grid squares apart when possible. Only you see your crystals: they are hidden from everyone else, and their outline glows through the hedges. Walk up to one to collect it.
- **Finish:** with all three crystals collected, reach the lit centre, where ey's froglight now stands on a glowing pad. Your time is saved, and you earn **20 points**, or **30** in lantern mode. Points are paid at most **3 times a day** with **5 minutes** between payouts (`data/maze/limits.yml`). The shared daily cap applies. Analytics record `labirint.final` with `ms` and `lanterna`.
- **Leaderboard:** the text board at the entrance shows the five best personal times. A `*` marks a lantern run. Times are kept in `data/maze/times.yml`.
- **The guide:** the NPC at the entrance (`Ghidul Labirintului`) explains the rules when you right-click it. **Shift + right-click** toggles **lantern mode**. In lantern mode you are blinded for the whole run, and a light block that only you see follows your head, so you see a few steps of hedge around you. The blindness and the light are removed when the run ends.

### Fair play

A run is cancelled (no time, no points) by any of the following:

- flying or gliding, or switching to creative or spectator;
- standing on top of the hedges;
- being inside a hedge square;
- moving more than 1.8 blocks in one tick, or teleporting;
- leaving the maze, dying or disconnecting;
- reaching the 15-minute limit.

Players already in creative or spectator are never timed. Breaking and placing blocks in the maze footprint is blocked for everyone except creative builders.

### The layout

`MazeLayout` is a verbatim copy of ey's generator: a 9 x 9-cell depth-first maze on a 19 x 19 grid, `new Random(2027)`, the same direction order and the same entrance (west, grid 0,1) and exit (east, grid 18,17). Grid square (i, j) covers blocks `x0 + 2i .. +1`, `z0 + 2j .. +1`, and the goal is cell (9, 9). The dead ends the plugin uses are therefore the real dead ends of the hedges. `MazeTest` reads ey's `Fun.java` and fails if the seed, the grid size, the carving loop or the positions of the maze and the board change, so a change to the generator can't move the crystals into hedges unnoticed.

## In-game checklist

1. Run `/ne chess build` and `/ne maze build`. Check that the block pieces are gone and that the start mats and goal pad glow. Then run both `status` commands.
2. Play a game alone. After 10 s the NPC should take the empty podium. Try a capture, castling and an en passant capture, then let a pawn promote.
3. Play a game with two people. Check the move clock, a timeout, and resigning with a double click on the podium. Also try walking away from the board.
4. As a spectator, check that the moves appear on the action bar and that you don't see the mover's highlight particles.
5. Run the maze in normal mode and in lantern mode. Collect the crystals and finish, and check the leaderboard and the points. Then try to cheat: jump onto a hedge, fly, and enter in creative.
6. Disconnect in the middle of a game and in the middle of a run, then reconnect. Your reach and blindness should be back to normal, and the board should reset.
7. Run `/ne chess restore` and `/ne maze restore`. ey's block pieces should come back and the mats should disappear.
