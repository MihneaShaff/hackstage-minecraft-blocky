# Backstage models

[Placement and previews](../../docs/BACKSTAGE.md)

Run `python models/backstage/make.py` with NumPy and Pillow to build the kit with bbkit. Each row of `parts.json` specifies x, y, z, width, height, depth in sixteenths of a block, surface colour, light level and whether the matching PNG covers the north and south faces. Each static assembly has one frame bone. Deploy only the bbmodel files.

| bs_ suffix | Placement |
|---|---|
| luma, rivo, aura, kito, vela, nori, sola | At the cabin centreline, Y 80, Z 172.5. The entrance sign shares the furniture bone. |
| bulbuc, emagie, opa, ladita, transilvampira | Eight by three blocks, based at Y 80. The prints use the pixel badges from the corresponding demo screen art. |
| production, catering, pass, stage | Lit header signs on the containers, gate and both wing landings |
| cases, rider | Flight cases on the ground and production benches, fruit and bottles on catering counters |

The initial export used a local JDK fallback based on the bbkit route_opa template. Rebuilding with bbkit repaints the solid surfaces with its metal and neon palettes. Geometry and print dimensions come from the same source files.
