# Running Arena A from Front of House

[Installation and recovery](STAGE-OVERLAY.md) · [FX groups](STAGE-FX.md) · [Commands](EVENT-COMMANDS.md)

![Tunnel cutaway, wing route and private cabin](img/stage/crew.png)

North is up. The diagram omits roofs for legibility. The east wing mirrors the west.

## Live upgrade

Close the arena and finish pending edits. Back up the YAML and data directory. Restore the yard with `/ne backstage restore` and wait for completion. Install the Events JAR and four new [wing models](../models/stage2/README.md#changeover-kit). Reload BetterModel and distribute its regenerated pack. Keep the existing cabin models and lit signs.

On an expanded stage merge `areas`, `floor`, `pieces` and `restricted` from the shipped `stage.yml`. Preserve the live stage flags and snapshots. No new anchors, commands or permissions are required. The backup grows by 15 blocks, twelve at the FOH turn and three above the first runway step. Run `/ne reload`, then `/ne stage build` to restore the previous footprint before capturing the new one. Wait for completion before `/ne backstage build`. Check both status commands. Rehearse restore on a copy, yard first and stage second.

## Stage wings

![Four wing assemblies](img/stage/changeover.png)

Enter from `backstage_west` or `backstage_east` at X -94 or 60, Y 85. Follow the cyan strip along Z 149. Five-block black flats at Z 143 with returns to Z 147 mask the two equipment bays. The ten south-facing assemblies use `stage_front` at offsets ±68, ±57, ±48, ±37 and ±30, up 0, forward -18. Road cases, a wedge, cable drum and mic stand flank the rolling decks and covered drum and keyboard riser. The last station has a cue stack and monitor. Wing and yard model visibility is checked per player within 48 blocks.

Turn north at X -39 or 5, then inward at Z 142 behind the booth. Turn north again at X -17 to reach the decks at Z 138.5. Check both approaches with the pack enabled and review the flats from FOH and both sides of the pit.

## Walk the route

Enter the riser from the north via the stairs at X −18…−16, Z 71…73. The floor is at Y 83, 50 blocks from the front anchor. Look south between the roof posts. The pink desk on the left controls lighting. The cyan desk on the right controls playback. The delay hang faces north, behind the desks. Work lights under the roof are supplemented by the `worklights` group.

Descend the southwest stairs at X −25…−23, Z 83…85. Turn west to the gate at X −29…−27, Z 87. Right-click the bars. Follow the three-wide, lantern-lit tunnel between X -30 and -26. Its low black roof starts at Y 82 and rises over the junction. At Z 99 to 101 turn east up five covered steps at X -26 to -22 directly onto the B-stage. The stair mouth opens at Y 85 inside the existing crew area. Alternatively continue south to the pit gate at Z 120. Gates close after three seconds on the event clock once the crossing is clear.

The pit barrier runs along Z 120. Walk behind it at Y 80. The runway has clearance underneath for crossing the pit. Climb the five steps at X −31…−29, Z 122…126 onto the stage. From the centre walk north on the 5 × 23 runway at X −19…−15, Z 104…126, Y 85. It ends on the 11 × 7 B-stage at X −22…−12, Z 97…103.

## Who can do what

| Permission | Access |
|---|---|
| `nibiru.events.crew` | Gates, crew route, runway and mixing desk controls |
| `nibiru.events.operator` | All crew functions plus the lighting console and `/ne console` |
| `nibiru.events.admin` | All of the above plus installation, arbitrary shows, anchors, presets and screen commands |

Crew and operator permissions default to false. Admin defaults to op. Creative and spectator players bypass movement checks only. Visitors can approach the desks and receive a crew-only notice. While the stage is built, every ten ticks the plugin checks player feet against the `restricted` boxes in `stage.yml`. Visitors get an action bar and an outward nudge. Behind rails or on elevated sections, the plugin first returns them to a clear, supported plaza position outside overlapping zones.

## Rehearsal

1. Warn viewers about flashing lights. Right-click the mixer to read the running show, track, tempo, elapsed time and next cue. Click again to refresh. The latest started rehearsal or scheduled mainstage show supplies the display. Armed shows wait for their start.
2. **PLAY** runs `/ne foh play` once for the mainstage audience. **LOOP** runs `/ne foh loop` on a 30-second grid. Both replace any unscheduled rehearsal of `main-stage-demo`. **STOP** runs `/ne foh stop` and stops that rehearsal. The registered show and scheduled runs keep their own loop settings.
3. **BLACKOUT** runs `/ne foh blackout` and clears the shared fixture rig. Later cues can relight it. Playback, scenery and the music-driven edge pattern are independent of fixture blackout. Stop the demo to end the chase. Admin `/ne show stop` stops every playback.
4. Right-click the lighting console to open the existing live FX menu. Try `towers`, `underpass` or `runway-sparks`. The demo uses 64 hi-hat clicks at 128 BPM. The bundled audio is a placeholder, so judge the timing against the clicks.

The two `edges` rows define the magenta glass strips. The chase follows the latest active mainstage show or rehearsal with a track, using its start, track offset, tempo and loop position. A later silent timeline can update the desk while the music continues to drive the runway. Pulses move towards the B-stage in sixteenth notes. Only nearby show viewers see the temporary block changes. The world floor stays intact.

The existing anchors are `stage_roof`, `tower_west`, `tower_east`, `imag_west`, `imag_east`, `foh`, `crew_lane`, `pit`, `runway` and `runway_b`. The original `screen_arena` remains at (−44.5, 81, 60.5). Verify map alignment, desk reach, sightlines, both gate directions, access roles, client pack loading, chunk re-entry and show timing on the server.
