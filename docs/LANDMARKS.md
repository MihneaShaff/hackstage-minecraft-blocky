# Space Theatre and The Fool

![North-up seating plans and five projection frames](img/landmarks.png)

The preview shows the layouts and front projections sampled from VenuePlan and Sky. It omits the dome roof, the lighting rig and player models. Regenerate from the repository root after building with JDK 25.

```powershell
$classes = 'plugins/nibiru-events/plugin/build/classes/java/main'
javac -cp $classes -d plugins/nibiru-events/build/preview tools/LandmarkPreview.java
java -cp "plugins/nibiru-events/build/preview;$classes" ro.nibiru.events.venue.LandmarkPreview
```

## Installation and recovery

Install the NibiruEvents JAR over the generated site. Keep the existing NPC skin pack. No new models or fixtures are required. Merge both anchors below into the installed `zones.yml` under `anchors` and both areas into the root of `venue-staff.yml`. Match their world to `venues.world` and restart. The older plaza guide and stand-up corner in `life.yml` remain independent.

| Command prefix | Anchor (X, Y, Z, yaw) | Life area |
| --- | --- | --- |
| `/ne spacetheatre` | `dome_sky` (74.5, 80, -43.5, 180) | `spacetheatre-door` |
| `/ne fool` | `fool_mic` (86.5, 81, 14.5, 180) | `fool-club` |

With the site empty, append `build` to either prefix and poll `status` until active. All operations require `nibiru.events.admin`. The block plans are fixed. Moving an anchor alone would separate the cast and displays from the seats. Each overlay has its own block backup and completion marker in `data/venues`. Keep both files. Use `restore` before rebuilding or after an interrupted edit. Restoration closes the show, releases its seats and restores saved block states.

## Guest walkthrough and rehearsal

- Enter the dome from the south through X 73–75 at Z -31. Right-click one of 38 seats and press SHIFT to stand. No VIP permission is required. The first guest inside starts a shared clock. Check the dimming aisle lights, narration, chimes, spiral, Saturn, Earth, comet and nebula. At 120 seconds the lights are back for an eight-second pause. A second guest should join in sync. A player outside should receive no projection or audio. Empty the room to reset it.
- Approach The Fool from the south. The stage opens toward 30 guest seats and six reserved red cushions to its north. Watch a full 72-second set, including the interruption at 36 seconds. Check the microphone, overhead pool of light, sign and seated reactions. In venue staff YAML, `pose: seated` mounts the mannequin on an invisible marker at a walkable full-block position. Keep two clear blocks above its cushion.
- Check simultaneous seat clicks, SHIFT, disconnects, leaving view range, restart with both active, and restoring one while the other is occupied. Run `/ne life check` (expect zero) and `/ne brands check` (expect all OK) before and after restoration. Smoke-test VIP access, ziplines, both stages, backstage, sports, food, brand stands and silent disco.
