<h1 align="center">NEBUNIRU in Minecraft</h1>
<p align="center"><strong>Blocky Studios · Hackstage.ai · Booth 039</strong><br>
A playable resort for online creator events and in-person LAN activations.</p>

<p align="center"><img src="docs/img/readme/arena-a.jpg" width="100%" alt="Front view of Arena A with a crowd, stage lights, flames and fireworks"></p>

**In NEBUNIRU, players deliver parcels for eMagie and earn points they can spend on a turn behind the DJ decks at Arena A.** For one song, they control the lights, smoke and flames while other players cheer from the crowd.

We are [Blocky Studios](https://blockystudios.com/). We build in-game brand activations in Minecraft and Roblox. A brand can run a delivery race with a creator and their online community, then invite visitors at a LAN event to beat the creator’s time.

At Hackstage.ai we built **NEBUNIRU**, a Minecraft Java server inspired by the NIBIRU resort. We usually write a story that connects the missions. For this prototype we focused on 3D modelling, ride physics, full-screen menus and synchronised shows to explore what the standard game client can do.

**Plug-and-play for visitors.** Join the demo server with Minecraft Java and accept its resource pack. No extra client mods are needed.

[Try the demo](#a-tour-for-the-judges) · [See the map](#inside-the-resort) · [Campaign results](#brand-activations-we-have-built) · [Build timeline](TIMELINE.md) · [AI and tools](#declarations-hackstage-rules-art-52)

## A tour for the judges

| Stop | What to try | What we built |
| --- | --- | --- |
| **1. Find your way** | Open the main menu or type `/warp`. Pick a destination and check the programme. | A live map, a passport and illustrated menus shared by the resort's activities. |
| **2. Work a shift at eMagie** | Talk to Viorica Viteza, choose a delivery tour and follow the sparks to your first customer. | A visible backpack and a route that recalculates when you go off course. Try five express deliveries against the clock or carry two fragile parcels without breaking them. |
| **3. Play Arena A** | Spend points with `/scena`. Choose guitar, microphone or the DJ desk and pick one of nine songs. | A backstage queue, playable instruments, a crowd that cheers, player-controlled effects and a daily leaderboard. |
| **4. Spend your points** | Visit `/magazin`, try on merch and spin the 3D wheel. Check `/inventar` or open the companion wheel with `/ne site`. | Two reward experiences. People nearby can watch the shop wheel spin. The website keeps a personal prize history. |

<p align="center">
<img src="docs/img/menus/warp.jpg" width="49%" alt="The illustrated destination menu">
<img src="docs/img/programme/yourshow-dj.jpg" width="49%" alt="A player controlling the main stage from the DJ desk">
</p>

The shop and web wheel use **demo rewards**. Ticket discounts, VIP access and merchandise are examples for a future campaign. A partner would agree the prizes and redemption process before launch. The [web demo](web/README.md) also works without a Minecraft session.

## Inside the resort

<p align="center"><img src="docs/img/readme/resort.jpg" width="100%" alt="NEBUNIRU seen from above the audience, with the main stage facing the camera"></p>

*We rendered the aerial view and the concert above from the project world and models. The crowd and fireworks illustrate a show. The menu and DJ images are in-game captures.*

**Between shows**, visitors can explore ten fictional brand pavilions, ride the Ferris wheel and roller coaster, link tricks in the skatepark or take the zipline to the beach. Ten restaurants take kiosk orders and send a waiter to the player's table. The resort also has football, basketball, padel, giant chess, a timed maze and a trampoline park.

**On stage**, performers follow the programme, move from the microphone to the runway and react to each section of a track. The show engine synchronises screens, moving lights, lasers, smoke, flames and fireworks. A host can run a sponsored moment between songs. For an artist reveal, we could hide clues around the resort and bring everyone to Arena A for the premiere.

**Latest playtest changes.** We added illustrated menu cards for food, shopping, skating, deliveries and the programme. In [Your Show](docs/YOUR-SHOW.md) (NibiruEvents 0.8.1), the DJ can see over the console, the scoreboard opens after the player leaves the stage, and the screens return to their playlists when the act ends. See the [build log](TIMELINE.md) for what we deployed and which activities still need live testing.

## What a sponsor can measure

A player who comes back to beat a friend's delivery time has a reason to remember the brand. That shared experience can build a stronger connection than a generic ad.

- **Online.** A creator hosts a challenge and fans join from home. Blocky Studios designs live events for up to **5,000 participants**. The hackathon demo has no published concurrency benchmark.
- **At a LAN booth.** A visitor can try a 40-second parcel-sorting round while friends watch. Players with more time can explore the resort on a delivery tour.
- **Afterwards.** Our [campaign reports](docs/BRAND-REPORTS.md) count unique players, repeat players, completed rounds and time near a stand. Organisers can export the results as HTML or Markdown. For a live campaign we would also measure unique viewers, peak concurrent attendance, seven-day returns and sponsor recall before and after the event.

We would quote a fixed production and integration fee for each campaign. A report would separate sponsorship revenue from sales of virtual items after platform fees.

## Brand activations we have built

Our previous work includes **LEGO, eMAG, NVIDIA, OMEN, ASUS, PepsiCo, Mountain Dew, Carrefour, Rețele Electrice and Alka**. These are portfolio examples. The hackathon demo uses fictional brands and artists.

| Previous Blocky Studios project | Result |
| --- | --- |
| [Rețele Electrice at Gaming Marathon](https://blockystudios.com/projects/gaming-marathon-play-together-2026/) | The Minecraft livestream with iSilent passed **158,000 YouTube views**. Visitors later played the electricity map on PCs at [Bucharest Gaming Week](https://blockystudios.com/projects/bgw-2026-goo-goo-retele-electrice/). |
| [eMAG × Caravana iSilent](https://blockystudios.com/projects/emag-isilent/) | We built four Minecraft challenges with a live top-ten leaderboard for **seven cities and 21 days of in-person play**. |

## Why Minecraft and Roblox?

**Minecraft** reached a record [155 million monthly active users](https://www.microsoft.com/en-us/investor/events/fy-2026/earnings-fy-2026-q1) in Microsoft's October 2025 report. [Xbox reported over 425 million copies sold](https://news.xbox.com/en-us/2026/10/08/introducing-xp/) in October 2026. A familiar game makes it easy for visitors to sit down and try the first challenge.

**Roblox branded experiences** let a partner build a game of its own. In [Roblox's Warner Bros. case study](https://brands.roblox.com/case-studies/beetlejuice-beetlejuice-reach-fandom), visitors to the Beetlejuice experience showed an 11 percentage point lift in intent to see the film in cinemas. [Roblox reported 138 million daily active users](https://s27.q4cdn.com/984876518/files/content_files/Q3-2026-Earnings-Shareholder-Letter.pdf#page=13) on average in Q3 2026. These are platform and campaign figures, measured separately from our demo.

Our companion project **Hai la Plajă!** explores this idea through a browser prototype with a promenade race, a pier sprint and a rhythm game. For Roblox, we propose a sponsored clue trail, an artist reveal and a collectible avatar accessory. Both concepts are designed for plug-and-play access without extra mods. This repository contains the Minecraft server and its web wheel. The companion prototype is a separate project.

---

## Declarations (Hackstage rules, Art. 5.2)

What we used to build this project, and which parts were made by AI or with its help.

### AI tools

| Tool | Used for |
|---|---|
| **Claude Code** (Anthropic; model Claude Opus 5.5) | The main development agent for the **NibiruEvents** module. It planned, wrote and tested the code; built 3D models, textures and the resource pack; ran server deployments; wrote the documentation and the first README. It also coordinated parallel Claude sub-agents (for example rides, chess and maze, Beraria). |
| **OpenAI Codex CLI** (model gpt-6.3-astra) | Parallel tasks on NibiruEvents, each reviewed and merged by Claude Code. These include the stage overlay and delay towers, brand stands, silent disco, the food court, the backstage, Space Theatre and The Fool, padel and NPC opponents, stage wings and the FOH corridor, and the market and partner fences. Codex also helped build the web wheel, prepare the two Blender renders and update this pitch. |
| **T3 Code** | The coding app the team used for the core plugin (see the footer). |
| **Claude API** (at runtime, optional) | `/ne report` writes a plain-language summary of a brand campaign. Without an API key it falls back to a fixed template. |

### How much is AI-generated
- **NibiruEvents** (`plugins/nibiru-events`), its models (`models/`), generated textures, NPC skins, the resource pack additions, tests and docs were **generated by AI** (Claude Code and Codex). The team directed the features, playtested the server, reported bugs and decided what shipped.
- **NibiruCore, NibiruUI and NibiruWhack** (by teammate ey) were made with AI coding assistance (T3 Code). Their author can detail the split.
- **Human work:** the concept and the business model, the festival knowledge, the art direction, in-game testing and feedback, and every decision about what goes live.

### Libraries and server software
- **Paper** server and `paper-api` (26.3 / 26.4), Adventure / MiniMessage (bundled with Paper), **paperweight-userdev** (NibiruUI build)
- **BetterModel** (3D models in game, `bettermodel-bukkit-api`), **WorldEdit** (`compileOnly`, NibiruCore), **ItemsAdder** (optional resource pack delivery), **ViaBackwards** (older clients)
- **JUnit 5** (tests), **Gradle** (build), **JDK 25**
- **Blender** for the two README renders, **Pillow** for textures and previews, **NumPy**, **moderngl** and **PyYAML** for project tools.

### Data and reference material
- No machine-learning datasets were used or trained.
- Build references: the official NIBIRU 2026 site map and a render video of the main stage (`references/`), used to place zones and stages.
- Minecraft's own font texture is referenced, not copied, for the cinematic HUD. No textures from third-party mods are used.
- The demo uses fictional brand identities. Portfolio examples come from Blocky Studios. The platform and campaign figures link to their original reports.

## Submission for the judges

Follow the build through the [timeline](TIMELINE.md) and two AI conversations. The transcripts preserve the original languages. Sensitive details are marked `[REDACTED]`.

- [Server setup and the first map](chat-history/2026-12-12-blocky-map-and-server.md)
- [Menus, playtests and resort integration](chat-history/2026-12-12-13-event-ui-and-menus.md)

**All rights reserved.** The team provides this repository for Hackstage evaluation. See the [terms for viewing and reuse](license.md).

## Documentation for the team
- **Roadmap:** [docs/ROADMAP.md](docs/ROADMAP.md)
- **Plan of the current big update (land, interfaces, who writes what):** [docs/RESORT-PLAN.md](docs/RESORT-PLAN.md)
- **Words players see, the checker and `/ne texts fix`:** [docs/TEXTS.md](docs/TEXTS.md)
- **Server state and deploy log:** [docs/SERVER.md](docs/SERVER.md)
- **Public server and protection (no whitelist, public address, SRV record, WorldGuard flags):** [docs/PUBLIC-SERVER.md](docs/PUBLIC-SERVER.md)
- **Core API for modules:** [docs/CORE-API.md](docs/CORE-API.md)
- **Full-screen menus for any module:** [docs/MENUS.md](docs/MENUS.md)
- **Path finder** (walkable routes for couriers, waiters and guides): [docs/PATHFINDER.md](docs/PATHFINDER.md)
- **eMagie deliveries** (tours on foot with a backpack, parcels and a trail of sparks): [docs/COURIER.md](docs/COURIER.md)
- **Brand plaza games** (ten pavilions, ten one-minute games for 1 to 8 players, started at each pavilion's host): [docs/PLAZA-GAMES.md](docs/PLAZA-GAMES.md)
- **Events module (concerts, artist reveals, brand campaigns):** [docs/EVENTS-MODULE.md](docs/EVENTS-MODULE.md)
- **Stage FX, operator console and beat-synced presets:** [docs/STAGE-FX.md](docs/STAGE-FX.md) · [docs/MUSIC-SYNC.md](docs/MUSIC-SYNC.md)
- [Backstage, artist village and partner fence](docs/BACKSTAGE.md)
- [Ziplines, the games corner, balloon gallery and high striker](docs/ZIPLINES.md) / [Central Stage](docs/CENTRAL-STAGE.md) / [Arena A VIP lounges](docs/VIP.md)
- [The programme: artists who perform on their stages by the timetable, and sponsored moments on the main stage](docs/PROGRAMME.md)
- [Your show: a player buys the main stage for one song with points and plays it](docs/YOUR-SHOW.md)
- **[NEBUNIRU Shop](docs/SHOP.md):** merch to wear, the IRL Rewards wheel with ticket codes, `/inventar`, `/castiga` · [its building, models and merch art](docs/SHOP-BUILD.md)
- [docs/BIOME.md](docs/BIOME.md): the brighter green resort biome (datapack, `/ne biome paint`).
- [docs/BLOCK-CONNECTIONS.md](docs/BLOCK-CONNECTIONS.md): `/ne blocks connect` joins glass panes, iron bars, fences and walls.
- **[The Big Top and the beach scenes](docs/CIRCUS.md)**: human cannon, hammer tower, trapeze, popcorn, 60 funny beach models (`plugins/nibiru-circus`) · [placement contract](docs/CIRCUS-BUILD.md)
- [Space Theatre and The Fool](docs/LANDMARKS.md)
- **Living site (NPCs and zone intros, LED screens, brand activations, NIBIRU points):** [docs/ZONE-LIFE.md](docs/ZONE-LIFE.md) · [operator NPCs](docs/ZONE-LIFE.md#operators-npcs-that-do-the-action) · [Hype Play hall](docs/HYPE-PLAY.md) · [docs/SCREENS.md](docs/SCREENS.md) · [docs/ACTIVATIONS.md](docs/ACTIVATIONS.md) · [docs/POINTS.md](docs/POINTS.md)
- **Cinematic tour for the presentation video (camera shots, titles, dancing crowd, stage host, OBS recording guide):** [docs/CINEMATIC.md](docs/CINEMATIC.md)
- **[Arena A stage overlay](docs/STAGE-OVERLAY.md)** · [Stage wings, fenced crew lane and runway](docs/FOH-CORRIDOR-RUNWAY.md) · [Festival models](models/stage2/README.md) · [Stage pieces](models/stage/README.md) · [Fixture bodies](models/stagefx/README.md) · [Texture style rules](docs/TEXTURE-STYLE.md)

## Server
Paper 26.4 + ViaBackwards (26.4 and 26.3 clients), void world, anchor at `0 80 0`.

## Resort activities

- [Brand Quest and the five signature games](docs/BRAND-EXPERIENCES.md) · [Campaign reports per brand (`/ne report`, AI summary)](docs/BRAND-REPORTS.md)
- [Football, basketball and padel with human or NPC opponents](docs/SPORTS.md)
- [Giant chess (real rules, NPC opponent) and the timed hedge maze](docs/CHESS-MAZE.md)
- [Food boulevard: ten restaurants, kiosks, table service](docs/FOOD-BOULEVARD.md)
- [Food Corner stalls and free orders](docs/FOOD-COURT.md)
- [Lunapark rides (Ferris wheel, carousel, drop tower, bumper cars, roller coaster, swing ride) and the roller rink](docs/RIDES.md)
- [Resort food counters and partner fences](docs/RESORT.md)
- [Beraria: alcohol-free bars, a small concert stage with a house band, tables and guests](docs/BERARIA.md)
- [Skatepark: ride a board, tricks and combos, the 60 second run, the board shop and the skaters who ride there](docs/SKATE.md) · [how the park is built](docs/SKATEPARK-BUILD.md)
- [Trampoline park: six trampolines, bounces that climb higher, six rings to fly through for points](docs/TRAMPOLINES.md)
- [Prize wheel website: spend in-game points on tickets, discounts, VIP days and merch](docs/PRIZE-WHEEL.md)

## Repo layout
| Path | What |
|---|---|
| `plugins/nibiru-core/` | NibiruCore, the project core: build helpers, world setup, generators and the module API. Build: `./gradlew build` (JDK 25) → `plugin/build/libs/NibiruCore-<version>.jar` |
| `plugins/nibiru-courier/` | NibiruCourier, the eMagie delivery tours (core module `courier`). Build: `./gradlew build` → `build/libs/NibiruCourier-<version>.jar` |
| `plugins/nibiru-plaza/` | NibiruPlaza, the ten games of the brand plaza (core module `plaza`). Build: `./gradlew build` → `build/libs/NibiruPlaza-<version>.jar`. [Guide](docs/PLAZA-GAMES.md) |
| `plugins/nibiru-core/api/` | `ro.nibiru.core.api`: interfaces, records and events that modules compile against (`compileOnly`) |
| `plugins/nibiru-core/plugin/` | The implementation (commands, generators, services); its jar bundles the api classes |
| `plugins/nibiru-events/` | NibiruEvents module (by Askarion), built on the core API: events, show engine synced to music, stage fixtures (flames, fireworks, CO2, lasers, lights), brand campaigns; command `/ne`. Build: `./gradlew build` (JDK 25). See [its README](plugins/nibiru-events/README.md) |
| `plugins/nibiru-ui/` | NibiruUI module: welcome window, menus, live map, programme, passport, event bar. [README](plugins/nibiru-ui/README.md) |
| `plugins/nibiru-shop/` | NibiruShop module: merch, the IRL Rewards wheel, ticket codes, `/inventar`, the points page. Build: `./gradlew build` (JDK 25). [Guide](docs/SHOP.md) |
| `plugins/nibiru-food/` | Restaurant kiosks and table service. [Guide](docs/FOOD-BOULEVARD.md) |
| `plugins/nibiru-skate/` | Boards, tricks, timed runs and the skate shop. [Guide](docs/SKATE.md) |
| `plugins/nibiru-props/` | Furniture, plants and landmarks in the world. |
| `plugins/nibiru-whack/` | Whack-a-mole minigame. |
| `web/` | [Companion wheel](web/README.md) and its local demo mode. |
| `resourcepack/` | Source of the one server resource pack (base for `/nebuniru pack build`) |
| `references/` | Render video, maps and descriptions used as build references |
| `docs/` | Roadmap, server notes, style guide, [core API](docs/CORE-API.md), events module docs |
| `tools/render_schem.py` | Render a `.schem` to front/top PNG previews (no dependencies) |
| `tools/generate-placeholder-textures.ps1` | Regenerate the placeholder FX textures in `resourcepack/` (overwrites them) |
| `tools/make_fx_textures.py` | Rebuild stage FX textures, models, item definitions and [contact sheets](docs/img/fx/) with Pillow. Older placeholder generators overwrite these assets. |

## Documentation rule
Every addition or change ships with its `.md` documentation in the same commit, plus a line in [TIMELINE.md](TIMELINE.md). New systems get a doc in `docs/`, and changed formats or commands update their existing doc.

Created in [T3 Code](https://t3.codes).
