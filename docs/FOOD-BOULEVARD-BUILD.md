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
