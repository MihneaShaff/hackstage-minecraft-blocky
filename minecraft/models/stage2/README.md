# NIBIRU festival models

[Audience view](../../docs/img/stage/front.png) · [Plan](../../docs/img/stage/top.png) · [Deployment](../../docs/STAGE-OVERLAY.md)

Run `python models/stage2/make.py` from the repository root with Pillow and NumPy. Keep the stage and stagefx packs alongside this one. The script uses bbkit and the shared face painter. It saves fifteen self-contained models, scale previews and seven animated PNGs with metadata. Each strip has eight frames at fourteen ticks per frame (5.6 seconds per loop). The two fader banks on each desk move independently in a two-second idle loop.

## Screen motion

The ribbon and stage lip use a fixed wave with a gently rising and falling gradient and tilted orbital motifs. Stars drift a few pixels, the meters breathe, and the palms stay planted against the sunset. Adjacent sections share the same phase. The centre and side screens use the same slow cadence.

To rebuild just the animated screens and desks without touching the portal, run `python models/stage/make.py --screens`, `python models/stage2/make.py --screens` and `python models/stage2/overview.py`. Check the [audience view](../../docs/img/stage/front.png) and watch a complete loop in the client after updating BetterModel.

All models sit at Y 0, face north, use 16 units per block and carry a looping `idle` animation. One fixed bone per assembly keeps the scenery count low. Desks and stage_nova have three bones each. The table gives nominal spans in blocks, excluding projecting trim. The [stage plan](../../plugins/nibiru-events/plugin/src/main/resources/stage.yml) supplies the exact offsets.

| Model | Width × height × depth | Cubes | Mount |
|---|---|---:|---|
| [stage_nova](preview/stage_nova.png) | 39 × 35 × 11 | 57 | Three portals and the text-free NIBIRU emblem (planet, orbit ring, sun-burst) hung from a crown truss, two blocks behind stage_front. Three bones: in `idle` two glints sweep the frame and a gold moon rides the ring |
| [stage_grid](preview/stage_grid.png) | 80 × 26 × 14 | 106 | Base 21 blocks below stage_truss. Integral laser pedestals and light bars |
| [stage_spire](preview/stage_spire.png) | 22 × 36 × 8 | 59 | Inner towers, 41 blocks either side of centre |
| [stage_wing](preview/stage_wing.png) | 22 × 30 × 8 | 55 | Recessed towers at ±63 |
| [stage_imag](preview/stage_imag.png) | 14 × 9 × 1.5 | 19 | Inner map housings at Y 96. Leave nine by five blocks clear in front |
| [stage_surf](preview/stage_surf.png) | 14 × 9 × 0.7 | 11 | Animated lower tower panels |
| [stage_spectrum](preview/stage_spectrum.png) | 14 × 8 × 0.7 | 11 | Animated meters on the outer towers and above the side blades |
| [stage_stars](preview/stage_stars.png) | 14 × 9 × 0.7 | 11 | Animated upper comet panels |
| [stage_ribbon](preview/stage_ribbon.png) | 14 × 5 × 1.5 | 26 | Eight animated sections below stage_roof |
| [stage_lip](preview/stage_lip.png) | 24 × 4 × 0.94 | 41 | Three animated sections on each side of the thrust with integrated pit bars and uplight housings |
| [stage_mixer](preview/stage_mixer.png) | 3.25 × 1.56 × 1.69 | 37 | Ten channels, cyan, foh offset [−3, 0, −1] |
| [stage_console](preview/stage_console.png) | 3.25 × 1.56 × 1.69 | 31 | Four submasters and pink cue pads, foh offset [3, 0, −1] |
| [stage_lane](preview/stage_lane.png) | 4.38 × 1.5 × 16 | 18 | Paired mesh, trays and crossovers centred on crew_lane, repeated 16 blocks south |
| [stage_canopy](preview/stage_canopy.png) | 20 × 7 × 10 | 26 | Truss and lamps under the FOH glass roof |
| [stage_delay](preview/stage_delay.png) | 7 × 17 × 5 | 9 | Plaza delay tower: two truss legs and a header on a ballast plate, stage_front [±18 and ±53, −5, 46]. A stage_line_array hangs under the header at up −0.22, forward 46.375, and a stage_sub_stack stands between the legs at up −4.75 |

`overview.py` reads the shipped flow-style placement rows and north-facing anchors, projects the baked faces with a depth buffer and uses simplified block colours. Keep the flow rows when editing the source layout. The plan hides canopy glass and uses sample map text. Check the real pack at night, particularly panel joints, map depth and desk interactions.

## Changeover kit

[Preview](../../docs/img/stage/changeover.png) · [Locations and upgrade](../../docs/FOH-CORRIDOR-RUNWAY.md)

Install stage_road, stage_decks, stage_backline and stage_call from this directory. The stage_lane mesh still dresses the open fenced crew lane. Each new assembly has one frame bone. Run `python models/stage2/wings.py` for the bbkit version. The shipped JDK fallback uses the same wings.json boxes and the stage_lane bbkit skeleton with a separate pixel painter. From the repository root run `java -cp <gson-2.14.jar> models/stage2/Wings.java` to validate the boxes, regenerate the embedded atlases and render the equipment preview. Every box is inset 0.1 model units on each face.
