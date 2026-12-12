# Dă-i la cap!

Run `python3 models/whack/make.py` from the checkout with Pillow and NumPy installed. The generator uses the UI planet artwork and bbkit. Copy the five generated bbmodel files to BetterModel's models directory and include its generated assets in the festival pack. The game module owns placement and animation.

| ID | Width × height × depth in blocks, approx. | Cubes | Animations | Anchor |
| --- | --- | ---: | --- | --- |
| whack_cabinet | 5.03 × 3.31 × 3.94 | 132 | static | Floor centre, front north |
| whack_mole | 0.75 × 0.81 × 0.61 | 23 | pop, idle, hit, hide | Opening centre at deck level |
| whack_mole_gold | 0.75 × 0.91 × 0.61 | 27 | pop, idle, hit, hide | Same, bonus target |
| whack_bomb | 0.86 × 0.88 × 0.56 | 21 | pop, idle, hit, hide | Same, avoid the crab |
| whack_hammer | 1.08 × 1.40 × 0.55 | 13 | static | Handle base, optional prop |

Target sizes exclude the animated stars. All bone names start with the model ID. In cabinet coordinates, columns sit at x = −21, 0, 21 units and the three rows at (y, z) = (14, −20), (17, −2), (20, 16). Divide by 16 for blocks. Play pop for 180 ms, switch to looping idle, then play hit for 340 ms or hide for 200 ms before closing the tracker.

![Cabinet](preview/whack_cabinet.png)
![Gold mole](preview/bonus.png)
