# Arena A stage pieces

Run `python models/stage/make.py` from the repository root with Pillow, NumPy and the sibling [stagefx](../stagefx/) folder. The generator uses the shared face painter and [bbkit](../../tools/bbkit.py). Each ID opens a yaw 35°, pitch 20° preview with the kit's scale figure. Geometry uses 16 units per block and one texel per unit. Origins sit at the base at Y = 0, with the front toward −Z.

Sizes are width × height × depth in blocks. These offsets follow [stage.yml](../../plugins/nibiru-events/plugin/src/main/resources/stage.yml) in right, up, forward order.

| ID | Blocks | Cubes | Bones | Animations | Location and mounting |
|---|---|---:|---|---|---|
| [stage_deck](preview/stage_deck.png) | 48 × 2 × 20 | 34 | structure | idle | Centre the underside near (−17, 83, 137) from stage_front. The small offsets separate the LED lip and plates from the block base. Align the side cut-outs with the stair wells. |
| [stage_truss_arch](preview/stage_truss_arch.png) | 52.13 × 21 × 2.19 | 29 | structure | idle | stage_truss [0, −19, 0]. Two 16-block towers support a 52-block span. The top rail sits at Y 105 and the laser mounts reach Y 106 and 108. |
| [stage_led_wall](preview/stage_led_wall.png) | 32 × 14 × 0.63 | 20 | structure | idle, animated atlas | Back of the deck, stage_front [0, 0, −17.5]. |
| [stage_side_screen](preview/stage_side_screen.png) | 10 × 14 × 0.63 | 20 | structure | idle, animated atlas | Side ledges, stage_front [±21.5, 0, −14.5]. |
| [stage_line_array](preview/stage_line_array.png) | 2.13 × 10.22 × 2.75 | 33 | structure | idle | Hang the top plate under the span. Place the bottom origin at stage_truss [±22, −13.25, 0.375]. |
| [stage_sub_stack](preview/stage_sub_stack.png) | 3 × 2 × 2 | 7 | structure | idle | Front corners at stage_front [±22, −5, 2.5625]. Two rear-facing cabinets under each fireworks_line rack form a four-block riser. |
| [stage_dj_booth](preview/stage_dj_booth.png) | 6 × 2 × 3 | 13 | structure | idle | Centre the booth on the walking surface at stage_front [0, 0, −10]. |

The lattice uses transparent cut-outs in the faces of the truss. Screen textures contain eight 512 × 512 atlas frames in a vertical PNG strip. Each frame lasts three ticks and repeats the stationary casing around the moving artwork. The script embeds the strip and frame timing in each model and exports the matching PNG and `.png.mcmeta` alongside it. The `idle` bone stays still.

See [Stage overlay](../../docs/STAGE-OVERLAY.md) for the block base, model deployment and undo procedure.
