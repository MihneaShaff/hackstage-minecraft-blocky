# The server is available to be played at `hackstage.shaff.dev`, use Minecraft Java 26.3+

<h1 align="center">NEBUNIRU in Minecraft</h1>
<p align="center"><strong>Blocky Studios · Hackstage.ai · Booth 039</strong><br>
A playable resort for online creator events and in-person LAN activations.</p>

<p align="center"><img src="minecraft/docs/img/readme/arena-a.jpg" width="100%" alt="Front view of Arena A with a crowd, stage lights, flames and fireworks"></p>

**In NEBUNIRU, players earn points all over the resort: delivering parcels for eMagie, linking tricks in the skatepark, playing ten mini-games in the brand plaza and running stunts at the circus, between rides on the Ferris wheel, the zipline and the fair. They spend those points on merch, a spin of the prize wheel or a turn behind the DJ decks at Arena A,** where for one song they control the lights, smoke and flames while other players cheer from the crowd.

We are [Blocky Studios](https://blockystudios.com/). We build in-game brand activations in Minecraft and Roblox. A brand can run a delivery race with a creator and their online community, then invite visitors at a LAN event to beat the creator’s time.

At Hackstage.ai we built **NEBUNIRU**, a Minecraft Java server inspired by the NIBIRU resort. We usually write a story that connects the missions. For this prototype we focused on 3D modelling, ride physics, full-screen menus and synchronised shows to explore what the standard game client can do.

**Plug-and-play for visitors.** Join the demo server with Minecraft Java and accept its resource pack. No extra client mods are needed.

[Try the demo](#a-tour-for-the-judges) · [See the map](#inside-the-resort) · [Campaign results](#brand-activations-we-have-built) · [Build timeline](TIMELINE.md) · [AI and tools](#declarations-hackstage-rules-art-52)


## Repository layout

| Folder | What is inside |
|---|---|
| [`minecraft/`](minecraft) | Everything for the Minecraft resort: plugins, models, resource pack, docs, tools, and the server itself with its map (`minecraft/server/`) |
| [`roblox/`](roblox/README.md) | Hai la Plaja! concept walkthrough and 12 screenshots from the Roblox presentation |
| [`chat-history/`](chat-history) | AI conversations, redacted |
| [`TIMELINE.md`](TIMELINE.md) | Live log for the organizers |

## A tour for the judges

| Stop | What to try | What we built |
| --- | --- | --- |
| **1. Find your way** | Open the main menu or type `/warp`. Pick a destination and check the programme. | A live map, a passport and illustrated menus shared by the resort's activities. |
| **2. Work a shift at eMagie** | Talk to Viorica Viteza, choose a delivery tour and follow the sparks to your first customer. | A visible backpack and a route that recalculates when you go off course. Try five express deliveries against the clock or carry two fragile parcels without breaking them. |
| **3. Play Arena A** | Spend points with `/scena`. Choose guitar, microphone or the DJ desk and pick one of nine songs. | A backstage queue, playable instruments, a crowd that cheers, player-controlled effects and a daily leaderboard. |
| **4. Spend your points** | Visit `/magazin`, try on merch and spin the 3D wheel. Check `/inventar` or open the companion wheel with `/ne site`. | Two reward experiences. People nearby can watch the shop wheel spin. The website keeps a personal prize history. |

<p align="center">
<img src="minecraft/docs/img/menus/warp.jpg" width="49%" alt="The illustrated destination menu">
<img src="minecraft/docs/img/programme/yourshow-dj.jpg" width="49%" alt="A player controlling the main stage from the DJ desk">
</p>

The shop and web wheel use **demo rewards**. Ticket discounts, VIP access and merchandise are examples for a future campaign. A partner would agree the prizes and redemption process before launch. The [web demo](minecraft/web/README.md) also works without a Minecraft session.

## Inside the resort

<p align="center"><img src="minecraft/docs/img/readme/resort.jpg" width="100%" alt="NEBUNIRU seen from above the audience, with the main stage facing the camera"></p>

*We rendered the aerial view and the concert above from the project world and models. The crowd and fireworks illustrate a show. The menu and DJ images are in-game captures.*

**Between shows**, visitors can explore ten fictional brand pavilions, ride the Ferris wheel and roller coaster, link tricks in the skatepark or take the zipline to the beach. Ten restaurants take kiosk orders and send a waiter to the player's table. The resort also has football, basketball, padel, giant chess, a timed maze and a trampoline park.

**On stage**, performers follow the programme, move from the microphone to the runway and react to each section of a track. The show engine synchronises screens, moving lights, lasers, smoke, flames and fireworks. A host can run a sponsored moment between songs.

**Latest playtest changes.** We added illustrated menu cards for food, shopping, skating, deliveries and the programme. In [Your Show](minecraft/docs/YOUR-SHOW.md) (NibiruEvents 0.8.1), the DJ can see over the console, the scoreboard opens after the player leaves the stage, and the screens return to their playlists when the act ends. See the [build log](TIMELINE.md) for what we deployed and which activities still need live testing.

## Check out the screenshots here

**83 in-game screenshots and 8 GIFs** of the whole resort: gates, beaches, food, the shop, the brand plaza, eMagie deliveries, the skatepark, the Lunapark, the ziplines, the circus, the stages and the menus.

<details><summary><b>▶ Click here to open all 83 screenshots and 8 GIFs</b></summary>

<p><i>Captured in game on a copy of the live map, 2026-12-13. GIFs are time-lapses. Captions: <a href="minecraft/docs/img/showcase/README.md">minecraft/docs/img/showcase/README.md</a>.</i></p>

<h3>Arrival and gates</h3>
<p>
<img src="minecraft/docs/img/showcase/01-welcome-menu.jpg" width="49%" alt="The welcome window on first join: the tour, the programme, the map and the passport, over a sunrise with spaceships.">
<img src="minecraft/docs/img/showcase/02-gate-west.jpg" width="49%" alt="The west entrance: the NEBUNIRU gate with the planet in sunglasses, &quot;BINE ATI VENIT&quot;.">
<img src="minecraft/docs/img/showcase/03-gate-west-inside.jpg" width="49%" alt="The same gate seen from inside the resort, with the partner fences along the path.">
<img src="minecraft/docs/img/showcase/04-gate-south.jpg" width="49%" alt="The second gate, on the south side next to the skatepark and the shop.">
<img src="minecraft/docs/img/showcase/05-aerial.jpg" width="49%" alt="The resort from high above. The pack's planet shader curves the horizon.">
</p>

<h3>Beaches and coast</h3>
<p>
<img src="minecraft/docs/img/showcase/06-beach-north.jpg" width="49%" alt="The north beach: sandcastles, umbrellas and a sailboat offshore.">
<img src="minecraft/docs/img/showcase/07-beach-north-pier.jpg" width="49%" alt="A pier on the north beach.">
<img src="minecraft/docs/img/showcase/08-beach-north-bar.jpg" width="49%" alt="The beach bar under the Ferris wheel, with loungers and a pier.">
<img src="minecraft/docs/img/showcase/09-beach-west-pier.jpg" width="49%" alt="The west beach pier and a sailboat.">
<img src="minecraft/docs/img/showcase/10-beach-west-lifeguard.jpg" width="49%" alt="The lifeguard tower on the west beach.">
<img src="minecraft/docs/img/showcase/11-beach-south.jpg" width="49%" alt="The south beach boardwalk and lifeguard tower.">
<img src="minecraft/docs/img/showcase/12-beach-south-lighthouse.jpg" width="49%" alt="The lighthouse pier on the south beach.">
</p>

<h3>Beach scenes</h3>
<p>
<img src="minecraft/docs/img/showcase/13-scene-duck.jpg" width="49%" alt="Beach scene: the sailor duck. The 60 scenes hop and say a line when clicked (NibiruCircus).">
<img src="minecraft/docs/img/showcase/14-scene-crab-band.jpg" width="49%" alt="Beach scene: the crab band.">
<img src="minecraft/docs/img/showcase/15-scene-donut.jpg" width="49%" alt="Beach scene: a donut float.">
<img src="minecraft/docs/img/showcase/16-scene-surf-arch.jpg" width="49%" alt="Beach scene: the surf photo arch.">
</p>

<h3>Food</h3>
<p>
<img src="minecraft/docs/img/showcase/17-food-boulevard.jpg" width="49%" alt="Taste Boulevard: ten restaurants around a fountain.">
<img src="minecraft/docs/img/showcase/18-food-boulevard-fountain.jpg" width="49%" alt="The fountain and the &quot;10 restaurante&quot; sign on the boulevard.">
<img src="minecraft/docs/img/showcase/19-food-corner.jpg" width="49%" alt="Food Corner, the stall street.">
<img src="minecraft/docs/img/showcase/20-food-corner-stalls.jpg" width="49%" alt="The Food Corner stalls with the Lunapark behind.">
<img src="minecraft/docs/img/showcase/21-crescent.jpg" width="49%" alt="The Crescent: two curved rows of dessert stalls.">
<img src="minecraft/docs/img/showcase/22-beer-garden.jpg" width="49%" alt="The Beer Garden gate: reed roofs and long tables.">
<img src="minecraft/docs/img/showcase/23-beer-garden-inside.jpg" width="49%" alt="Inside the Beer Garden.">
</p>

<h3>NEBUNIRU Shop and rewards</h3>
<p>
<img src="minecraft/docs/img/showcase/24-shop.jpg" width="49%" alt="The NEBUNIRU Shop entrance.">
<img src="minecraft/docs/img/showcase/25-shop-inside.jpg" width="49%" alt="Inside the shop: merch on the walls, the IRL Rewards wheel at the end.">
<img src="minecraft/docs/img/showcase/26-shop-wheel.jpg" width="49%" alt="The IRL Rewards wheel and its host.">
<img src="minecraft/docs/img/showcase/27-shop-wheel-prizes.jpg" width="49%" alt="The host opens the prize page: every segment with its real odds, 1500 points a spin.">
<img src="minecraft/docs/img/showcase/28-inventar.jpg" width="49%" alt="/inventar: codes, merch, gear and souvenirs.">
<img src="minecraft/docs/img/showcase/29-castiga.jpg" width="49%" alt="/castiga: every game that pays points and how much is left today.">
</p>

<h3>Brand plaza and eMagie deliveries</h3>
<p>
<img src="minecraft/docs/img/showcase/30-brand-plaza.jpg" width="49%" alt="The brand plaza: ten fictional pavilions around a central tower.">
<img src="minecraft/docs/img/showcase/31-courier-viorica.jpg" width="49%" alt="Viorica Viteza at the eMagie courier stand.">
<img src="minecraft/docs/img/showcase/32-courier-menu.jpg" width="49%" alt="Choosing a delivery tour.">
<img src="minecraft/docs/img/showcase/33-courier-backpack.jpg" width="49%" alt="On a tour: the parcel backpack.">
<img src="minecraft/docs/img/showcase/34-courier-sparks.jpg" width="49%" alt="Following the trail of sparks to the first customer.">
</p>

<h3>Skatepark</h3>
<p>
<img src="minecraft/docs/img/showcase/gif-skate-ollie.gif" width="49%" alt="Riding the bowl, an ollie and a carve.">
<img src="minecraft/docs/img/showcase/35-skatepark.jpg" width="49%" alt="The skatepark: bowl, half-pipe and the mega ramp.">
<img src="minecraft/docs/img/showcase/36-skate-ollie.jpg" width="49%" alt="An ollie out of the bowl.">
<img src="minecraft/docs/img/showcase/37-skate-carve.jpg" width="49%" alt="Carving up the quarter pipe.">
</p>

<h3>Lunapark rides</h3>
<p>
<img src="minecraft/docs/img/showcase/gif-ferris-wheel.gif" width="49%" alt="The Ferris wheel turning (time-lapse).">
<img src="minecraft/docs/img/showcase/gif-carousel-ride.gif" width="49%" alt="A carousel ride, camera behind the rider.">
<img src="minecraft/docs/img/showcase/38-lunapark.jpg" width="49%" alt="The Lunapark from its entrance.">
<img src="minecraft/docs/img/showcase/39-ferris-wheel.jpg" width="49%" alt="The Ferris wheel with the coaster, drop tower and swings.">
<img src="minecraft/docs/img/showcase/40-ferris-boarding.jpg" width="49%" alt="The Ferris wheel boarding zone: stand in the lit area, the wheel starts in 30 s.">
<img src="minecraft/docs/img/showcase/41-ferris-nea-volt.jpg" width="49%" alt="Nea Volt at the wheel's control desk.">
<img src="minecraft/docs/img/showcase/42-carousel.jpg" width="49%" alt="The carousel.">
<img src="minecraft/docs/img/showcase/43-carousel-ride.jpg" width="49%" alt="Riding the carousel.">
<img src="minecraft/docs/img/showcase/44-carousel-operator.jpg" width="49%" alt="Tanti Lili Calut, the carousel attendant: &quot;Click dreapta: urca&quot;.">
<img src="minecraft/docs/img/showcase/45-drop-tower.jpg" width="49%" alt="The drop tower behind the coaster.">
<img src="minecraft/docs/img/showcase/46-drop-operator.jpg" width="49%" alt="Costel Gravitatie at the drop tower.">
<img src="minecraft/docs/img/showcase/47-bumper-cars.jpg" width="49%" alt="The bumper cars.">
<img src="minecraft/docs/img/showcase/48-roller-coaster.jpg" width="49%" alt="The roller coaster loop.">
<img src="minecraft/docs/img/showcase/49-swing-ride.jpg" width="49%" alt="The swing ride.">
<img src="minecraft/docs/img/showcase/50-roller-rink.jpg" width="49%" alt="The roller rink next to the planets.">
<img src="minecraft/docs/img/showcase/51-rink-operator.jpg" width="49%" alt="Roxana Rotila hands out skates at the rink.">
</p>

<h3>Ziplines and fair games</h3>
<p>
<img src="minecraft/docs/img/showcase/gif-zipline.gif" width="49%" alt="The beach zipline, from the tower over the brand plaza to the sand.">
<img src="minecraft/docs/img/showcase/52-zipline-tower.jpg" width="49%" alt="The beach zipline tower.">
<img src="minecraft/docs/img/showcase/53-zipline-operator.jpg" width="49%" alt="Sorin Ham at the top: &quot;Click dreapta: zbori&quot;.">
<img src="minecraft/docs/img/showcase/54-zipline-ride.jpg" width="49%" alt="On the zipline, over the brand plaza towards the beach.">
<img src="minecraft/docs/img/showcase/55-games-corner.jpg" width="49%" alt="The games corner beside the zipline tower.">
<img src="minecraft/docs/img/showcase/56-balloon-gallery.jpg" width="49%" alt="Nea Fane Balon at the balloon gallery.">
<img src="minecraft/docs/img/showcase/57-bell-hammer.jpg" width="49%" alt="Gigi Ciocan at the bell hammer.">
</p>

<h3>The Big Top</h3>
<p>
<img src="minecraft/docs/img/showcase/gif-human-cannon.gif" width="49%" alt="The human cannon: drum roll, launch, through a hoop, into the net.">
<img src="minecraft/docs/img/showcase/58-big-top.jpg" width="49%" alt="The Big Top.">
<img src="minecraft/docs/img/showcase/59-big-top-inside.jpg" width="49%" alt="Inside the tent: the human cannon's hoops, the trapeze and the audience.">
<img src="minecraft/docs/img/showcase/60-cannon-aim.jpg" width="49%" alt="In the cannon barrel, holding SPACE for power.">
<img src="minecraft/docs/img/showcase/61-hammer-tower.jpg" width="49%" alt="The hammer tower (&quot;Vorbeste cu Nea Ciocan&quot;).">
<img src="minecraft/docs/img/showcase/62-ringmaster.jpg" width="49%" alt="The ringmaster on his stand, the popcorn cart behind.">
</p>

<h3>Stages and shows</h3>
<p>
<img src="minecraft/docs/img/showcase/gif-stage-show.gif" width="49%" alt="A main-stage show: lasers and moving lights at night.">
<img src="minecraft/docs/img/showcase/63-arena-a.jpg" width="49%" alt="Arena A from the crowd.">
<img src="minecraft/docs/img/showcase/64-arena-a-side.jpg" width="49%" alt="Arena A's stage, screens and delay towers.">
<img src="minecraft/docs/img/showcase/65-show-lasers.jpg" width="49%" alt="A show on the main stage: night sky, lasers and moving lights.">
<img src="minecraft/docs/img/showcase/66-central-stage.jpg" width="49%" alt="The Central Stage.">
<img src="minecraft/docs/img/showcase/67-space-theatre.jpg" width="49%" alt="The Space Theatre dome.">
<img src="minecraft/docs/img/showcase/68-silent-disco.jpg" width="49%" alt="The Silent Disco next to the giant chess.">
</p>

<h3>Hype Play, chess, sports and planets</h3>
<p>
<img src="minecraft/docs/img/showcase/69-hype-play.jpg" width="49%" alt="Hype Play: trampolines, the hall and the slide.">
<img src="minecraft/docs/img/showcase/70-trampolines.jpg" width="49%" alt="The trampoline park and its rings.">
<img src="minecraft/docs/img/showcase/71-giant-chess.jpg" width="49%" alt="Giant chess.">
<img src="minecraft/docs/img/showcase/72-chess-nea-rege.jpg" width="49%" alt="Nea Rege, the chess host.">
<img src="minecraft/docs/img/showcase/73-sports-courts.jpg" width="49%" alt="Football, basketball and padel.">
<img src="minecraft/docs/img/showcase/74-planets.jpg" width="49%" alt="The Planets museum.">
</p>

<h3>Ambient NPC scenes</h3>
<p>
<img src="minecraft/docs/img/showcase/gif-npc-scene.gif" width="49%" alt="A short ambient scene: the line appears, the kid jumps, particles.">
<img src="minecraft/docs/img/showcase/75-npc-sandcastle.jpg" width="49%" alt="Ambient scene: two kids argue over their sandcastle gate.">
<img src="minecraft/docs/img/showcase/76-npc-terrace.jpg" width="49%" alt="Ambient scene: holiday-makers count the Ferris wheel turns.">
<img src="minecraft/docs/img/showcase/77-npc-pier.jpg" width="49%" alt="Ambient scene on a pier.">
<img src="minecraft/docs/img/showcase/78-npc-plaza.jpg" width="49%" alt="Ambient scene in the brand plaza.">
</p>

<h3>Full-screen menus</h3>
<p>
<img src="minecraft/docs/img/showcase/gif-menus.gif" width="49%" alt="Opening /warp, back to the main menu, then /harta.">
<img src="minecraft/docs/img/showcase/79-menu-main.jpg" width="49%" alt="/menu: destinations, programme, map, games, food and the passport.">
<img src="minecraft/docs/img/showcase/80-menu-warp.jpg" width="49%" alt="/warp: 24 destinations in 7 neighbourhoods.">
<img src="minecraft/docs/img/showcase/81-menu-programme.jpg" width="49%" alt="/program: the day's line-up (caricature acts).">
<img src="minecraft/docs/img/showcase/82-menu-map.jpg" width="49%" alt="/harta: the live map with pins.">
<img src="minecraft/docs/img/showcase/83-menu-passport.jpg" width="49%" alt="/pasaport: 12 stamps collected by visiting places.">
</p>

</details>

## What a sponsor can measure

A player who comes back to beat a friend's delivery time has a reason to remember the brand. That shared experience can build a stronger connection than a generic ad.

- **Online.** A creator hosts a challenge and fans join from home. Blocky Studios designs live events for up to **5,000 participants**. The hackathon demo has no published concurrency benchmark.
- **At a LAN booth.** A visitor can try a 40-second parcel-sorting round while friends watch. Players with more time can explore the resort on a delivery tour.
- **Afterwards.** Our [campaign reports](minecraft/docs/BRAND-REPORTS.md) count unique players, repeat players, completed rounds and time near a stand. Organisers can export the results as HTML or Markdown: see the [example reports from the live server](minecraft/docs/BRAND-REPORTS.md#example-reports) for the five demo brands. For a live campaign we would also measure unique viewers, peak concurrent attendance, seven-day returns and sponsor recall before and after the event.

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

## The Roblox project

**Hai la Plaja!** is our Roblox concept for a concert on the water. While the artist performs, players fly a hoverboard along the shore and back to the stage to collect three neon triangles. The third unlocks the Lucky Wheel, which awards spins on the companion website through a single-use code. The [illustrated walkthrough](roblox/README.md) follows one player from the opening light show to the website’s prize wheel.

The project has three parts: the Roblox game, the companion website and a small code API that links them. When a player finishes the quest, the game server asks the API (a Cloudflare Worker that stores the codes in KV) for a 12-digit code; the access key stays in Roblox Secrets. The player enters the code on the website. The API checks that the code exists and is unused, marks it as used and picks the prize on the server, so the website's wheel only stops where the server says. Each Roblox account gets one code and each code works once. The demo website runs locally, while the code API is live on Cloudflare's free plan. How AI was used is in the [declarations](#declarations-hackstage-rules-art-52); setup, tools and what production still needs are in the [Roblox README](roblox/README.md).

<details><summary><b>Roblox screenshots</b></summary>

<p align="center">
<img src="roblox/docs/img/hoverboard-prompt.jpg" width="49%" alt="The artist performs as the prompt to ride a hoverboard and find three triangles appears">
<img src="roblox/docs/img/shoreline-triangle.jpg" width="49%" alt="A player on a hoverboard approaches a glowing pink triangle on the beach">
</p>

</details>

---

## Declarations (Hackstage rules, Art. 5.2)

What we used to build this project, and which parts were made by AI or with its help.

### AI tools

| Tool | Used for |
|---|---|
| **Claude Code** (Anthropic; model Claude Opus 5.5) | The main development agent for the **NibiruEvents** module. It planned, wrote and tested the code; built 3D models, textures and the resource pack; ran server deployments; wrote the documentation and the first README. It also coordinated parallel Claude sub-agents (for example rides, chess and maze, Beraria). |
| **OpenAI Codex CLI** (model gpt-6.3-astra) | Parallel tasks on NibiruEvents, each reviewed and merged by Claude Code. These include the stage overlay and delay towers, brand stands, silent disco, the food court, the backstage, Space Theatre and The Fool, padel and NPC opponents, stage wings and the FOH corridor, and the market and partner fences. Codex also helped build the web wheel, prepare the two Blender renders and update this pitch. |
| **T3 Code** | The coding app the team used for the core plugin (see the footer). |
| **Claude** (Anthropic), connected to Roblox Studio through MCP | The assistant for the Roblox project **Hai la Plaja!**: the in-game animations and the concert's opening cutscene, the scripts for the Lucky Wheel, the triangle quest and the link to the code API, the website (HTML, CSS, JavaScript), the code API (Cloudflare Worker) and its startup scripts, and the editing of the presentation video. |
| **Claude API** (at runtime, optional) | `/ne report` writes a plain-language summary of a brand campaign. Without an API key it falls back to a fixed template. |

### How much is AI-generated
- **NibiruEvents** (`minecraft/plugins/nibiru-events`), its models (`minecraft/models/`), generated textures, NPC skins, the resource pack additions, tests and docs were **generated by AI** (Claude Code and Codex). The team directed the features, playtested the server, reported bugs and decided what shipped.
- **NibiruCore, NibiruUI and NibiruWhack** (by teammate ey) were made with AI coding assistance (T3 Code). Their author can detail the split.
- **Hai la Plaja! (Roblox):** the scripts, animations, website, code API and video edit were generated or assisted by AI (Claude). The idea, the concept, the design decisions, the testing, the 3D models and the graphics are the team's own. Details: [roblox/README.md](roblox/README.md#ai-declaration-art-52).
- **Human work:** the concept and the business model, the festival knowledge, the art direction, in-game testing and feedback, and every decision about what goes live.

### Libraries and server software
- **Paper** server and `paper-api` (26.3 / 26.4), Adventure / MiniMessage (bundled with Paper), **paperweight-userdev** (NibiruUI build)
- **BetterModel** (3D models in game, `bettermodel-bukkit-api`), **WorldEdit** (`compileOnly`, NibiruCore), **ItemsAdder** (optional resource pack delivery), **ViaBackwards** (older clients)
- **JUnit 5** (tests), **Gradle** (build), **JDK 25**
- **Roblox project:** Roblox Studio and Luau; three.js r128 and the Figtree and Unbounded fonts for the website; Cloudflare Workers, Workers KV and Wrangler for the code API; Medal, FFmpeg, OpenCV and Cairo for the video ([full list](roblox/README.md#libraries-and-tools)).
- **Blender** for the two README renders, **Pillow** for textures and previews, **NumPy**, **moderngl** and **PyYAML** for project tools.

### Data and reference material
- No machine-learning datasets were used or trained, for Minecraft or for Roblox.
- Build references: the official NIBIRU 2026 site map and a render video of the main stage (`minecraft/references/`), used to place zones and stages.
- Minecraft's own font texture is referenced, not copied, for the cinematic HUD. No textures from third-party mods are used.
- The demo uses fictional brand identities. Portfolio examples come from Blocky Studios. The platform and campaign figures link to their original reports.

## Submission for the judges

Follow the build through the [timeline](TIMELINE.md) and two AI conversations. The transcripts preserve the original languages. Sensitive details are marked `[REDACTED]`.

- [Server setup and the first map](chat-history/2026-12-12-blocky-map-and-server.md)
- [Menus, playtests and resort integration](chat-history/2026-12-12-13-event-ui-and-menus.md)

**All rights reserved.** The team provides this repository for Hackstage evaluation. See the [terms for viewing and reuse](license.md).

## Documentation for the team
- **Roadmap:** [docs/ROADMAP.md](minecraft/docs/ROADMAP.md)
- **Plan of the current big update (land, interfaces, who writes what):** [docs/RESORT-PLAN.md](minecraft/docs/RESORT-PLAN.md)
- **Words players see, the checker and `/ne texts fix`:** [docs/TEXTS.md](minecraft/docs/TEXTS.md)
- **Server state and deploy log:** [docs/SERVER.md](minecraft/docs/SERVER.md)
- **Public server and protection (no whitelist, public address, SRV record, WorldGuard flags):** [docs/PUBLIC-SERVER.md](minecraft/docs/PUBLIC-SERVER.md)
- **Core API for modules:** [docs/CORE-API.md](minecraft/docs/CORE-API.md)
- **Full-screen menus for any module:** [docs/MENUS.md](minecraft/docs/MENUS.md)
- **Path finder** (walkable routes for couriers, waiters and guides): [docs/PATHFINDER.md](minecraft/docs/PATHFINDER.md)
- **eMagie deliveries** (tours on foot with a backpack, parcels and a trail of sparks): [docs/COURIER.md](minecraft/docs/COURIER.md)
- **Brand plaza games** (ten pavilions, ten one-minute games for 1 to 8 players, started at each pavilion's host): [docs/PLAZA-GAMES.md](minecraft/docs/PLAZA-GAMES.md)
- **Events module (concerts, artist reveals, brand campaigns):** [docs/EVENTS-MODULE.md](minecraft/docs/EVENTS-MODULE.md)
- **Stage FX, operator console and beat-synced presets:** [docs/STAGE-FX.md](minecraft/docs/STAGE-FX.md) · [docs/MUSIC-SYNC.md](minecraft/docs/MUSIC-SYNC.md)
- [Backstage, artist village and partner fence](minecraft/docs/BACKSTAGE.md)
- [Ziplines, the games corner, balloon gallery and high striker](minecraft/docs/ZIPLINES.md) / [Central Stage](minecraft/docs/CENTRAL-STAGE.md) / [Arena A VIP lounges](minecraft/docs/VIP.md)
- [The programme: artists who perform on their stages by the timetable, and sponsored moments on the main stage](minecraft/docs/PROGRAMME.md)
- [Your show: a player buys the main stage for one song with points and plays it](minecraft/docs/YOUR-SHOW.md)
- **[NEBUNIRU Shop](minecraft/docs/SHOP.md):** merch to wear, the IRL Rewards wheel with ticket codes, `/inventar`, `/castiga` · [its building, models and merch art](minecraft/docs/SHOP-BUILD.md)
- [docs/BIOME.md](minecraft/docs/BIOME.md): the brighter green resort biome (datapack, `/ne biome paint`).
- [docs/BLOCK-CONNECTIONS.md](minecraft/docs/BLOCK-CONNECTIONS.md): `/ne blocks connect` joins glass panes, iron bars, fences and walls.
- **[The Big Top and the beach scenes](minecraft/docs/CIRCUS.md)**: human cannon, hammer tower, trapeze, popcorn, 60 funny beach models (`minecraft/plugins/nibiru-circus`) · [placement contract](minecraft/docs/CIRCUS-BUILD.md)
- [Space Theatre and The Fool](minecraft/docs/LANDMARKS.md)
- **Living site (NPCs and zone intros, LED screens, brand activations, NIBIRU points):** [docs/ZONE-LIFE.md](minecraft/docs/ZONE-LIFE.md) · [operator NPCs](minecraft/docs/ZONE-LIFE.md#operators-npcs-that-do-the-action) · [Hype Play hall](minecraft/docs/HYPE-PLAY.md) · [docs/SCREENS.md](minecraft/docs/SCREENS.md) · [docs/ACTIVATIONS.md](minecraft/docs/ACTIVATIONS.md) · [docs/POINTS.md](minecraft/docs/POINTS.md) · [top-left panel: logo, points, players online](minecraft/docs/HUD.md)
- **Cinematic tour for the presentation video (camera shots, titles, dancing crowd, stage host, OBS recording guide):** [docs/CINEMATIC.md](minecraft/docs/CINEMATIC.md)
- **[Arena A stage overlay](minecraft/docs/STAGE-OVERLAY.md)** · [Stage wings, fenced crew lane and runway](minecraft/docs/FOH-CORRIDOR-RUNWAY.md) · [Festival models](minecraft/models/stage2/README.md) · [Stage pieces](minecraft/models/stage/README.md) · [Fixture bodies](minecraft/models/stagefx/README.md) · [Texture style rules](minecraft/docs/TEXTURE-STYLE.md)

## Server
Paper 26.4 + ViaBackwards (26.4 and 26.3 clients), void world, anchor at `0 80 0`.

## Resort activities

- [Brand Quest and the five signature games](minecraft/docs/BRAND-EXPERIENCES.md) · [Campaign reports per brand (`/ne report`, AI summary)](minecraft/docs/BRAND-REPORTS.md)
- [Football, basketball and padel with human or NPC opponents](minecraft/docs/SPORTS.md)
- [Giant chess (real rules, NPC opponent) and the timed hedge maze](minecraft/docs/CHESS-MAZE.md)
- [Food boulevard: ten restaurants, kiosks, table service](minecraft/docs/FOOD-BOULEVARD.md)
- [Food Corner stalls and free orders](minecraft/docs/FOOD-COURT.md)
- [Busculada, the bumper car game, and the big high striker](minecraft/docs/BUMPER-GAME.md)
- [Lunapark rides (Ferris wheel, carousel, drop tower, bumper cars, roller coaster, swing ride) and the roller rink](minecraft/docs/RIDES.md)
- [Resort food counters and partner fences](minecraft/docs/RESORT.md)
- [Beraria: alcohol-free bars, a small concert stage with a house band, tables and guests](minecraft/docs/BERARIA.md)
- [Skatepark: ride a board, tricks and combos, the 60 second run, the board shop and the skaters who ride there](minecraft/docs/SKATE.md) · [how the park is built](minecraft/docs/SKATEPARK-BUILD.md)
- [Trampoline park: six trampolines, bounces that climb higher, six rings to fly through for points](minecraft/docs/TRAMPOLINES.md)
- [Prize wheel website: spend in-game points on tickets, discounts, VIP days and merch](minecraft/docs/PRIZE-WHEEL.md)

## Repo layout
| Path | What |
|---|---|
| `minecraft/plugins/nibiru-core/` | NibiruCore, the project core: build helpers, world setup, generators and the module API. Build: `./gradlew build` (JDK 25) → `plugin/build/libs/NibiruCore-<version>.jar` |
| `minecraft/plugins/nibiru-courier/` | NibiruCourier, the eMagie delivery tours (core module `courier`). Build: `./gradlew build` → `build/libs/NibiruCourier-<version>.jar` |
| `minecraft/plugins/nibiru-plaza/` | NibiruPlaza, the ten games of the brand plaza (core module `plaza`). Build: `./gradlew build` → `build/libs/NibiruPlaza-<version>.jar`. [Guide](minecraft/docs/PLAZA-GAMES.md) |
| `minecraft/plugins/nibiru-core/api/` | `ro.nibiru.core.api`: interfaces, records and events that modules compile against (`compileOnly`) |
| `minecraft/plugins/nibiru-core/plugin/` | The implementation (commands, generators, services); its jar bundles the api classes |
| `minecraft/plugins/nibiru-events/` | NibiruEvents module (by Askarion), built on the core API: events, show engine synced to music, stage fixtures (flames, fireworks, CO2, lasers, lights), brand campaigns; command `/ne`. Build: `./gradlew build` (JDK 25). See [its README](minecraft/plugins/nibiru-events/README.md) |
| `minecraft/plugins/nibiru-ui/` | NibiruUI module: welcome window, menus, live map, programme, passport, event bar. [README](minecraft/plugins/nibiru-ui/README.md) |
| `minecraft/plugins/nibiru-shop/` | NibiruShop module: merch, the IRL Rewards wheel, ticket codes, `/inventar`, the points page. Build: `./gradlew build` (JDK 25). [Guide](minecraft/docs/SHOP.md) |
| `minecraft/plugins/nibiru-food/` | Restaurant kiosks and table service. [Guide](minecraft/docs/FOOD-BOULEVARD.md) |
| `minecraft/plugins/nibiru-skate/` | Boards, tricks, timed runs and the skate shop. [Guide](minecraft/docs/SKATE.md) |
| `minecraft/plugins/nibiru-props/` | Furniture, plants and landmarks in the world. |
| `minecraft/plugins/nibiru-whack/` | Whack-a-mole minigame. |
| `minecraft/web/` | [Companion wheel](minecraft/web/README.md) and its local demo mode. |
| `minecraft/resourcepack/` | Source of the one server resource pack (base for `/nebuniru pack build`) |
| `minecraft/references/` | Render video, maps and descriptions used as build references |
| `minecraft/docs/` | Roadmap, server notes, style guide, [core API](minecraft/docs/CORE-API.md), events module docs |
| `minecraft/tools/render_schem.py` | Render a `.schem` to front/top PNG previews (no dependencies) |
| `minecraft/tools/generate-placeholder-textures.ps1` | Regenerate the placeholder FX textures in `minecraft/resourcepack/` (overwrites them) |
| `minecraft/tools/make_fx_textures.py` | Rebuild stage FX textures, models, item definitions and [contact sheets](minecraft/docs/img/fx/) with Pillow. Older placeholder generators overwrite these assets. |

## Building a new Minecraft experience with an agent

The [nebuniru-experience skill](.claude/skills/nebuniru-experience/SKILL.md) connects a brief for an attraction, booth, game, NPC scene, show, menu, model or venue to the resort's design guides, plugin code and test steps. Codex reads the same skill through `.agents/skills/nebuniru-experience`.

From the repository root, try either prompt with your own brief.

- **Claude Code** — `/nebuniru-experience Build a seaside photo booth with an NPC host.`
- **Codex** — `$nebuniru-experience Build a seaside photo booth with an NPC host.`

## Documentation rule
Every addition or change ships with its `.md` documentation in the same commit, plus a line in [TIMELINE.md](TIMELINE.md). New systems get a doc in `minecraft/docs/`, and changed formats or commands update their existing doc.

Created in [T3 Code](https://t3.codes).
