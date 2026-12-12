# Stage fixtures

Run `python models/stagefx/make.py` from the repository root with Pillow and NumPy installed. The script writes self-contained BetterModel files and [previews](preview/) at yaw 35°, pitch 20° with bbkit's scale figure. Each ID below opens its preview. The preview shows the forward-facing rest geometry. The moving head parks with the dim glass facing out when `idle` plays.

Sizes are width × height × depth in blocks, rounded. All origins are on the mounting surface at Y = 0. North (−Z) faces the crowd. Offsets in [fixtures.yml](../../plugins/nibiru-events/plugin/src/main/resources/fixtures.yml) are in the anchor's right, up, forward frame.

| ID | Blocks | Cubes | Bones | Animations | Location and mounting |
|---|---|---:|---|---|---|
| [fx_flame_unit](preview/fx_flame_unit.png) | 1 × 1.25 × 1 | 12 | body → nozzle | idle, fire, hold | Six along the lip, one block forward of stage_front. Seat the feet on Y 85. |
| [fx_co2_jet](preview/fx_co2_jet.png) | 1 × 1.76 × 0.97 | 11 | body → nozzle | idle, blast | Four on stage_front, centred on the stand, outlet tipped toward the crowd. |
| [fx_firework_rack](preview/fx_firework_rack.png) | 1.5 × 1 × 1.5 | 22 | body | idle, launch | Five centred on fireworks_line, on the rear risers at Y 84. |
| [fx_laser_head](preview/fx_laser_head.png) | 1 × 0.63 × 0.94 | 8 | body → aperture | idle, on, strobe | Four on stage_truss and one at its centre two blocks higher. Face the lens north. |
| [fx_moving_head](preview/fx_moving_head.png) | 1.25 × 1.5 × 1 | 14 | base → yoke → head | idle, on, sweep, strobe | Centre each base one block below stage_truss. Keep room for the four-second ±60° pan and ±20° tilt. |
| [fx_blinder](preview/fx_blinder.png) | 1.25 × 1.25 × 0.56 | 9 | body | idle, on, flash | Two banks on the front posts, 12 blocks either side of stage_front and three up. |

The nozzle moves an indicator behind a one-pixel window to switch between cyan, dark and orange. The moving head rotates between a lit optic and an unlit cap. `fire`, `blast`, `launch` and `flash` play once. All other clips loop back to their first pose.

The [texture rules](../../docs/TEXTURE-STYLE.md) apply to the shared face painter used by both packs. It checks every swatch against the face dimensions. See [Stage FX](../../docs/STAGE-FX.md#bettermodel-fixture-bodies) for action mapping and [Stage overlay](../../docs/STAGE-OVERLAY.md) for deployment.
