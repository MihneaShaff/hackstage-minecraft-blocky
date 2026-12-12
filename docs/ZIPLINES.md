# Ziplines

Follow the [venue installation steps](CENTRAL-STAGE.md). Run `/ne ziplines build` after the site paste and check `/ne ziplines status`. This opens both lines, moves the ladders outside the deck edges and clears the rider corridor. The original display cables stay in place.

| Line | START standing block (X, Y, Z) | SOSIRE standing block | Cable height at each end |
|---|---|---|---|
| West | -143, 97, -84 | -80, 87, -24 | 98.5 to 88.5 |
| East | 124, 99, -186 | 210, 87, -80 | 100.5 to 88.5 |

Climb the north ladder and right-click the trolley at the centre of START in survival or adventure. One passenger can ride each cable at a time. The seat accelerates with the vertical drop from 6 up to 16 blocks per second, then brakes to 3. Wind, a chain sound and a small speed-based field of view effect accompany the ride. Client settings can suppress the camera effect.

Sneak to finish early. Disconnecting records the destination for rejoin. A blocked landing uses another clear spot on the same platform, then world spawn if the entire platform is blocked. Wait 15 seconds after landing before boarding either line. There is no boarding control at SOSIRE.

Rehearse both lines with two players. Check queue rejection, the ride across chunk boundaries, early exit, reconnect and the return ladder. Clear the towers and run `/ne ziplines restore` to return both to the generated layout.

## Boarding (0.7.0)
 click the start post from within 5 blocks; the seat is placed on the cable start, so the exact spot on the deck does not matter. Creative players can ride (organizers test in creative); spectators cannot. Every refusal says why on the action bar (too far, spectator, line busy or cooldown, could not mount). Before 0.7.0 a click in creative, or off the exact deck height, did nothing.
