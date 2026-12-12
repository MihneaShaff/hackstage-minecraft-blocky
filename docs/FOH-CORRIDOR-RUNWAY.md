# Running Arena A from Front of House

[Installation and recovery](STAGE-OVERLAY.md) · [FX groups](STAGE-FX.md) · [Commands](EVENT-COMMANDS.md)

![Arena A from above, north up](img/stage/top.png)

The preview uses the shipped model faces and floor coordinates. The canopy glass is omitted so the desks are visible. Map text is an example. The diagram leaves out the surrounding site and live effects.

## Walk the route

Enter the riser from the north via the stairs at X −18…−16, Z 71…73. The floor is at Y 83, 50 blocks from the front anchor. Look south between the roof posts. The pink desk on the left controls lighting. The cyan desk on the right controls playback. The delay hang faces north, behind the desks. Work lights under the roof are supplemented by the `worklights` group.

Descend the southwest stairs at X −25…−23, Z 83…85. Turn west to the gate at X −29…−27, Z 87. Right-click the bars, walk south between the mesh barriers and open the second gate at Z 120. Gates close after three seconds on the event clock, once the crossing is clear. The central three blocks are walkable. Cable trays and low crossovers are cosmetic.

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

The new anchors are `stage_roof`, `tower_west`, `tower_east`, `imag_west`, `imag_east`, `foh`, `crew_lane`, `pit`, `runway` and `runway_b`. The original `screen_arena` remains at (−44.5, 81, 60.5). Verify map alignment, desk reach, sightlines, both gate directions, access roles, client pack loading, chunk re-entry and show timing on the server.
