# NEBUNIRU entrance

| Model | Ground footprint | Peak height | Cubes | Bones | Animation |
| --- | --- | --- | --- | --- | --- |
| nebuniru_entrance | 27 × 4.875 blocks | 23.8125 blocks | 261 | 13 | idle · 8 s loop |

Place at the resort entrance in place of the block gate and its text displays. Anchor at ground level in the centre of the passage, facing north (−Z). Rotate 90° for a passage running east–west. Both approaches have a BINE ATI VENIT welcome and a smiling face.

The two 4-block pylons contain ticket lanes. Keep the centre 19 blocks wide and 11 high clear. Allow roughly 5.5 blocks on either side of the centre in depth overhead for the orbit. The ground footprint stays inside the original 27 × 5 pad.

The static frame carries two flags, eight letter bones shared by the two faces, and the planet with its child ring. Bone names start with `ne_`. Start `idle` on spawn.

Run `python make.py` with Pillow and NumPy to regenerate the model and seven previews. The close-up crops the upper stage. The other views include bbkit’s scale figure.
