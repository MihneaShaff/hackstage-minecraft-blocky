---
name: nebuniru-experience
description: Build or extend a NEBUNIRU Minecraft resort experience in our style. Use for requests to make a new attraction, ride, brand booth, mini-game, NPC scene or zone, show moment, menu, Blockbench model or venue from this repo's designs.
---

# Build a NEBUNIRU experience

## 1. Read the brief and find the owner

- Read [CLAUDE.md](../../../CLAUDE.md), the [README tour](../../../README.md) and
  [RESORT-PLAN.md](../../../minecraft/docs/RESORT-PLAN.md). Identify the plot, audience,
  how a guest starts, what they do, what they see or earn and how the experience resets.
- Pick the matching rows in the [experience map](references/experience-map.md).
  Read those docs and trace one working example from its config to the owning plugin.
  A roadside booth and a multiplayer plaza court use different plugins.
- Compare the closest [in-game views](../../../minecraft/docs/img/showcase/README.md)
  with the maps and renders in [minecraft/references/](../../../minecraft/references/).
  Use the current resort plan for land and names. Older references show earlier branding.
- Work on a separate branch. Keep paths, queues and exits clear and stay inside the
  assigned plot. Preserve overlay backups. Never regenerate the whole live site.

## 2. Apply the resort rules

- [ ] Follow [TEXTS.md](../../../minecraft/docs/TEXTS.md). Players see **NEBUNIRU**, a
  **resort** (`statiune`). Never show "festival", "NIBIRU" or "Beach, Please!".
  Write Romanian through MiniMessage, with no diacritics anywhere players can see,
  including signs, art, models, NPCs, help and the web. Keep internal identifiers intact.
- [ ] Invent fictional `demo-*` parody brands with original names, colours and logos.
  Real brands or artists require their agreement first.
- [ ] Never change a teammate's plugin to fit yours. Integrate via APIs, events or
  config. Check [CORE-API.md](../../../minecraft/docs/CORE-API.md) for shared services.
  Use `PointsBank` for payouts and respect the daily cap. Handle unavailable services.
- [ ] Shows use named anchors, never coordinates. Derive time from `Instant` and the
  start instant, never tick counts. Send particles and sound only to the audience.
  Hide entities by default with `setVisibleByDefault(false)`, show them to viewers
  with `showEntity` and remove them when finished.
- [ ] Keep live per-player trackers and entities. Never rebuild a model on a timer.
  When the model, position and facing match, repair only missing pieces. A promoter
  replaces the click box. See [ACTIVATIONS.md, 0.8.6](../../../minecraft/docs/ACTIVATIONS.md)
  and test repeated placement for flicker.
- [ ] Follow [STYLE.md](../../../minecraft/docs/STYLE.md) for block silhouettes, depth
  and clustered palettes. Use models for detail. Follow vanilla
  [TEXTURE-STYLE.md](../../../minecraft/docs/TEXTURE-STYLE.md) and the
  [model rules](../../../minecraft/models/README.md) with 16 texels per block,
  3–5 tones per colour, hard pixels, light from above and no cubes thinner than one unit.

## 3. Implement and verify

Extend the nearest example in the map. Preserve existing IDs and document how to merge
new defaults into installed YAML. Bump **every changed plugin's version** before building
(NibiruEvents uses [gradle.properties](../../../minecraft/plugins/nibiru-events/gradle.properties),
NibiruPlaza uses [build.gradle.kts](../../../minecraft/plugins/nibiru-plaza/build.gradle.kts)).

Run builds and tests on the test host through [minecraft/tools/rt](../../../minecraft/tools/rt)
from the repo root. Never run Java, Gradle, a server or a client on the Mac.
Adapt this booth example to each changed plugin and include all changed text sources.
Pass explicit paths to the text checker because the remote sync excludes Git metadata.

```sh
minecraft/tools/rt sh 'cd minecraft/plugins/nibiru-events && ./gradlew build'
minecraft/tools/rt sh 'cd minecraft && python3 tools/check_texts.py plugins/nibiru-events/plugin/src/main models/festival'
```

- Require a nonzero file count and zero text findings. Inspect lettering in images
  and assembled strings by eye. For NPCs run `minecraft/tools/rt sh 'python3 minecraft/tools/validate_life.py'`.
  For programme acts run `minecraft/tools/rt sh 'python3 minecraft/tools/check_shows.py'`.
- For models run the pack generator, e.g. `minecraft/tools/rt sh 'python3 minecraft/models/festival/make.py'`.
  [bbkit.py](../../../minecraft/tools/bbkit.py) runs lint on `save()`. Require **0 rule
  breaks** for every model, even if the script exits successfully. Inspect previews.
- Stage the new jar, config and any rebuilt pack on the test rig per the feature doc.
  Confirm the new version in the log. Reserve a shared slot only when ready to play.

```sh
minecraft/tools/rt rig up
# Play the round or scene, then capture the result while the rig is running.
minecraft/tools/rt shot /tmp/nebuniru-experience.png
minecraft/tools/rt rig down
```

Check entry, completion, leaving mid-action, rejoining and a second viewer outside
the audience. Run relevant checks from the map. Capture screenshots of the interaction
and result. Always run `minecraft/tools/rt rig down` even after a failure.

## 4. Ship together

- Update the matching English Markdown docs in the same commit, including changed
  commands, YAML, setup and recovery. Link new systems from [README.md](../../../README.md).
- Add an English organizer entry at the top of the day's [TIMELINE.md](../../../TIMELINE.md)
  section using `TZ=Europe/Bucharest date '+%F %H:%M'`.
- Sync with `origin/main`, recheck affected work and open a PR against `main`. Include
  the guest walkthrough, plugin versions, checks, screenshots and untested cases.
  Leave merging and live deployment to the coordinator. Log actual deploys in
  [SERVER.md](../../../minecraft/docs/SERVER.md) with UTC time, change and evidence.
