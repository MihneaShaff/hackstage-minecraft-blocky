# Timeline — NIBIRU in Minecraft (blocky)

Live log for the organizers. Newest entries at the top. Times are Romania time (EET, UTC+2).

---

## 2026-12-12

### 11:30 — Beach, Please! main stage, first version, built on the server 🏗️
- A generator in NibiruCore (`/nibiru gen mainstage`) builds the stage from the measurements in the render: **191 × 229 × 30 blocks, 76,806 blocks placed in 1.4 seconds**.
- Includes: the green-and-black stage with stepped truss towers (peaks at 28 m), 4 screens, speakers, a catwalk + B-stage, the FOH tower, 5 delay towers, barriers, the lawn with the roundel and paths, the VIP side decks, the service yard with tents.
- Placement: the front of the stage at **0 80 120**, facing spawn (spawn is in the middle of the audience).
- It's also saved as a schematic (`nibiru-mainstage.schem`), so anyone can move it with WorldEdit; the area was backed up before placement.
- Previews: [front](references/renders/mainstage-v1-front.png) · [from above](references/renders/mainstage-v1-top.png)

![Main stage v1 — front view](references/renders/mainstage-v1-front.png)

### 11:25 — FastAsyncWorldEdit back on 26.4
- The team replaced WorldEdit with FastAsyncWorldEdit, but the uploaded version didn't support 26.4 and the server crashed on restart.
- Fix: installed the FAWE build with 26.4 support (from the official update still in review). The server is back up, FAWE works.
- Whitelist: **xScriN_** and **Askarion** were added.

### 11:05 — Render described: the main stage has dimensions 📐
- Astra 6.3 watched the video and wrote the builder's reference → [`references/nibiru-render/DESCRIPTION.md`](references/nibiru-render/DESCRIPTION.md).
- **Beach, Please! main stage** (likely; there's no visible sign in the clip): about **96 m wide × 24 m deep × 28 m tall**, green-and-black base, stepped truss towers (tallest ~28 m at 20 m from center), 4 vertical screens, a catwalk down to a B-stage, the FOH tower ~45 m in front, a lawn ~180 × 170 m up to the Ferris wheel.
- Also mapped: the circular black stage by the sea, the **NIBIRU FESTIVAL CITY** arch with the astronaut holding the pink planet, the 30 m Ferris wheel, the fair, the shop market, the courts, the silver dome, the *DARE TO DREAM* wall, the coastline with the breakwater.
- Included: color palette + Minecraft blocks for every material.
- Note: the video shows the site **during setup** (daytime, screens off), not the finished show.

### 10:54 — Server moved to Minecraft 26.4 ✅
- `blocky` now runs on **Paper 26.4** (the newest version). **26.3** players join through ViaBackwards; older versions are blocked.
- FastAsyncWorldEdit doesn't support 26.4 yet, so we're temporarily using **WorldEdit** (the official build with 26.4 support). FAWE comes back as soon as it's updated.
- Backup taken before the change. Checked: the world, the spawn block and the settings all carried over.

### 10:50 — GitHub repo connected
- The project is now on GitHub (`hackstage-minecraft-blocky`); this timeline updates with every step.

### 10:43 — Nibiru render video under analysis
- Downloaded the Nibiru promo render from Facebook (46 s, 1080p) → [`references/nibiru-render/render.mp4`](references/nibiru-render/render.mp4).
- An AI model (Astra 6.3) is watching the video and describing it: structures, dimensions, the main stage, layout, block palette → `references/nibiru-render/DESCRIPTION.md`.

### 10:42 — Server ready for building ✅
- `blocky` is running on **Paper 26.3** + **ViaVersion**, so it accepts **26.3 and 26.4** players.
- **Void** world with a bedrock block at **0 80 0** (spawn).
- Optimized for building: time frozen at noon, no weather, no mobs, nothing decays or grows on its own.
- Plugins: FastAsyncWorldEdit (building), NibiruCore (ours — waypoints, blueprints, spawn).
- Verified in the console: anchor block in place, gamerules applied, clean log.

### 10:39 — NibiruCore 0.1.0 plugin built
- `/spawn`, `/wp` (shared waypoints), `/fs` (fly speed), `/nv` (night vision).
- `/bp` — lays an image (the official map, renders) on the ground as colored blocks, to build over it at 1 block ≈ 1 m.
- Source: [`plugins/nibiru-core/`](plugins/nibiru-core/).

### 10:35 — Server reconfigured
- Full backup before any change.
- Switched from the Paper 26.4 alpha to 26.3 stable: the building tools (WorldEdit/FAWE) don't support 26.4 yet; 26.4 players join through ViaVersion.

### 10:30 — Research
- Nibiru = the resort in Costinești where *Beach, Please!* takes place. Found the official 2026 map (Arena, Central Stage, promenade, food corner, planet park, Ferris wheel, camping, beach).
- The official map was added to the server as a blueprint (`nibiru-site-2026.png`).

### 10:20 — Kickoff
- Identified the `blocky` server on Pterodactyl (fresh, no plugins, created at 10:14).
- Goal: recreate NIBIRU in Minecraft. First the *Beach, Please!* stage, then the map, minigames, food and activities.

---

Plan by phase: [`docs/ROADMAP.md`](docs/ROADMAP.md) · Technical server state: [`docs/SERVER.md`](docs/SERVER.md)
