# blocky — server state

Pterodactyl server `blocky`, short id `f99886a5` (UUID `f99886a5-5b9b-4e36-86ff-43f4cc63995a`), host `shf`, port **8000**.

## Versions

| Part | Version | Why |
|---|---|---|
| Server | Paper **26.4** build 64 (alpha) | team decision: run the newest version |
| 26.3 clients | ViaBackwards **5.13.0** (+ ViaVersion 5.13.0) | lets 26.3 players join the 26.4 server |
| Blocked clients | everything below 26.3 (`block-versions: ["<26.3"]`) | only 26.3 and 26.4 are supported, and old protocols are exploitable |
| Building | FastAsyncWorldEdit **2.16.4-SNAPSHOT+5c61522**, the official CI build of 26.4 PR [#3761](https://github.com/IntellectualSites/FastAsyncWorldEdit/pull/3761) (`d956425`) | the team chose FAWE. No FAWE release supports 26.4 yet; swap in the official release once #3761 ships |
| Helpers | NibiruCore **0.4.0** (this repo, `plugins/nibiru-core`), compiled against the 26.4 API and the WorldEdit 7.4.6 API | anchor, waypoints, blueprints, structure generators |
| Models | BetterModel **3.9.0** built from source + `patches/bettermodel-3.9.0-paper-26.4.patch` | animated Blockbench models via item displays; generates `plugins/BetterModel/build.zip` |
| Events | NibiruEvents **0.3.0** running, **0.3.1** staged for the next restart (this repo, `plugins/nibiru-events`), compiled against the 26.3 API (`api-version 26.3`, runs on 26.4) and the NibiruCore 0.4.x API | shows, stage FX on the music (flames, lasers, CO2, confetti, streamers, haze, water, sparks), Arena A stage overlay, living zones (NPCs and intros), LED screens, brand activations, NIBIRU points and the HUD; core module `events`; `/ne`, `/nibiru events` |
| Menus | NibiruUI **0.1.0** (this repo, `plugins/nibiru-ui`) | welcome window, menus, map, programme, passport, event bar. Also serves the server pack at `http://100.86.240.33:7009/nibiru-pack.zip` (Tailscale, like the game port) |

The panel variables are pinned to `MINECRAFT_VERSION=26.4` and `BUILD_NUMBER=64`. Only bump the build on purpose, after testing it.

## World

- Void (`minecraft:flat`, air layer, `the_void` biome, features/structures off). Vanilla settings only, so the world doesn't depend on any plugin.
- Anchor block: bedrock at **0 80 0**, spawn on top of it.
- Gamerules (set by NibiruCore every start): time locked at noon, weather off, mob spawning off, random ticks 0, fire spread 0, no fall damage, no block drops.
- `server.properties`: creative, peaceful, spawn-protection 0, view 12 / simulation 6, whitelist **on**.

## Deploy log

| When (UTC) | Change | Evidence |
|---|---|---|
| 2026-12-12 08:34 | Stopped; full backup `/var/backups/pterodactyl/blocky-pre-nibiru-20261212T083438Z.tar.gz` (sha256 `3ab6d66c…f591`) | tar verified |
| 2026-12-12 08:35 | Paper 26.4-64 → 26.3-273 (sha256 `2279e4e0…1364` verified); world + generated configs reset; void properties | |
| 2026-12-12 08:35 | ViaVersion-5.13.0 (`f496d232…`), FAWE-Paper-2.16.3 (`ee8c30a1…`), Modrinth sha512 verified | |
| 2026-12-12 08:41 | NibiruCore-0.1.0 (`d785b5a6…3bf4`) + blueprint images | |
| 2026-12-12 08:42 | Started: clean log, no warnings. `execute if block` checks: bedrock 0 80 0 ✔, air around ✔; time 6000 ✔ | console via Wings |
| 2026-12-12 08:52 | Stopped; backup `/var/backups/pterodactyl/blocky-pre-264-20261212T085234Z.tar.gz` (sha256 `2c4df2d8…76e9`) | tar verified |
| 2026-12-12 08:53 | Paper 26.3-273 → **26.4-64** (sha256 `0836f930…6bea` verified). FAWE 2.16.3 and NibiruCore 0.1.0 archived to `/var/backups/pterodactyl/blocky-archived-plugins/`. Added ViaBackwards-5.13.0 (`e4917afc…`, Modrinth sha512 verified), WorldEdit 7.4.7-SNAPSHOT b7751 (`7a98179d…`), NibiruCore-0.1.1 (`28c66fb5…`) | |
| 2026-12-12 08:54 | Started on 26.4: clean log; WorldEdit uses the native `v26_4` adapter; world upgraded with the anchor intact; gamerules kept. ViaVersion `block-versions: ["<26.3"]` | console via Wings |
| 2026-12-12 09:02–09:09 | Teammate (panel subuser) deleted WorldEdit 7.4.7 and uploaded `FastAsyncWorldEdit-Paper-2.16.2-SNAPSHOT.jar` (`89d5d433…`, pre-26.4) | panel activity log |
| 2026-12-12 09:19 | Restart to load NibiruCore 0.2.0 → FAWE 2.16.2 failed (`NoSuchFieldError CONFIGURED_FEATURE`) and crashed startup (`NoCapablePlatformException` in the help map) | crash-reports 09.19.21 / 09.19.36 |
| 2026-12-12 09:26 | Archived FAWE 2.16.2 to `blocky-archived-plugins/`; installed FAWE 2.16.4-SNAPSHOT PR #3761 build (`ba3bdeb1…`). Clean start, FAWE uses the `v26_4` adapter | |
| 2026-12-12 09:27 | NibiruCore 0.2.1 (`bf9dc6f5…`; 0.2.0 used the removed `minecraft:chain` id, now `iron_chain`; all ids checked against the 26.4 `Material` list) | |
| 2026-12-12 09:28 | `nibiru gen mainstage paste` → 191×229×30, 76,806 blocks at 0 80 120 in 1.4 s; area backed up as `nibiru-mainstage-before-1797067680.schem`. 10/10 `execute if block` spot checks passed | console via Wings |
| 2026-12-12 10:29 | Backup before the site build: `/var/backups/pterodactyl/blocky-pre-site-20261212T102926Z.tar.gz` (sha256 `c7fed6a7…44b0`), taken after save-all flush + save-off | |
| 2026-12-12 10:30 | NibiruCore 0.3.0 (`12d15b8d…7a59`); 0.2.1 archived. `nibiru gen site scan`: 76,807 blocks in the site volume = stage v1 only (no teammate builds) | console via Wings |
| 2026-12-12 10:30 | `nibiru gen site paste`: v1 stage box cleared, 1,486,024 blocks in 3.7 s, 1,297 display props. 7/7 `execute if block` checks passed (anchor, Ferris hub, chess, spleef, big top, sea, swirl). Zone waypoints added to `waypoints.yml` | console via Wings |
| 2026-12-12 10:34 | NibiruCore 0.3.1 (`c9cfc8d8…2b05`): beach/sea fix. Re-paste: 1,750,530 blocks in 8.3 s; props removed 1,297 / spawned 1,297 (regeneration is idempotent) | console via Wings |
| 2026-12-12 11:17 | ItemsAdder 4.0.18 (Garden build) + ProtocolLib 5.5.0-SNAPSHOT on 26.4 → IA fails (`NoSuchMethodError GsonComponentSerializer$Builder.legacyHoverEventSerializer`; its FastNbt NMS table stops at 26.3). Plugins backup `blocky-plugins-pre-ia-20261212T111730Z.tar.gz`. Allocation 100.86.240.33:**7009** added to blocky for pack hosting | console via Wings |
| 2026-12-12 11:22–11:24 | Test boots on Paper 26.3-273 (IA: "server version not supported") and 26.2-135 (NibiruCore: api-version 26.3 unsupported). Backups: `blocky-pre-263-20261212T112220Z.tar.gz`, `blocky-world-264-20261212T112220Z/`, `blocky-configs-264-20261212T112402Z/`; the 26.2 tree is in `blocky-discarded-262-*` | |
| 2026-12-12 11:25 | Team decision: stay on 26.4. Back to Paper **26.4-64** (fill API sha256 verified), 26.4 configs + world restored from backup, FAWE PR3761 restored, panel vars 26.4/64 + Wings sync | |
| 2026-12-12 11:29–11:40 | ItemsAdder 5.0.0-beta-9 (`c9e1d8be…`): needs NativePackets; NativePackets 0.1.16 (sha256 verified, also with a local 26.4 descriptor) refuses the runtime ("NOT SUPPORTED"); IA 5 hits the same `legacyHoverEventSerializer` error. Both archived; the server shut down after the failure, then restarted clean. World checks 7/7 + props present | console via Wings |
| 2026-12-12 11:57 | World backup `blocky-world-pre-032-20261212T115716Z.tar.gz` (after save-all flush); NibiruCore 0.3.2 (`4a87d051…a033`): parody murals, silent disco, selfie wall, air clears for the removed 0.3.1 letters/parkour/spleef. Re-paste: 1,799,051 blocks in 8.5 s; props removed 1,297 / spawned 1,366. 6/6 checks (billboard, old letters gone, watermelon, disco, old parkour gone, anchor) | console via Wings |
| 2026-12-12 12:35–12:37 | Plugins backup `blocky-plugins-pre-bm-*.tar.gz`. **BetterModel 3.9.0** built from source in Docker (temurin 25) on the host, with `patches/bettermodel-3.9.0-paper-26.4.patch` (drop nms v1_21_R3–R5; skip cloud's native Brigadier, which fails on 26.4 with `ClassNotFoundException ArgumentTypeInfos`). Jar `ebd94cd1…0cb0a9`. NibiruCore 0.3.2 rebuilt (`fd5a72f1…1538`, chat prefix NEBUNIRU). Log: "Minecraft version: 26.4.0, NMS version: V26_R3", `/bm` OK, pack at `plugins/BetterModel/build.zip` (not hosted yet) | console via Wings |
| 2026-12-12 13:12–13:13 | Restarted without an in-game notice (team's call). Stopped; full backup `blocky-pre-ui-20261212T131231Z.tar.gz` (sha256 `b16adc0f…1f75`). NibiruCore 0.3.2 → **0.4.0** (`af32c8a3…b71d`), **NibiruUI 0.1.0** (`1d176824…f57e`); 0.3.2 archived. Core config: added the 0.4.0 sections, pack url and sha1 `3b4d589a…fcc3` (zip bytes differ per machine, so always use the sha1 the server prints). Log: 12 waypoints migrated, module `ui` enabled, `/nibiru ui check` 248 screens / 0 notes, pack downloads with the right sha1, BetterModel still loads. Not yet seen in a real client | console via Wings |
| 2026-12-12 13:39–13:48 | Deployed from Askarion's machine through the panel client API (no SSH from Windows). 2 players online (Askarion, xScriN_); restarted without an in-game notice, on Askarion's request. Backup first: `save-all flush` + `save-off`, archive `/backup-pre-events-0.2.0-20261212T134734Z.tar.gz` (150.5 MB: world, plugins, config, root configs), `save-on`. Uploaded **NibiruEvents 0.2.0** (`8603d5c2…9148`, 207,337 bytes) to `plugins/`. Restart: clean start in 13.2 s on Paper 26.4-64. Log: "Conectat la NibiruCore 0.4.0 ca modulul 'events'", 30 fixtures (14 groups), 13 anchors, 3 shows, 1 track; `/nibiru modules` → ui + events enabled; `/ne fixture list`: every fixture finds its anchor; no NibiruEvents warnings. Our FX assets are not in the server pack yet (core base pack not rebuilt) | panel client API (command + latest.log) |
| 2026-12-12 13:59–14:00 | Rebuilt all three plugins from the repo. Nothing to replace: NibiruEvents is the same jar (`8603d5c2…`); NibiruCore has no source change since 0.4.0 was deployed (the bytes differ only per build machine); NibiruUI's only change after its deploy is a config default (`max-wait-seconds: 90`) the server config already has. Backup `/backup-pre-pack-20261212T135918Z.tar.gz` (10.3 MB: `plugins/NibiruCore`, `plugins/NibiruEvents`, the three Nibiru jars). **Server pack:** the repo's `resourcepack/assets` (30 files: FX textures, beam/cone/glow/CO2 models, fonts, sounds, lang) copied into `plugins/NibiruCore/resourcepack/base/`; `/nibiru pack build` → 95 files, sha1 `52317536ea8a7dd672f473254af784d3a1e15dca` (the zip served on :7009 checked against it); core `config.yml` `resource-pack.sha1` updated (only that line). Restart with 2 players online, on Askarion's request: clean start in 13.4 s, modules ui + events enabled, `/nibiru pack` shows the new sha1 | panel client API (command + latest.log) |
| 2026-12-12 15:05–15:06 | Deployed from Askarion's machine through the panel client API. 2 players online (Askarion, xScriN_). `save-all flush` + `save-off`, archive `/backup-pre-fx-life-20261212T150538Z.tar.gz` (158.5 MB: world, plugins, config, root configs), `save-on` | panel client API |
| 2026-12-12 15:07–15:08 | 13 stage and fixture models (`models/stage`, `models/stagefx`) put into `plugins/BetterModel/models/`; `/bm reload` → 15 models, 2,754 files. Core 0.4.0 can't include other plugins' packs, so `assets/bettermodel/` from `BetterModel/build.zip` and the repo's `resourcepack/assets` (57 files: new FX textures, HUD font and coin, transparent WHITE boss bar) were unpacked into `plugins/NibiruCore/resourcepack/base/`. `/nibiru pack build` → 2,873 files, sha1 `7e925e75251585470f97a6b6a932d8df437df6f2` (the zip served on :7009 checked against it); core `config.yml` `resource-pack.sha1` updated (only that line). After the next `/bm reload` with new models, repeat this step (or move to core 0.4.1 `resource-pack.include`) | panel client API |
| 2026-12-12 15:09 | NibiruEvents 0.2.0 → **0.3.0** (`a4922273…5440`); 0.2.0 renamed to `.jar.disabled`. The server's `fixtures.yml`, `zones.yml` and `brands.yml` were unchanged defaults, so they were renamed to `*.bak-0.2.0` and the new defaults were copied on start, along with `life.yml`, `screens.yml`, `activations.yml`, `stage.yml` and `shows/mega-demo.yml`. Restart: clean start in 18.7 s. Log: 7 brands, 21 anchors, 4 shows, 5 activations, 16 living zones (49 NPCs), 7 LED screens, 42 fixtures (25 groups). BetterModel finished loading after our enable, so 6 fixture models were reported missing; fixed by `/ne reload` | panel client API (command + latest.log) |
| 2026-12-12 15:10 | `/ne stage build`: 75,951 blocks of the old Arena A stage saved (`/ne stage restore` puts them back), overlay built, 20 BetterModel stage pieces active | panel client API |
| 2026-12-12 15:13 | NibiruEvents **0.3.1** (`d2035c30…60bb`) uploaded, applied at the next restart: it retries BetterModel models after server load, so no `/ne reload` is needed after a restart. 0.3.0 renamed to `.jar.disabled` (the running server keeps its open file) | panel client API |
## Access notes

- From Askarion's Windows machine there is no SSH to the host: deploys go through the **panel client API** (`http://shf/api/client/servers/f99886a5/...`: files, upload, power, command) with a client key the owner pastes for that session and revokes afterwards. The key is never written to the repo.
- The panel's backup limit is **0**, so panel backups are impossible. Before a deploy, take a server-side archive instead: `save-all flush` + `save-off`, `files/compress` of `world`, `plugins`, `config` and the root configs, then `save-on`.

- macOS privacy blocks reading the panel client key on the Desktop, so power and console go through the **Wings API on the host** (`127.0.0.1:81`, node token from `/etc/pterodactyl/config.yml`, read on the host and never copied).
- Rollback: stop, then restore the tarball above into the volume.
