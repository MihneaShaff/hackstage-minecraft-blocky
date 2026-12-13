# Public server and protection

Since 2026-12-13 06:28 (Romania time) the live server is open to everyone: no whitelist, reachable on the host's public address. Since 06:37 WorldGuard protects the whole map.

## Address
- Game port **8000**, resource pack on **7009**, prize wheel site on **7010**. They are bound on the host's public IP as well as on the team's Tailscale IP, so the team's old address keeps working.
- The public IP is not written in Git (see [SERVER.md](SERVER.md#local-configuration)). It is the node's public address in the panel.
- How it was done: three panel allocations on node 1 (`<public ip>:8000`, `:7009`, `:7010`) assigned to the blocky server, a Wings sync (`POST /api/servers/<uuid>/sync`), then a restart. Wings recreates the container with the new port bindings at each start.
- The live `NibiruCore/config.yml` `resource-pack.url` and `NibiruEvents/wheel.yml` `site.public-url` point at the public IP, so players from outside get the pack and the site link.

### DNS (SRV record)
A SRV record has to point at a host name, not at an IP. Two records:

| Type | Name | Value |
|---|---|---|
| A | `mc.<domain>` | the public IP (on Cloudflare: **DNS only**, grey cloud) |
| SRV | `_minecraft._tcp.play.<domain>` | priority `0`, weight `5`, port `8000`, target `mc.<domain>` |

Players then type `play.<domain>`, with no port.

## What changed for players
- `white-list=false` in `server.properties` (and `/whitelist off`).
- The server list shows two lines (the old MOTD said "NIBIRU build server"): **NEBUNIRU » statiunea de pe plaja » 26.3 + 26.4** and **Roata • Zipline • Skate • Mancare • Scena**, in pink, yellow, aqua, green and gold. The exact line is in [`server/motd.properties`](../server/motd.properties); paste it over `motd=` in `server.properties` and restart (written on live at 06:50, shown from the next restart).
- The [NEBUNIRU server icon](../server/icon/README.md) is ready, not on the server yet. Copy `server-icon.png` beside `server.properties` and restart the server.
- `join-gamemode: adventure` in the live `NibiruCore/config.yml` (it was `creative`): a stranger can talk to NPCs, ride and play, but cannot break or place blocks. Ops are also set to adventure on join; `/gamemode creative` after joining.
- **NibiruCore 0.5.2**: `nibiru.wp.manage` (create and delete shared waypoints) is `op` instead of `true`.

## WorldGuard
- WorldGuard **7.0.21** from Modrinth (built for 26.3, runs on Paper 26.4-64 with FAWE 2.16.4; sha512 checked). It was tried first on the test server, on a copy of live.
- The flags are on the `__global__` region of `world`, the list is in [`server/worldguard/global-flags.txt`](../server/worldguard/global-flags.txt). The main ones: `block-place deny`, `block-break deny`, `invincible allow`, `mob-spawning deny`, `pvp deny`, `chest-access deny`, no explosions, no fire, no decay, melting, growth or copper weathering, no item frame or painting breaking, no ender pearls.
- `interact`, `use` and `ride` are set to **allow** on purpose: seats, rides, the skate board, NPC clicks and doors keep working. `water-flow` and `lava-flow` are left alone, because the zipline water lift needs flowing water.
- `config.yml`: `mobs.block-plugin-spawning: false`. With the default `true` and `mob-spawning deny`, WorldGuard would cancel every NPC our plugins spawn.
- Deny message (`deny-message`, in config and as a flag): "Asta e decor: in statiune nu se strica si nu se construieste."
- Ops bypass the regions (WorldGuard's default `op-permissions: true`), so the team keeps building. FAWE edits and plugin pastes are not affected.

Tested as a non-op player on the test server: NPCs still spawn, a placed block is refused with the message (left), an op places it (right), the Ferris wheel seats you and the skate board mounts in the park.

![Placing as a player and as an op](img/resort/worldguard_place.jpg)

To change a flag: `/rg flag -w world __global__ <flag> <allow|deny>`, then update `global-flags.txt`. To undo everything: stop, delete `worldguard-bukkit-7.0.21.jar` and `plugins/WorldGuard`, start.
