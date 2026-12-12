# blocky — server state

Pterodactyl server `blocky`, short id `f99886a5` (UUID `f99886a5-5b9b-4e36-86ff-43f4cc63995a`), host `shf`, port **8000**.

## Versions

| Part | Version | Why |
|---|---|---|
| Server | Paper **26.4** build 64 (alpha) | team decision: run the newest version |
| 26.3 clients | ViaBackwards **5.13.0** (+ ViaVersion 5.13.0) | lets 26.3 players join the 26.4 server |
| Blocked clients | everything below 26.3 (`block-versions: ["<26.3"]`) | only 26.3 and 26.4 are supported, and old protocols are exploitable |
| Building | WorldEdit **7.4.7-SNAPSHOT** CI build #7751 (`9715df1`) | the first build with 26.4 support (EngineHub PRs #3061/#3064). FAWE has no 26.4 build yet (its PR #3761 is open), so switch back to FAWE when it ships |
| Helpers | NibiruCore **0.1.1** (this repo, `plugins/nibiru-core`), compiled against the 26.4 API | anchor, waypoints, blueprints |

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

## Access notes

- macOS privacy blocks reading the panel client key on the Desktop, so power and console go through the **Wings API on the host** (`127.0.0.1:81`, node token from `/etc/pterodactyl/config.yml`, read on the host and never copied).
- Rollback: stop, then restore the tarball above into the volume.
