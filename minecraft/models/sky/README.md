# NEBUNIRU sky traffic

Run `python3 models/sky/make.py` with Pillow and NumPy. Each ship has one bone, a bottom-centre anchor and a nose pointing north. No baked animations. SkyTraffic supplies position and heading from the core clock.

| ID and preview | Approximate size X × Y × Z (m) | Cubes | Loop centre and period |
| --- | --- | ---: | --- |
| [sky_saucer](preview/sky_saucer.png) | 8.3 × 5.2 × 8.1 | 42 | −55 155 −24, 337 s |
| [sky_bus](preview/sky_bus.png) | 5.5 × 4.1 × 10.8 | 45 | 110 147 156, 301 s |
| [sky_cargo](preview/sky_cargo.png) | 6 × 4.1 × 11.6 | 40 | −131 160 −133, 457 s |
| [sky_taxi](preview/sky_taxi.png) | 3.6 × 3.6 × 5.9 | 53 | 140 136 −74, 241 s |

Copy all four bbmodels to BetterModel/models before startup. See [COAST](../../docs/COAST.md).
