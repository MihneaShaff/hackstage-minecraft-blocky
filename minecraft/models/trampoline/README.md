# Trampoline park models

Built by `make.py` with [bbkit](../../tools/bbkit.py). Placed by `TrampolinePlan.java`. Docs: [TRAMPOLINES.md](../../docs/TRAMPOLINES.md).

| id | size (blocks) | cubes | animation | where |
|---|---|---|---|---|
| `tramp_<colour>` (pink, cyan, gold, lime, orange, purple) | 5.3 x 1.1 x 5.3 | 50 | none | bed centre, y 80; the mat top sits at 1 block, on the barrier bed |
| `tramp_ring_<colour>` | 2.9 x 0.25 x 2.9, 2.5 inside | 20 | `idle`: one turn in 8 s, bobs 2 px | ring height over its bed |
| `tramp_sign` | 4 x 3.9 x 0.3 | 3 | none | north entrance, facing north |

Round parts are 16 boxes turned in 22.5 degree steps, never more than 45 degrees per box. Neighbouring tops sit 0.1 px apart so they do not z-fight.