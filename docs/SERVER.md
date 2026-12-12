# blocky — server state

Pterodactyl server `blocky`, short id `f99886a5` (UUID `f99886a5-5b9b-4e36-86ff-43f4cc63995a`), host `shf`, port **8000**.

## Versions

| Part | Version | Why |
|---|---|---|
| Server | Paper **26.4** build 64 (alpha) | team decision: run the newest version |
| 26.3 clients | ViaBackwards **5.13.0** (+ ViaVersion 5.13.0) | lets 26.3 players join the 26.4 server |
| Blocked clients | everything below 26.3 (`block-versions: ["<26.3"]`) | only 26.3 and 26.4 are supported, and old protocols are exploitable |
| Building | FastAsyncWorldEdit **2.16.4-SNAPSHOT+5c61522**, the official CI build of 26.4 PR [#3761](https://github.com/IntellectualSites/FastAsyncWorldEdit/pull/3761) (`d956425`) | the team chose FAWE. No FAWE release supports 26.4 yet; swap in the official release once #3761 ships |
| Helpers | NibiruCore **0.2.1** (this repo, `plugins/nibiru-core`), compiled against the 26.4 API and the WorldEdit 7.4.6 API | anchor, waypoints, blueprints, structure generators |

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

## Access notes

- macOS privacy blocks reading the panel client key on the Desktop, so power and console go through the **Wings API on the host** (`127.0.0.1:81`, node token from `/etc/pterodactyl/config.yml`, read on the host and never copied).
- Rollback: stop, then restore the tarball above into the volume.
