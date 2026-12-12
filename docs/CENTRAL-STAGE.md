# Central Stage

Stand at X 192, Y 80, Z -217 and look south. The original 37-degree landmark had a 61-block base, curved magenta arch, inset lamp wall and two thin speaker strips. The new stage faces north across a paved audience area. A barrier leaves both five-wide stairways open. The 37 by 14 deck at walking height 82 carries a DJ riser, two elevated speaker stacks, three illuminated panels and a roof on four towers.

## Installing the three venue overlays

1. Paste the NibiruCore site first. The default world is `world`. If you change `venues.world` in `config.yml`, match the world in `zones.yml`. The block plans use fixed site coordinates.
2. Install the NibiruEvents JAR and [base pack](RESOURCE-PACK.md). Copy the eight [venue models](../models/venues/) alongside the [stage models](STAGE-OVERLAY.md) in `plugins/BetterModel/models/`. Run `/bm reload` and distribute the rebuilt BetterModel pack. To regenerate venue models run `python models/venues/make.py` from the repository root.
3. On existing servers merge the new anchors from `zones.yml`, arrays and presets from `fixtures.yml`, NPC entries from `life.yml` and revised shows into the installed files. The plugin copies missing defaults at startup and keeps existing files. Include `venue-staff.yml` and `shows/central-stage-demo.yml`.
4. With the area empty run `/ne central build` and check `/ne central status` until active. The [VIP](VIP.md) and [zipline](ZIPLINES.md) commands work independently. All three require `nibiru.events.admin` for construction. Run `/ne life check` after opening.

## Rehearsal

Run `/ne show play central-stage-demo` for a 20-second wash and sweep. The four `central-heads` hang at `central_roof` (192.5, 96, -174.5). Two `central-wash` fixtures sit at `central_front` (192.5, 82, -186.5). Both anchors face north. Use `/ne fixture central-rig off` to darken both groups. The fixtures and booth staff are active only with this overlay.

## Closing and recovery

Stop shows and clear the site before `/ne central restore`. Wait for status to report inactive before repasting or rebuilding. Each venue saves block states in `plugins/NibiruEvents/data/venues/<name>.gz` before edits begin. A `.live` marker records completion. Keep both files together across restarts. If interrupted after backup, use restore first. A protected block stops the edit. Check the logged location and preserve any inventory before retrying. Restore replaces later edits within the plan.

## Orientation (0.7.0)
 stage faces **south**: lit front edge at Z -174, stairs and the pit barrier at Z -173..-169, crowd area Z -168..-160; LED backdrop at Z -185..-183. Anchors `central_front` and `central_roof` are at Z -174.5 with yaw 0, so the rig, the DJ and the steward (`venue-staff.yml`, offsets in the anchor's frame) turned with it. The overlay now clears and paves Z -201..-160. A server with the old (north-facing) build runs `/ne central restore` with the old plugin first, then `/ne central build`.

## DJ booth (0.7.2)

The deck has the main stage's DJ booth (`stage_dj_booth`: decks and mixer, facing the crowd) on a deeper riser (X 188..196, Z -183..-179). The FOH console (`stage_mixer`) it used before belongs at the front of house, not on stage. The DJ NPC stands behind the booth (`venue-staff.yml`, offset `[0, 1, -7]`).
