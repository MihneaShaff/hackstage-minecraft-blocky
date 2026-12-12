# NEBUNIRU · Arena A

Coordinates are world **X, feet Y, Z**. North is −Z. Follow the paired purple entrance signs south from **(−17, 80, 40)**. The generated area spans X −90…56, Z 40…175. Walkways and floors are real blocks. Use the doors and gates normally. Gatehouses mark permission boundaries for event staff. They do not enforce roles.

## Public and crew routes

| Destination | Getting there |
| --- | --- |
| FOH | Open the gate at (−17, 80, 68). Climb the five-wide stairs at Z 72. At Z 80 stand at X −21 for lighting or −13 for sound, Y 83, looking south. Technical racks run along the sides. |
| Follow spots | Inside the fence, take either exterior ladder at (−26 or −8, 80, 78). Step inwards onto the roof at Y 88 and walk to Z 83. The paired spot fixtures sit on the south parapet. The striped cable cover runs south from FOH to the satellite deck. |
| Viewing decks | VIP stairs begin at (−79 or 45, 80, 74) and reach Y 84. The accessible route at (20, 80, 65) gains two metres in four half steps and reaches the platform at Z 77. |
| Pit and stage | Take the side aisles around FOH. There are gates through the cross rail at Z 97. Use X −33 or −1 at Z 120, turn towards centre and ascend at X −27 or −7, Z 123. The stage front is (−17, 85, 128). |
| Runway and DJ | Walk north down the middle to (−17, 83, 107). Return south and take the steps at Z 131 to the booth. The DJ stands at (−17, 87, 137). Side steps lead down behind the desk. |
| Wings and roof | Follow the cable markings towards X −38 or 4. The rear wing stairs descend south from Z 142 to the shared crew lane at Z 148. At deck level, ladders at X −59 and 25, Z 143 reach the wing galleries at Y 98. Ladders at X −33 and −1, Z 145 reach the roof bridge at Y 105. |

## Backstage at ground level

Enter from the west checkpoint at **(−73, 80, 122)**. Turn west at Z 135 for passes and production, facing each other at X −82. Continue south past the power yard at (−80, 80, 153) to equipment storage at (−81, 80, 162). Follow the gold line east along Z 148 to both wing stairs.

* The dock stairs at X −56, Z 149 lead to the two loading bays at X −62 and −50, Y 82. The west truck is open at the back. The east ramp descends towards Z 158. Vehicle access is from the south.
* The orange crew terrace is at (−29, 80, 155), opposite the canteen door at (−28, 80, 164).
* The artist compound has one double gate at **(−6, 80, 150)**. Pass the cart bays to the cross street at Z 162. The green room is straight ahead at X −6, Z 166. Turn east for the six signed cabins. Doors 01–03 face south at Z 158, 04–06 face north at Z 166. Both rows use X 5, 16, 27.
* Continue east past the interview wall at X 32, Z 155. Artist dining is at X 45, Z 156. Make-up and wardrobe open onto the street at X 39 and 49, Z 166. Follow the east side of the terrace north to the pool at (46, 80, 142) and the villa at (46, 80, 134).

## Integration and checks

The site generator includes the arena. The standalone mainstage schematic has the same block geometry relative to the lip. Text displays are site props. Merge the `props` list in [arena-stage.yml](../layouts/arena-stage.yml) into NibiruProps alongside the stage models. Hanging arrays and banners use their top centre. All other origins are bottom centres.

[Zones](../shows/arena/zones.yml) and [fixtures](../shows/arena/fixtures.yml) are NibiruEvents configuration fragments, outside the cue directory. Preserve unrelated zones and anchors when merging. The 94 fixtures use 14 targets. The two discontinuous wing rows and converging FOH pair use numbered fixtures with shared groups so each chase follows physical order. Beam origins at the front edges of shelves include a small vertical lens clearance for block ray tracing.

Run `ro.nibiru.core.gen.stage.ArenaCheck` on the built core jar's classpath. It flood-fills the generated geometry, walks from the entrance through operable gates and doors, checks the operator views and rejects detached blocks or out-of-bounds writes. This is a geometry test. It does not simulate model animations or run a show.
