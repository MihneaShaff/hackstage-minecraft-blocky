# Experience map

Read the rows that match the brief. Update the linked guides when their behaviour,
formats or commands change. Combine rows for a ride with an attendant or a booth with a model.

## NibiruEvents

Start with [EVENTS-MODULE.md](../../../../minecraft/docs/EVENTS-MODULE.md).
Package paths below are relative to [minecraft/plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/](../../../../minecraft/plugins/nibiru-events/plugin/src/main/java/ro/nibiru/events/).
YAML paths are relative to [minecraft/plugins/nibiru-events/plugin/src/main/resources/](../../../../minecraft/plugins/nibiru-events/plugin/src/main/resources/).

| Experience and guide | Code and shipped config | What to check on the rig |
|---|---|---|
| Ride or attraction · [RIDES.md](../../../../minecraft/docs/RIDES.md) | `rides/` uses `rides.yml`, `zones.yml` and attendants from `life.yml`. | Run `/ne rides status`, board, sneak off early and check the landing. |
| Games corner or zipline · [ZIPLINES.md](../../../../minecraft/docs/ZIPLINES.md) | `fair/` uses `fair.yml`. `venue/ZipRides.java` uses `ziplines.yml`. | Check the operator, room to play and a clear exit. |
| Brand Quest booth or solo game · [BRAND-EXPERIENCES.md](../../../../minecraft/docs/BRAND-EXPERIENCES.md), [ACTIVATIONS.md](../../../../minecraft/docs/ACTIVATIONS.md), [POINTS.md](../../../../minecraft/docs/POINTS.md) | Trace `activation/Games.java` and `activation/Signature.java`. Connect `brands.yml` and `activations.yml` to `zones.yml` anchors, `life.yml` promoter and `screens.yml` playlist. | Run `/ne brands check`. Approach from the route sign, play through the promoter, then retry during cooldown and check the balance. |
| NPC zone, intro or operator · [ZONE-LIFE.md](../../../../minecraft/docs/ZONE-LIFE.md) | `life/LifeService.java` reads areas and operators in `life.yml`. Set centres in `zones.yml` and overlay cast in `venue-staff.yml`. | Run `/ne life check` with overlays active. Check homes, paths, dialogue and that one click starts one action. |
| Show or effect · [SHOW-ENGINE.md](../../../../minecraft/docs/SHOW-ENGINE.md), [EFFECTS.md](../../../../minecraft/docs/EFFECTS.md), [EVENTS.md](../../../../minecraft/docs/EVENTS.md) | `show/`, `fx/`, `fixture/`. Start from `shows/main-stage-demo.yml`, resolve anchors in `zones.yml`, rig in `fixtures.yml`, music in `tracks.yml` and schedule in `events.yml`. | `/ne show play <id>` rehearses for everyone online. Verify audience isolation with a zoned event. Check stop and cleanup. |
| Sponsored moment or scheduled act · [PROGRAMME.md](../../../../minecraft/docs/PROGRAMME.md) | `sponsor/` uses `programme/moments.yml` and `brands.yml`. Acts use `programme/`, `programme/programme.yml` and `shows/programme/`. | Use `/ne moment start <id>` or `/ne program start <act>` so the stage rig is present. Check the return to music. |
| Venue overlay · [LANDMARKS.md](../../../../minecraft/docs/LANDMARKS.md), [RESORT.md](../../../../minecraft/docs/RESORT.md) | Trace `venue/VenuePlan.java` and `venue/VenueOverlay.java`. Match `zones.yml` and `venue-staff.yml` to the build. Market counters use `food.yml`, panels use `fences.yml`. | On a copy, exercise build, status and restore. Verify the original blocks and neighbours after restore. |

## Other owners and shared assets

The paths below start at the repository root.

### Multiplayer pavilion game

Read [PLAZA-GAMES.md](../../../../minecraft/docs/PLAZA-GAMES.md) and
[BRAND-PLAZA.md](../../../../minecraft/docs/BRAND-PLAZA.md). Follow the host and round in
[NibiruPlaza](../../../../minecraft/plugins/nibiru-plaza/src/main/java/ro/nibiru/plaza/),
then the mechanics in its [games](../../../../minecraft/plugins/nibiru-plaza/src/main/java/ro/nibiru/plaza/games/).
Use `minecraft/plugins/nibiru-plaza/src/main/resources/plaza.yml` for settings,
`minecraft/layouts/brands.json` for courts and `minecraft/layouts/brands.yml` for identity.
Keep the original booths intact. Try solo and group play, leaving early and replaying.

### Menu or destination

Read [MENUS.md](../../../../minecraft/docs/MENUS.md) and the [NibiruUI guide](../../../../minecraft/plugins/nibiru-ui/README.md).
Build module pages in the calling plugin with [Menus.find()](../../../../minecraft/plugins/nibiru-core/api/src/main/java/ro/nibiru/core/api/menu/Menus.java).
Use module-prefixed page IDs and contribute your own transparent card art up to 48 × 48 px.
NibiruUI owns `minecraft/plugins/nibiru-ui/src/main/resources/menus.yml` for fixed pages and
`minecraft/plugins/nibiru-ui/src/main/resources/festival.yml` for destinations and the timetable.
Run `/nebuniru ui check` and test clicks, back and the window fallback without the pack.

### Building or clickable beach scene

Check [RESORT-PLAN.md](../../../../minecraft/docs/RESORT-PLAN.md) before placing blocks.
NibiruCore owns [plot generators](../../../../minecraft/plugins/nibiru-core/plugin/src/main/java/ro/nibiru/core/gen/resort/).
Use [minecraft/layouts/](../../../../minecraft/layouts/) for shared points, models and boxes.
For Big Top and beach interactions follow [CIRCUS.md](../../../../minecraft/docs/CIRCUS.md),
[NibiruCircus](../../../../minecraft/plugins/nibiru-circus/src/main/java/ro/nibiru/circus/),
`minecraft/plugins/nibiru-circus/src/main/resources/props.yml` and `minecraft/layouts/decor.json`.

### Blockbench model or prop

Read the matching pack guide under `minecraft/models/*/README.md`, for example
[booths](../../../../minecraft/models/festival/README.md), [plaza props](../../../../minecraft/models/brands/README.md)
or [rides](../../../../minecraft/models/rides/README.md). Edit its generator, such as
[minecraft/models/festival/make.py](../../../../minecraft/models/festival/make.py), using
[minecraft/tools/bbkit.py](../../../../minecraft/tools/bbkit.py). Keep the origin at floor level,
front towards local −Z and bones limited to the body and moving parts. Regenerate the
Blockbench files and previews. Update the pack README with IDs, size, animation and placement.
Check the [texture audit](../../../../minecraft/docs/TEXTURE-AUDIT.md) and
[resource pack guide](../../../../minecraft/docs/RESOURCE-PACK.md). Verify the merged pack
at eye level, from a distance and at night.
