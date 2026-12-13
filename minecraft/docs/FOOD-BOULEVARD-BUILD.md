# NEBUNIRU food boulevard

Build NibiruCore on the host. Run `/nebuniru gen food` to save the schematic or `/nebuniru gen food paste` to back up and build in the current world. The origin is fixed at 0 80 0 because the order points are absolute. Keep the printed backup name. Restore with `//schem load <backup>` followed by `//paste -o`. The paste skips air, so restore before replacing a previous design.

## Layout for NibiruFood

Run `tools/rt sh 'bash models/food10/export.sh'` from the repository root. This compiles the generator without Bukkit, writes [the layout](../layouts/food.json), then checks the final blocks and routes on both levels. The pass is the free tile on the guest side of the counter. Locators use the free tile in front of the rack. Kiosk points face the screen two blocks ahead. Seat Y is the surface of the stair tread (80.5 or 87.5), yaw faces the table. Table Y is the top of the upper slab. Both lanes of the stair go from Y 80 to 87.

Each restaurant has three kiosks, four indoor tables, four on the street terrace (50–53), five on the roof (100–104), and 38 seats. Nine static placements per building include three kiosks, the marquee, mascot, kitchen board, number rack and two wayfinding signs. The ordering plugin owns proximity, staff, food, trays and active locators.

| Doors (X Z) | Landmark |
| --- | --- |
| 10 278 | MineDonalds, double gold arch and pixel face |
| 10 330 | KMC, striped octagonal chicken tub with orange handles |
| -30 278 | Burger King Kong, four palm turrets and a crowned gorilla |
| 50 278 | Pizza Hat, curled brim and a moustached slice |
| -70 278 | Subwai, elevated train with a sandwich conductor |
| 90 278 | Taco Bloc, twin bell towers and a taco mariachi |
| -30 330 | Starbarks, singing terrier and steaming espresso mug |
| 50 330 | Dunkin' Donkey, glazed doughnut arch, bucktoothed donkey and illuminated bakery case |
| -70 330 | SpringTimid, twin flower conservatories and a shy pastry |
| 90 330 | Saorma Cosmica, illuminated saucer and revolving kebab |

## Installation and review

Install all the [food10 models](../models/food10/README.md) under BetterModel/models and rebuild the served pack. Build NibiruFood with the exported layout in the checkout, or put the current JSON in `plugins/NibiruCore/modules/food10/food.json` before starting the server. An override wins over the layout embedded in the jar. The block generator can be used without the module. NibiruFood supplies the nearby model displays, order status screens, interactions, guests and staff. It also supplies the hand sprites and menu cards for all 60 dishes.

The block export covers X −90 through 110 and Z 236 through 372, Y 78 through 106. There are 600 service points, including ten order-ready screens, 130 tables, 380 seats, 30 region boxes and 106 model anchors. Each restaurant contributes nine one-bone placements except Saorma Cosmica, whose spit adds one moving bone. The street contributes twelve snack signs and four directories. One active locator adds two bones, one tray adds one. These counts exclude NPCs, screen text and interaction entities.

The client route starts at X 10 Z 290, looking north. The stairs in MineDonalds start at X 19–20 Z 270 and ascend north. The other row mirrors the route. Run `/nebuniru food10 check` after pasting to check waiter paths against the server's block collision shapes.

[Offline elevations](img/food10/elevations.png) show the two rows from the centre avenue with approximate colours. The top row looks south. The bottom row looks north. These omit the models so the block silhouettes can be reviewed separately.
