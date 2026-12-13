# Arena A backstage

![Backstage plan, north up](img/backstage/backstage.png)

The service lane replaces the old marquees south of the deck. Enter through the south gate, turn onto the lit lane at Z 163 and follow it to either end. The five steps at Z 155 through 151 lead north to Y 85. Turn inward at Z 149 onto the deck. The stage owns the rear wall, so both paths go around it. The yard occupies X -97 to 63, Z 160 to 176. The approaches at X -97 to -92 and 58 to 63 reach Z 144. The edit also clears two small tent ends at X -75 to -71 and 37 to 41, Z 156 to 159, and paves the gate apron. All edits stay outside the stage backup and the rack buffer at X -60 to 26, Z 153 to 159.

| Anchor | X, Y, Z | Use |
|---|---|---|
| backstage_gate | 47.5, 80, 178.5 | Outside the bars |
| backstage | 47.5, 80, 173.5 | Inside, facing north |
| artist_village | -16.5, 80, 163.5 | Facing Kito's cabin |
| backstage_west | -93.5, 85, 149.5 | Turn east |
| backstage_east | 60.5, 85, 149.5 | Turn west |

## Pass check

Right-click the bars at X 46 to 48, Z 176. The gate moves one person across, leaving the bars closed. Entry requires `nibiru.events.artist` (default false) or existing crew access, including operators and admins. Artists receive no FOH controls. A player whose [own show](YOUR-SHOW.md) is on is let through for exactly that time (`AccessZones.pass`); the stage manager who sells it stands outside the gate at X 50. Players can leave without a pass. Every five ticks the gate checks feet in the yard and wing approaches at Y 79 through 89 and returns visitors without access to the apron.

## Artist village

![Kito's entrance and privacy screen](img/stage/crew.png)

The dark oak doors at Z 166 are ten blocks apart. Solid spruce fronts and deepslate sides block the view from the lane. Step inside, turn two blocks left or right at Z 167 and pass the coloured screen at Z 168. It shields the room even with the door open. Doors are manually operated and unlocked. The existing artist and crew check applies at the yard boundary. See the [original interiors](img/backstage/artist-village.png) and [upgrade steps](FOH-CORRIDOR-RUNWAY.md#live-upgrade). From west to east the artists are Luma, Rivo, Aura, Kito, Vela, Nori and Sola. Each cabin pairs a lit nameplate and mirror with a sofa, equalizer artwork, patterned carpet, plants and a fruit and water table. Kito and Vela greet visitors. The runner points out catering at X 30, the stage manager directs artists to the east steps and security explains entry. Production and flight cases are at X -76.

![Partner fence artwork](img/backstage/partner-fence.png)

The 44 eight-block panels carry two-sided prints based on the five fictional screen badges. Iron bars provide collision. The previews use the block plan and model faces with simplified surroundings. Check lighting and orientation in the client.

## Install and recover

1. Install the new NibiruEvents JAR and all 18 `bs_*.bbmodel` files from [the model kit](../models/backstage/). Reload BetterModel and distribute its regenerated pack alongside the base pack. The prints are embedded. Without BetterModel the furniture, cases, signs and printed covers are absent.
2. Merge the five anchors in `zones.yml` and both `backstage-*` areas in `venue-staff.yml`. Keep the existing stage configuration and backups. Check for anchor overrides. The block plan uses absolute coordinates in `venues.world`, default `world`. Moving an anchor alone moves no buildings.
3. With the main stage built and the yard empty, run `/ne backstage build` as admin. Check `/ne backstage status` until active. Wait for edits to finish before reloads or site pastes. The venue saves original blocks to `data/venues/backstage.gz` before writing and marks completion with `backstage.live`. Protected block entities stop the edit. Keep the backup after an interruption.
4. Test entry, denial, exit and both wing routes. Inspect signs and fence seams after dark. Check the five staff positions, `/ne life check` (zero problems), `/ne brands check` (all OK), fireworks and the existing venues. Reload and revisit to check persistence.
5. Run `/ne backstage restore` before rebuilding, changing the footprint or restoring the main stage. This closes access checks, removes the models and staff, and returns the original blocks. Verify the marquees, gate apron and unmodified stage. A successful restore removes the backup.

## Building far from players
 venue edit (backstage, VIP, central, ziplines) holds plugin chunk tickets on all the chunks it touches until it ends (`VenueOverlay`), so `/ne backstage build` from the console finishes in seconds even when nobody is near. Before 0.6.9 the build waited on a chunk load for almost every block.
