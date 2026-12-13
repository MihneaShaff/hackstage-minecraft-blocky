# Hai la Plaja! on Roblox

The project has three parts: a Roblox game with a live concert on the beach, a website for the festival, and a small server that links the game to the website through codes. In the game you find 3 neon triangles, spin the Lucky Wheel and get a 12-digit code. You enter the code on the website, where you spin a wheel with real prizes (tickets, merch, VIP).

## How the demo works

The website in the video runs locally, on our computer (`localhost:8080`, started with `Porneste-site.bat`). We didn't put it on a domain, because it is only a demo.

The code part, on the other hand, really works. It isn't simulated:

- The code API is a Cloudflare Worker (free plan) at `plaja-te-rog-api.nozmiez.workers.dev`. The codes are stored in Cloudflare KV.
- When you finish the quest, the game server asks the API for a code. The access key is kept in Roblox Secrets, not in the code and not in the website.
- The website sends the code to the API. The API checks that the code exists and is unused, marks it as used and picks the prize on the server. The wheel on the website only stops where the server told it to.
- Each Roblox account gets a single code, and each code works only once.

A finished product still needs a few things: a limit on attempts per IP, a transactional database instead of KV, and a production key. The key used now is a test key.

## AI declaration (Art. 5.2)

We used Claude (Anthropic) as an assistant throughout the project, connected to Roblox Studio through MCP. Generated or assisted by AI:

- the in-game animations and the opening cutscene of the concert
- the in-game scripts for the Lucky Wheel, the triangle quest and the link to the API
- the website: HTML, CSS, JavaScript
- the code API (Cloudflare Worker) and the startup scripts
- the editing of the presentation video: cuts, animated text, intro and outro

The idea, the concept (a mock-up of another popular festival whose identity we can't use), the design decisions, the testing, the 3D models and the graphics are our own.

No dataset was used.

## Libraries and tools

- Game: Roblox Studio, Luau
- Website: HTML/CSS/JS without a framework, three.js r128 for the 3D map, the Figtree and Unbounded fonts (Google Fonts), the design system in `assets/` (taste-skill, MIT license)
- Local server: PowerShell (`server.ps1`)
- API: Cloudflare Workers, Workers KV, Wrangler
- Video: recorded with Medal, edited with FFmpeg, OpenCV and Cairo, the Anton and DM Sans fonts

The technical setup instructions are in the `README.md` inside [`SitePlajaTeRog-2.zip`](SitePlajaTeRog-2.zip) (`SitePlajaTeRog/README.md`).

---

## The concept demo

**The concert keeps playing while you hunt for three neon triangles.** In this Roblox concept, a hoverboard takes you from the foot of the stage to the shoreline and back. Find all three to unlock the Lucky Wheel and earn spins on the resort website.

![Pink beams fan out from the circular Hai la Plaja! sign on a stage surrounded by water and small islands](docs/img/waterfront-stage.jpg)

This folder documents the 63-second concept demo with screenshots from the presentation. The dates and prizes shown are part of the proposal.

## A concert on the water

The opening camera flies over the bay towards a circular sign flanked by two towers. As the sky darkens, the camera follows a streak of light above the palms. A flash reveals a giant performer surrounded by a curved wall of blue and pink lights. Players can watch the show together, then head out across the same arena while the artist performs.

<p align="center">
<img src="docs/img/laser-opening.jpg" width="49%" alt="Blue lasers spread above the palms as a ring of light crosses the night sky">
<img src="docs/img/artist-on-stage.jpg" width="49%" alt="The performer appears in front of a curved wall of illuminated squares">
</p>

## The hoverboard hunt

The first prompt appears over the stage. Press **1** to ride the board in the bottom slot. **WASD** moves you in the direction you look, **Space** lifts you, **Ctrl** lowers you and **Shift** gives you a boost. The control hints stay above the board icon as you fly.

<p align="center">
<img src="docs/img/hoverboard-prompt.jpg" width="49%" alt="The quest starts at zero of three triangles with a hoverboard in slot one">
<img src="docs/img/shoreline-triangle.jpg" width="49%" alt="The nose of the hoverboard points at a neon triangle on the sand beside the water">
</p>

The player skims over the sand to pick up the first triangle. A confirmation flashes below the counter at the top of the screen. The next triangle glows at the edge of the grass, and the last one sits in blue mist at the performer's feet.

<p align="center">
<img src="docs/img/first-pickup.jpg" width="49%" alt="The counter confirms the first pickup while another triangle glows beside the grass">
<img src="docs/img/stage-triangle.jpg" width="49%" alt="With two triangles collected, the rider approaches the third in front of the artist">
</p>

## Two wheels, one code

**In Roblox**, the third pickup opens the Lucky Wheel over a blurred view of the arena. Its wedges offer one to five spins on the website. In the demo, confetti falls as the wheel awards **one spin**. The player copies a 12-digit code from the result panel.

<p align="center">
<img src="docs/img/lucky-wheel.jpg" width="49%" alt="The Lucky Wheel opens with numbered wedges and a pink Spin the wheel button">
<img src="docs/img/one-spin.jpg" width="49%" alt="Confetti falls as the result announces one spin on the website">
</p>

**On the website**, the player enters the code, the server verifies it and the remaining spin count goes up to one. Each code works once. The presentation says the server selects the result of the prize wheel.

![The Romanian website shows a three-step code form beside a wheel with ticket, VIP, backstage and merchandise wedges](docs/img/website-prize-wheel.jpg)

The proposed prizes include tickets, VIP and backstage access, shirts, hoodies, caps, towels and stickers. The recorded spin lands on **try again** and the site asks for a new code. The prize history already shows a voucher for a white T-shirt with a pink logo.

## The resort map and programme

The companion site opens with a countdown and an aerial view of the bay. Visitors can choose between the **boulevard, Ferris wheel, Halo Stage, promenade and beach** on the map. With the boulevard selected, the preview looks down a palm-lined street towards the water. Zoom controls and an entry button sit alongside the view.

<p align="center">
<img src="docs/img/bay-map.jpg" width="49%" alt="The selected boulevard leads past buildings and palm trees to the Ferris wheel and stage">
<img src="docs/img/four-night-programme.jpg" width="49%" alt="Four coloured planets mark the programme cards for 9, 10, 11 and 12 July">
</p>

The site sketches out four nights on two stages at the beach in Navodari, Constanta, from **9 to 12 July 2027**. Each night has its own planet and opening hours. The landing page also invites visitors to drive along the promenade, ride the Ferris wheel and find four planets. Those activities appear in the site copy. The gameplay footage follows the triangle hunt.

## Files

- [`Scene.rbxl`](Scene.rbxl): the Roblox place of the concept demo. Open it in Roblox Studio.
- [`SitePlajaTeRog-2.zip`](SitePlajaTeRog-2.zip): the companion website and its code API. It holds the site (`index.html`, the map editor `harta.js`), the Cloudflare Worker that issues and checks the one-use codes (`api/`), and the two Roblox scripts that ask it for codes (`roblox/PlajaCodes.server.lua`, `roblox/PlajaCodeUI.client.lua`). Its own `README.md` explains setup. The Roblox key isn't in the files: it is set as a Cloudflare secret (`ROBLOX_KEY`) and a Roblox secret (`plaja_api_key`).
