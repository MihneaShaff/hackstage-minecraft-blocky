# Hai la Plajă! – experiență Roblox + site festival
Proiectul are trei părți: un joc Roblox cu un concert live pe plajă, un site pentru festival și un mic server care leagă jocul de site prin coduri. În joc găsești 3 triunghiuri neon, învârți roata norocului și primești un cod de 12 cifre. Codul îl introduci pe site, unde învârți roata cu premii reale (bilete, merch, VIP).
## Cum merge demo-ul
Site-ul din video rulează local, pe calculatorul nostru (localhost:8080, pornit cu Porneste-site.bat). Nu l-am urcat pe un domeniu, fiindcă e doar un demo.
Partea cu codurile, în schimb, merge pe bune, nu e simulată:
- API-ul de coduri e un Cloudflare Worker (planul gratuit), la plaja-te-rog-api.nozmiez.workers.dev. Codurile sunt salvate în Cloudflare KV.
- Când termini quest-ul, serverul jocului cere un cod de la API. Cheia de acces stă în Roblox Secrets, nu în cod și nici în site.
- Site-ul trimite codul la API. API-ul verifică dacă există și dacă e nefolosit, îl marchează ca folosit și alege premiul pe server. Roata de pe site doar se oprește unde i-a spus serverul.
- Fiecare cont Roblox primește un singur cod, iar fiecare cod merge o singură dată.

Pentru un produs final mai lipsesc câteva lucruri: limită de încercări pe IP, o bază de date tranzacțională în loc de KV și o cheie de producție. Cheia folosită acum e de test.
## Declarație AI (Art. 5.2)
Am folosit Claude (Anthropic) ca asistent pe tot proiectul, conectat la Roblox Studio prin MCP. Generate sau asistate de AI:
- animațiile din joc și cutscene-ul de deschidere al concertului
- scripturile din joc pentru roata norocului, quest-ul cu triunghiuri și legătura cu API-ul
- site-ul: HTML, CSS, JavaScript
- API-ul de coduri (Cloudflare Worker) și scripturile de pornire
- montajul video-ului de prezentare: tăieturi, texte animate, intro și outro
### Ideea, conceptul festivalului ca un mockup la un alt festival popular la care nu putem folosi indentiatea ;)), deciziile de design și testarea sunt ale noastre cat si modelele 3D + Grafica!!!!.
Nu am folosit niciun dataset.
## Librării și tool-uri
- Joc: Roblox Studio, Luau
- Site: HTML/CSS/JS fără framework, three.js r128 pentru harta 3D, fonturile Figtree și Unbounded (Google Fonts), sistemul de design din assets/ (taste-skill, licență MIT)
- Server local: PowerShell (server.ps1)
- API: Cloudflare Workers, Workers KV, Wrangler
- Video: înregistrat cu Medal, montat cu FFmpeg, OpenCV și Cairo, fonturile Anton și DM Sans

Instrucțiunile tehnice de instalare sunt în SETUP.md.

---

## Hai la Plaja! on Roblox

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
- The `SETUP.md` mentioned in the Romanian description above is the `README.md` inside `SitePlajaTeRog-2.zip` (`SitePlajaTeRog/README.md`).
