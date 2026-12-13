# The live server, ready to run

A copy of the NEBUNIRU server as it ran live on 2026-12-13 at 07:30 (Romania time): the map, every plugin jar, and every config. This is what players join at `hackstage.shaff.dev`.

## What is inside
| Path | What |
|---|---|
| `world/` | The whole map: the resort, beaches, Lunapark, plaza, skatepark, stage (59 MB) |
| `plugins/*.jar` | NibiruCore 0.5.2, NibiruEvents 0.8.2, NibiruUI 0.3.1, NibiruShop 0.1.1, NibiruFood 0.1.1, NibiruCourier 0.1.1, NibiruSkate 0.1.1, NibiruPlaza 0.1.0, NibiruProps 0.1.0, BetterModel 3.9.0, FastAsyncWorldEdit 2.16.4 snapshot (PR 3761), WorldGuard 7.0.21, ViaVersion and ViaBackwards 5.13.0 |
| `plugins/<name>/` | Plugin configs, BetterModel models, the resource pack sources (`NibiruCore/resourcepack/base`), undo data for the coast, recolor, stage and venues |
| `server.properties`, `bukkit.yml`, `spigot.yml`, `config/` | Server settings (100 slots, online mode, no whitelist, two-line MOTD) |
| `server-icon.png` | The server list icon ([source](../icon/README.md)) |

## Left out on purpose
- **Mojang and Paper code:** `server.jar`, `libraries/`, `versions/`, `cache/` and BetterModel's `.cache/`. Download Paper yourself (below).
- **Player data:** `world/players`, NibiruCore `playerdata`, `points.yml` and `telemetry`, NibiruEvents `analytics`, points, scores and limits, the prize wheel wins, the shop journal (IRL reward codes), `usercache.json`, `ops.json`, `whitelist.json`, banned lists.
- **Logs, crash reports, old jars (`*.disabled`), config backups (`*.bak*`, `pre-*`), backup archives**, the leftover `ItemsAdder` folder (the plugin is no longer installed), FAWE history and clipboards, the built resource pack zip (`/nebuniru pack build` makes it again).
- **Secrets:** `management-server-secret` is `[REDACTED]`, and the server's IP in the pack URL and the wheel site URL is `[REDACTED]`.

## Run it
1. Java 25. Download **Paper 26.4 build 64** from papermc.io and save it here as `server.jar`.
2. `echo eula=true > eula.txt` (you accept the Minecraft EULA).
3. Fill the redactions:
   - `server.properties`: `management-server-secret=` (any long random string, or turn the management server off);
   - `plugins/NibiruCore/config.yml`: `resource-pack.url` to `http://<your address>:7009/nibiru-pack.zip`;
   - `plugins/NibiruEvents/wheel.yml`: `site.public-url` to `http://<your address>:7010/`.
4. `java -Xmx6G -jar server.jar --nogui`. Ports: 8000 (game), 7009 (pack), 7010 (prize wheel site).
5. In the console: `nebuniru pack build`, put the printed sha1 in `plugins/NibiruCore/config.yml` under `resource-pack.sha1`, then `nebuniru reload`.
6. Op yourself (`op <name>`). Players join in adventure mode; WorldGuard protects the whole map ([flags](../worldguard/global-flags.txt)).

Built from source in [`../../plugins`](../../plugins); the deploy history is in [`../../docs/SERVER.md`](../../docs/SERVER.md).
