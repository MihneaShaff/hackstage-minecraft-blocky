# NEBUNIRU furniture

Run `python make.py` with Pillow and numpy. All models have one static bone and no animations. Anchor at ground level under the centre, facing north (−Z). Seat coordinates are local (X, Y, Z) in blocks at the cushion or bench surface. Rotate offsets and compass directions together. ± indicates two places. The preview figure is 1.8 m tall.

| Model | X × Y × Z (blocks) | Cubes | Location | Seats |
|---|---|---:|---|---|
| `fur_lounger` | 0.88 × 1.24 × 1.94 | 15 | Beach | (0, .49, 0) N |
| `fur_parasol` | 2.48 × 2.62 × 2.48 | 25 | Beach | — |
| `fur_folding_chair` | 0.88 × 1.21 × 0.91 | 15 | Beach | (0, .48, -.06) N |
| `fur_flamingo` | 1.50 × 0.94 × 1.79 | 15 | Beach | — |
| `fur_lifeguard` | 0.94 × 2.19 × 1.25 | 19 | Beach | (0, 1.5, 0) N |
| `fur_picnic` | 2.25 × 0.75 × 1.88 | 13 | Food court | (±.5625, .47, −.75) S and (±.5625, .47, .75) N |
| `fur_bar_table` | 0.94 × 1.10 × 0.94 | 11 | Food court | — |
| `fur_bar_stool` | 0.56 × 0.75 × 0.56 | 11 | Food court | (0, .75, 0) N |
| `fur_stall` | 3.31 × 2.54 × 1.44 | 29 | Food court | — |
| `fur_menu` | 2.62 × 2.44 × 1.01 | 8 | Food court | — |
| `fur_bins` | 1.56 × 1.17 × 0.75 | 18 | Food court | — |
| `fur_sofa` | 2.12 × 1.04 × 0.94 | 17 | Festival | (±.5, .475, −.125) N |
| `fur_beanbag` | 1.12 × 0.84 × 0.98 | 8 | Festival | (0, .475, −.125) N |
| `fur_festoon` | 3.30 × 3.12 × 0.56 | 27 | Festival | — |
| `fur_dj` | 2.25 × 1.16 × 0.94 | 9 | Festival | — |
| `fur_speakers` | 1.00 × 2.00 × 0.81 | 10 | Festival | — |
| `fur_arrows` | 1.62 × 2.44 × 0.31 | 14 | Festival | — |
| `fur_planet` | 1.97 × 1.53 × 1.00 | 12 | Festival | (0, .48, −.125) N |

Each unit of geometry spans one texel. The generator checks face artwork against the cube dimensions and runs the Minecraft texture lint before saving. The menu board is sized for full Romanian labels at that resolution.

The lifeguard platform and high stool are elevated seats. The flamingo is decorative. The festoon includes six glowing pendant lamps. Anchor at the pole and repeat every 3 blocks along local +X. The final cord end needs a support. The sign arrows are intentionally blank.
