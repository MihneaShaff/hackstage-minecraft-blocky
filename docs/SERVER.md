# blocky — server state

Pterodactyl server `blocky`, short id `[REDACTED]` (UUID `[REDACTED]`), host `[REDACTED]`, port **[REDACTED]**.

## Versions

| Part | Version | Why |
|---|---|---|
| Server | Paper **26.3** build 273 (stable) | WorldEdit/FAWE only support up to 26.3; Paper 26.4 is still alpha |
| 26.4 clients | ViaVersion **5.13.0** | lets 26.4 players join the 26.3 server |
| Building | FastAsyncWorldEdit **2.16.3** | fast large edits, `//undo` |
| Helpers | NibiruCore **0.1.0** (this repo, `plugins/nibiru-core`) | anchor, waypoints, blueprints |

The panel variables are pinned to `MINECRAFT_VERSION=26.3` and `BUILD_NUMBER=273`, so a reinstall can't jump to an alpha build.

## World

- Void (`minecraft:flat`, air layer, `the_void` biome, features/structures off). Vanilla settings only, so the world doesn't depend on any plugin.
- Anchor block: bedrock at **0 80 0**, spawn on top of it.
- Gamerules (set by NibiruCore every start): time locked at noon, weather off, mob spawning off, random ticks 0, fire spread 0, no fall damage, no block drops.
- `server.properties`: creative, peaceful, spawn-protection 0, view 12 / simulation 6, whitelist **on**.

## Deploy log

| When (UTC) | Change | Evidence |
|---|---|---|
| 2026-12-12 08:34 | Stopped; full backup `[REDACTED]` (sha256 `3ab6d66c…f591`) | tar verified |
| 2026-12-12 08:35 | Paper 26.4-64 → 26.3-273 (sha256 `2279e4e0…1364` verified); world + generated configs reset; void properties | |
| 2026-12-12 08:35 | ViaVersion-5.13.0 (`f496d232…`), FAWE-Paper-2.16.3 (`ee8c30a1…`), Modrinth sha512 verified | |
| 2026-12-12 08:41 | NibiruCore-0.1.0 (`d785b5a6…3bf4`) + blueprint images | |
| 2026-12-12 08:42 | Started: clean log, no warnings. `execute if block` checks: bedrock 0 80 0 ✔, air around ✔; time 6000 ✔ | console via Wings |

## Access notes

- Private access details [REDACTED]
- Rollback: stop, then restore the tarball above into the volume.
