# Da-i la cap!

Run `python3 models/whack/make.py` from the checkout with Pillow and NumPy installed. The generator draws the side planet at 19 × 14 pixels with bbkit. Copy the five generated bbmodel files to BetterModel's models directory and include its generated assets in the resort pack. The game module owns placement and animation.

| ID | Width × height × depth in blocks, approx. | Cubes | Animations | Anchor |
| --- | --- | ---: | --- | --- |
| whack_cabinet | 5.00 × 3.31 × 3.94 | 101 | static | Floor centre, front north |
| whack_mole | 0.75 × 0.88 × 0.63 | 8 | pop, idle, hit, hide | Opening centre at deck level |
| whack_mole_gold | 0.75 × 0.94 × 0.63 | 12 | pop, idle, hit, hide | Same, bonus target |
| whack_bomb | 0.88 × 0.81 × 0.63 | 12 | pop, idle, hit, hide | Same, avoid the crab |
| whack_hammer | 1.13 × 1.44 × 0.63 | 8 | static | Handle base, optional prop |

Target sizes exclude the animated stars. All bone names start with the model ID. In cabinet coordinates, columns sit at x = −21, 0, 21 units and the three rows at (y, z) = (14, −20), (17, −2), (20, 16). Divide by 16 for blocks. Play pop for 180 ms, switch to looping idle, then play hit for 340 ms or hide for 200 ms before closing the tracker.

`hit` and `hide` hold below the well floor until the tracker closes. For a north-facing cabinet use Bukkit yaw 180° on every BetterModel tracker and add the listed offsets directly to the cabinet centre. When rotating the cabinet, rotate the offsets by the change from 180°.

![Cabinet](preview/whack_cabinet.png)
![Gold mole](preview/bonus.png)
