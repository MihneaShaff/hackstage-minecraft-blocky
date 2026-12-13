# Timeline — NIBIRU in Minecraft (blocky)

Live log for the organizers. Newest entries at the top. Times are Romania time (EET, UTC+2).

---

## 2026-12-13

### 09:54 — README: the two tour pictures are visible, the screenshot gallery is easier to find
- The menu and DJ desk pictures in the judges' tour are no longer hidden in a spoiler.
- The 83 screenshots and 8 GIFs now have their own heading, "Check out the screenshots here", with a short list of what they show and a clear "Click here to open" button.
### 09:50 — The server address is back at the top of the README
- The first line of the README again says where to play: `hackstage.shaff.dev`, Minecraft Java 26.3 or newer.
### 09:45 — A shared guide for building new resort experiences
- Claude Code and Codex now use the same [NEBUNIRU guide](.claude/skills/nebuniru-experience/SKILL.md) to turn a brief into a new attraction, game or scene. It points the team to the resort's visual style, wording rules and playtests. The [README](README.md#building-a-new-minecraft-experience-with-an-agent) shows how to start with a photo booth.

### 09:43 — README: Roblox project description and AI declaration in English
- The Romanian description from 09:42 is now in English. The [Roblox README](roblox/README.md) opens with it: the three parts (game, website, code API), how the demo and the codes work, what production still needs, the AI declaration (Art. 5.2) and the tools. The screenshot tour follows, and setup points to the `README.md` inside `SitePlajaTeRog-2.zip`.
- The main [README](README.md#the-roblox-project) gets a short version in its Roblox section, and the Roblox AI use, tools and human work are added to the existing [declarations](README.md#declarations-hackstage-rules-art-52).
### 09:42 — Roblox README: project description and AI declaration
- The [roblox folder README](roblox/README.md) now opens with the team's Romanian description for the judges: how the game, the website and the code API fit together, how the demo runs, the AI declaration (Art. 5.2) and the libraries and tools used. The English tour with screenshots follows below it, unchanged.
- The setup instructions it points to (`SETUP.md`) are the `README.md` inside `SitePlajaTeRog-2.zip`; the Files section now says so.
### 09:40 — Roblox place and website files on GitHub
- The Roblox place (`Scene.rbxl`) and the companion website with its code API (`SitePlajaTeRog-2.zip`) are now in the [roblox folder](roblox/README.md#files), so the team can open them from the repository.
### 09:33 — Live: booths stop blinking, event bars sit under the top-left panel
- **No more blinking models:** the five brand booths (eMagie, Bulbuc, Transilvampira, Ladita, OPA!) were rebuilt every second, so their 3D models vanished for a frame. Now they are built once and stay put.
- **Bars under the panel:** the programme ("Next ..."), event countdowns, sponsored moments, your show and the Busculada timer now show top left, under NEBUNIRU / points / online, as lines in the same style with a small progress meter. Other plugins' bars stay in the centre.
- Tried on a copy of the server first. After the restart: 0 errors, 20 TPS, all NPCs and routes in place.
### 09:25 — Fix ready: brand booths no longer blink (live since 09:33)
- The five brand booths (eMagie, Bulbuc, Banca Transilvampira, Ladita, OPA!) disappeared for one frame about once a second, with the small screen behind showing through. Cause: since the promoters arrived, the stands were torn down and rebuilt every second. Now a stand is built once and kept while players are near.
- Checked on a copy of the live server: before the fix each booth model was rebuilt 16 times in 15 seconds and the blink showed up in 4 of 40 frames. After the fix: 0 rebuilds and 0 blinks in 120 frames. The Ferris wheel, a gate, Arena A and the Busculada did not blink before or after.
- NibiruEvents 0.8.6. Docs: [ACTIVATIONS.md](minecraft/docs/ACTIVATIONS.md#the-booth-stays-put-086). Goes live with the next restart.
### 08:55 — The bar at the top joins the panel: "Next" and countdowns now sit under it, top left (ready, not on the server yet)
- The bar that said what is on next ("Next Wiz Cafealifa · The Beach · in 1 h 10 min") is no longer in the middle of the screen. It is a **second line right under the NEBUNIRU panel**, in the same style, with a small pink meter at the end.
- The same goes for every bar of our resort: event countdowns, sponsored moments on the main stage, Your Show and the Busculada timer. Each gets its own line, one under the other. When there is nothing to show, there is no empty line.
- All lines disappear while a menu is open and come back in the same order.
- Checked on the test server on a copy of the live map: the panel, the "Next" line and a concert countdown on the main stage, at two screen sizes and with the menu open. [Pictures](minecraft/docs/HUD.md#the-lines-under-the-panel). We also took a burst of frames while the countdown ticked: no flicker. Not yet seen in the game: the Busculada, sponsored moment and Your Show lines (they use the same code as the countdown).
- Going live needs NibiruEvents 0.8.6, NibiruUI 0.3.3, the new pack files and a pack rebuild.

### 08:42 — README: every screenshot is in a spoiler
- The in-game pictures in the judges' tour and the Roblox pictures now open from a spoiler too, like the 83 in "In-game screenshots". Only the cover picture and the aerial render stay visible.
### 07:58 — 83 in-game screenshots and 8 GIFs in the README
- The README now has an "In-game screenshots" spoiler under "Inside the resort": 14 areas, from the gates and menus to the rides, skatepark, circus, beaches and Arena A. Captions: [showcase](minecraft/docs/img/showcase/README.md).
- The GIFs are time-lapses (the test client records about 5 frames a second).
### 07:57 — 83 screenshots and 8 GIFs of the whole resort, ready for the README
- Taken in the game on a test copy of the live map: the gates, the beaches on every side, the food boulevard, the shop and its prize wheel, the brand plaza, eMagie deliveries, the skatepark, every Lunapark ride with its attendant, the ziplines, the fair games, the Big Top, the stages and a show, Hype Play, chess, the courts, the people chatting around the resort, and the full-screen menus.
- GIFs: the Ferris wheel, a carousel ride, the beach zipline, the human cannon, a skate ollie, the stage lasers, a chat between two kids, and the menus opening.
- In [`minecraft/docs/img/showcase/`](minecraft/docs/img/showcase/README.md) with a caption for each picture. The block for the README is ready in [snippet.md](minecraft/docs/img/showcase/snippet.md).
- One sign to change on the food boulevard: a restaurant is called "Burger King Kong", which contains a real brand name. It is left out of the pictures.

### 07:53 — Live: Busculada bumper cars and the big hammer at the Lunapark
- **Busculada:** right-click Nea Busca at the gate to get in a car (W forward, S back, SPACE turbo). Bump the other players and the tourists, then the podium and the points.
- **Big hammer at the Lunapark:** Tata Ciocanel starts a round; hit the bell for points (three paid rounds a day, shared with the zipline hammer).
- Tried on a copy of the server first. After the restart: 0 errors, all NPCs in place, 20 TPS. Known: the hammer's lamps don't light up yet. Docs: [BUMPER-GAME.md](minecraft/docs/BUMPER-GAME.md).
### 07:48 — A tour of the Roblox concert and hoverboard quest
- Added a [walkthrough of Hai la Plaja!](roblox/README.md) with 12 screenshots from the concept demo. Follow the player from the waterfront stage to three neon triangles, then see how a single-use code takes the reward from Roblox to the website.
- The tour separates the recorded gameplay from the proposed resort programme and prizes. The Roblox folder contains the guide and screenshots only.

### 07:45 — README pitch shows the whole resort; companion concept removed
- The opening line now lists what players actually do: eMagie deliveries, skatepark tricks, ten plaza games, circus stunts, the Ferris wheel, zipline and fair rides, and what points buy (merch, the prize wheel, a turn at the DJ decks in Arena A).
- Removed the companion browser prototype and the proposed Roblox concepts from the README (the team dropped that idea).
- The licence now lists Shaff.dev next to Blocky Studios as a contact for permission requests.
### 07:44 — Busculada, a big bumper car game, and a second "Bate clopotul" (test server only)
- **Busculada:** a loud, colourful arena on the lawn behind the Ferris wheel, twice the size of the old bumper cars. Up to 8 players drive for 90 seconds. Ram other cars and the tourists walking on the floor, who fly off with a squeak, see stars and walk on. Nobody gets hurt. There is a golden tourist, combos, a boost, three power-ups (giant horn, spring bumper, oil slick), a live ranking and a podium. NPC drivers fill the empty cars.
- **A second hammer** at the Lunapark gate: a tower 28 blocks high, a mallet that swings, a puck that climbs between lights and a bell on top. The daily limit is shared with the one at the zipline tower.
- **Each game starts at a person**, like the rides: Nea Busca at the Busculada gate, Tata Ciocanel at the big hammer. They use the same talk-to-people system as the rest of the resort.
- Points work like the other fair games: at most 15 a round, 3 paid rounds a day.
- Pictures: [outside](minecraft/docs/img/busculada/outside.jpg), [driving](minecraft/docs/img/busculada/driving.jpg), [a tourist flying](minecraft/docs/img/busculada/tourist_hit.jpg), [podium](minecraft/docs/img/busculada/podium.jpg), [the hammer](minecraft/docs/img/busculada/hammer.jpg). How it works: [BUMPER-GAME.md](docs/BUMPER-GAME.md).
- Checked on the test server after the move to the shared talk-to-people system: both keepers start their game from a right-click.

### 07:42 — Live: circus, points panel top left, skating with clicks, textures before you enter
- **Circus** on the server: cannon, hammer, trapeze and popcorn, plus 60 small scenes on the beaches.
- **Top-left panel** for every player: NEBUNIRU logo, your points, players online. It hides while a menu is open.
- **Skatepark:** left or right click pushes the board; a controls panel shows on the right while you ride (`/skate ui` turns it off).
- **Textures at login:** the download screen now shows while you connect, before the world appears. Tried on a copy of the server with a test client first.
- **Arena A:** music between acts, a crowd in front of the stage, "Paza scenei" (500 points to go on stage), 7 light shows.
- Checks after the restart: 0 errors, 19 TPS, all NPCs and routes in place. Restart took about 2 minutes. Log: [SERVER.md](minecraft/docs/SERVER.md).
### 07:40 — The whole server is in the repo, cleaned of secrets
- [`minecraft/server/live/`](minecraft/server/live/README.md) is a copy of the live server: the whole map, every plugin and every config, with a guide to run it.
- Left out: player data (points, scores, prize wins, reward codes), logs, Mojang code, backups. The one real secret (`management-server-secret`) and the server IP are replaced with `[REDACTED]`. A scan of the whole repo and its history found no other keys, tokens or passwords.
- Removed what we no longer need: the third-party promo video of the real festival (28 MB) and the official map picture. The description we wrote from them stays.
- `online-mode=true` is confirmed on the live server.
### 07:30 — The resource pack downloads before you enter the resort (NibiruCore 0.5.3, live since 07:42)
- Players now get the download screen **while they log in**, before the world appears, the way vanilla servers do it. Nobody walks around the resort without the models, menus and sounds while the download runs.
- A very slow download (over 2 minutes) lets the player in and finishes in the game. Players who already have the pack aren't sent it a second time.
- After a new pack build, the next logins get the new pack; `/nebuniru pack send @a` still pushes it to players already online.
- Built and unit-tested; not yet tried with a game client (no free test slot). How it works: [RESOURCE-PACK.md](minecraft/docs/RESOURCE-PACK.md).
### 07:30 — New panel in the top-left corner: logo, your points, players online (live since 07:42)
- Every player now sees a small panel in the **top-left corner**: the NEBUNIRU logo, their points and how many players are online (for example "12 online"). It replaces the points counter at the top right, which covered the top of the menus.
- Points change the moment they are earned. The online number changes when someone joins or leaves.
- The panel **disappears while a menu or the cinematic tour is on screen** and comes back after. `/ne hud off` hides it, `/ne hud on` brings it back.
- Players without the texture pack see one simple line at the top instead.
- Checked in the game on the test server at three screen sizes and with the main menu open: [pictures and details](minecraft/docs/HUD.md). Not yet checked with an older (26.3) game or during the cinematic.
- Going live needs NibiruEvents 0.8.4, NibiruUI 0.3.2, the new pack files and a pack rebuild.
### 07:25 — Repo reorganised: `minecraft/` and `roblox/`
- Everything for the Minecraft resort (plugins, models, pack, docs, tools, website) is now in [`minecraft/`](minecraft). The new [`roblox/`](roblox) folder is for the Roblox side. The root keeps only the README, this timeline, the license, the AI conversations and the logo.
- All 3,234 files moved with their history. All links in the docs were rewritten and checked, and all 11 plugins build from the new place. No change on the server.

### 07:18 — Skatepark: any click pushes the board, and the controls are on screen (NibiruSkate 0.1.2)
- While riding, a left or a right click gives a push, like W. Clicking very fast does not go faster than W and gives no points; a click never hits anything, breaks a block or opens a shop while riding.
- A small panel on the right side of the screen shows the controls (push, turn, ollie, grind, get off, the 60 second run) while someone is on a board, and disappears when they step off. `/skate ui` hides it.
- Tested on the test server as a normal visitor in adventure mode, with the same WorldGuard rules as the live server. Not on the live server yet: it needs the new jar, the new pack pictures and a restart.

### 07:08 — Talk to people instead of clicking the air, a fair prize wheel, 10 new games, 100 places
- **At every ride, game and bar there is now a person to talk to.** Right-click Tanti Lili at the carousel, Costel at the drop tower, Roxana at the rink, the zipline staff, the referees, the bartenders and the cooks. The invisible click spots are gone. We checked every ride in the game and moved the five ride operators out of the entrance arches, where the arch was catching the click.
- **The shop's prize wheel now stops on the prize you actually get.** A spin costs 1,500 points, "Inca o data" is a real free spin, and you start it by talking to the wheel host.
- **Ten pavilion games** in the brand plaza: jump, sequence, sort, aim, freeze, run. Talk to the pavilion's host to start a round.
- The server now takes **100 players**, has its own **icon** in the server list, and shows the two-line text. [Deploy log](minecraft/docs/SERVER.md).

### 07:03 — The Big Top games and 60 funny beach scenes are ready to install (test server only)
- **Human cannon:** click *Tunarul Bum*, aim with the mouse, hold SPACE for the power, fly through three hoops into the net. Up to 9 points a shot, the best shot of the day stands on the podium with the player's skin.
- **Hammer tower** (*Nea Ciocan*), **trapeze** (*Acrobata Lili*) and free **popcorn** (*Porumbita*). Every game starts at a person you can see.
- **Beaches:** 60 funny scenes (a duck captain, a crab band, a dolphin, a telescope...) that hop and say a line when clicked. `/nebuniru circus check` tested all 60 places on the test copy of the beaches: none needed moving.
- Tried with a real player on the test server: [cannon](minecraft/docs/img/circus/flight-hoop.jpg), [net](minecraft/docs/img/circus/net.jpg), [hammer](minecraft/docs/img/circus/hammer.jpg), [trapeze](minecraft/docs/img/circus/trapeze.jpg), [duck](minecraft/docs/img/circus/decor-click.jpg). Not on the live server yet. How it works: [CIRCUS.md](minecraft/docs/CIRCUS.md).
### 07:00 — Arena A comes alive (branch, not live yet)
- **Music at the main stage.** When no artist and no show is on, the programme's own songs play shuffled for everybody in the arena, from the stage, fading with distance. They stop at once when an artist, a show or a sponsored moment starts.
- **A real crowd.** About 60 people stand in front of the stage while players are around: packed at the front, fewer at the back, some with light sticks and phones, a few on shoulders. They dance to the music and cheer on the drops, and keep the bridge, the crew lane and the walkways free.
- **Paza scenei sells the stage.** The NPC in front of the end of the bridge sells a turn on the main stage for 500 points (it was 80). When it is your turn, a click on it puts you on the bridge and you walk up to the stage. Not enough points: it tells you how many are missing. Money back if the turn doesn't happen, as before.
- **A light show with every turn.** Seven light shows (lasers, moving heads, flames, CO2, confetti, fireworks, screens) follow the beat of the song; each turn gets the next one, none twice before all have run. Two make the sky night for the audience and give it back at the end.
- Fixed: the sky stayed dark after an organiser stopped a show with `/ne show stop`.
- Docs: [PROGRAMME.md](docs/PROGRAMME.md#arena-a-between-the-acts), [YOUR-SHOW.md](docs/YOUR-SHOW.md#light-shows). NibiruEvents 0.8.3.
### 06:50 — New server list text, icon and corner display on the way
- The server list will show two lines: "NEBUNIRU » statiunea de pe plaja" and "Roata • Zipline • Skate • Mancare • Scena". It is written on the server and appears at the next restart, together with the new server icon.
- In the works: the server icon (a pixel picture of the resort) and a display in the top-left corner with NEBUNIRU, your points and how many players are online.

### 06:49 — NEBUNIRU server icon ready, not on the server yet
- We chose the sunglasses-wearing planet from the resort entrance and Ferris wheel. [See how it looks in the multiplayer list](minecraft/server/icon/serverlist-mock.png) or [compare the three designs](minecraft/server/icon/README.md).

### 06:37 — The resort is open to everyone, and protected
- **No whitelist any more.** Anyone can join on the public address. The server list now says "NEBUNIRU statiune". For a short name, add an SRV record: [how](minecraft/docs/PUBLIC-SERVER.md#dns-srv-record).
- **Nothing can be broken.** Players arrive in adventure mode, and WorldGuard covers the whole map: no breaking or placing blocks, no damage, no PvP, no monsters, no fire or explosions. Trying to build shows "Asta e decor: in statiune nu se strica si nu se construieste." NPCs, rides, the skate board and all clicks still work; this was checked as a normal player on the test server first.
- The pack and the prize wheel site are also reachable from outside, so new players get the models and menus.
- Also on the server: the skate board no longer floats next to you while you ride (NibiruSkate 0.1.1), and only the team can change shared waypoints.
### 06:31 — Shop wheel: it stops on the prize you really get, a spin costs 1500 points (NibiruShop 0.1.1, not on the live server yet)
- **Bug fixed:** the wheel in the NEBUNIRU Shop turned the wrong way, so it stopped on the mirror image of the prize (you saw -20% and got "Inca o data"). The prize itself was always the right one; now the wheel shows it too. A test checks this for 4800 spins. Not tried in the game yet: no free test slot for 30 minutes.
- **A spin costs 1500 points** (five days of games), at most 3 a day. Without enough points you see how many are missing and nothing is taken.
- **Every spin gives something:** a ticket code from -10% to -99%, 500 points back, a piece of merch, or "Inca o data", which now really means one more spin, free.
- **Talk to the wheel's host**, the NPC next to the wheel, to spin. The host announces every spin to the people around.
- Same name and colour for each prize on the wheel, the menu, the chat and in /inventar. [Odds and details](minecraft/docs/SHOP.md).

### 06:29 — Every pavilion of the brand plaza has a game (ready, not on the server yet)
- **Ten one-minute games**, one per pavilion, for 1 to 8 players: jump into Bulbuc bubbles, step the Transilvampira vault code (backwards when the fangs come), sort eMagie parcels without breaking the glass ones, throw Ladita fruit into a sliding crate, freeze for the OPA! flash, carry the AloLO signal across the floor, run the Talpici lace, drive VinAcu passengers through traffic, race to Puf's parasols, find IncaUnu's missing film picture.
- **Every round starts at the host** behind the counter: click them, then step on the court during the 8-second countdown. Each game has its own host with funny lines.
- Notes that climb with every good move, the score and the time on the pavilion's LED wall, and a big ending when the team reaches the goal (bubbles, coins, confetti, the brand's prop rising over the court).
- Points like the other games: up to 10 a round, twice a day per game, plus the best scores of the day in `/nebuniru plaza`.
- Nothing changes in the world: everything is light, objects and particles that disappear after the round.
- **Tested** by 45 automatic checks of the rules. **Not tried in the game client yet**: both test slots were busy for 30 minutes. [How each game plays](minecraft/docs/PLAZA-GAMES.md) · [the LED wall](minecraft/docs/img/plaza/boards.png)

### 06:23 — The player journey in NEBUNIRU
- Updated the [pitch](README.md) to show how an eMagie delivery earns points for a performance at Arena A. Booth 039 identifies our team’s location at Hackstage.
- Kept the Blocky name visible in the [AI transcripts](chat-history/) and masked internal hostnames in the project history.

### 06:17 — Skatepark tested with real keys; small fix ready (NibiruSkate 0.1.1)
- On the test server a scripted player pushed, carved, did an ollie, a 50-50 on a rail, a fall with the quick restart, the 60 second run and a visit to the board shop. Everything works.
- One fix: the board a player held floated next to their skater while riding. It now leaves the hand during the ride and comes back when they step off. Not on the live server yet: it needs the new jar and a restart.
- Pictures in the [skatepark guide](minecraft/docs/SKATE.md).

### 06:16 — On the server now: 47 new people around the resort and the new Ferris wheel
- **47 new people** on the beaches, the food boulevard, in front of the shop, at the brand plaza, on the skate stands, at the zipline tower and at the Big Top. They chat with each other when you come close and answer when you right-click them. Before going up we found that they would have stood still (they had no "start when a player comes" distance), fixed it, and added a check so it cannot happen again. [Pictures](minecraft/docs/ZONE-LIFE.md#ambient-cast-added-on-2026-12-13).
- **Ferris wheel:** stand in the lit zone, 30 seconds, then two turns without stopping, with Nea Volt at the control desk (see 05:56 below). Ridden on the test server, on a copy of the live map, just before.
- **Courier:** the trail goes around benches and kerbs, and an upper floor no longer counts as being on the trail. **Food:** take-away is asked from a waiter; there is no invisible click spot at the pass any more.
- Restart of about 2 minutes. Everything checked after it: no errors, 42 of 42 courier addresses, no old words or diacritics anywhere in the world. [Deploy log](minecraft/docs/SERVER.md).

### 06:09 — A person at every action, no more clicking the air
- Every ride except the Ferris wheel (you board it by standing in its zone) now has an attendant at its entrance: right-click **Tanti Lili Calut** at the carousel, **Costel Gravitatie** at the drop tower ("Centura pusa? Hai sus!"), **Roxana Rotila** at the roller rink, and so on. A closed ride: the attendant tells you.
- Attendants on the three zipline decks, stall keepers at the balloon gallery and the bell hammer, a referee at football and basketball, **Nea Rege** at the giant chess and **Pusa Premiu** at the Hype Play prize desk.
- People who were already there now do the job: the brand promoters start their stand's game, the bartenders at VIP and the Beraria open the menu, the Food Corner cooks, the food street staff and Bogdan at the skate shop.
- Chairs, tables, kiosks, game machines and the zipline harness stay clickable as before. [Full list and install steps](minecraft/docs/ZONE-LIFE.md#operators-npcs-that-do-the-action). Not on the live server yet.
### 06:09 — Booth 039 submission records and reuse terms
- Added the [UI and resort conversation](chat-history/2026-12-12-13-event-ui-and-menus.md) with the team's requests, playtests and revisions. Marked private details in both [chat transcripts](chat-history/) with `[REDACTED]`.
- Linked the [rights notice](license.md) from the pitch and excluded local delivery archives and server backups from Git.
- Removed private connection details from the public-facing docs. New installations use a local wheel URL until the operator supplies a player-facing address. The test runner reads the host from local configuration. No live server changes.

### 05:56 — Ferris wheel: stand in the zone, 30 seconds, then two turns without stopping (ready, not on the server yet)
- **No click any more.** In front of the wheel there is a lit zone on the ground. Stand in it and a 30 second counter starts, shown big above the entrance, on a small board and on screen. Step out and you are out.
- At 0 the wheel stops once and seats everybody who waited, about 2 seconds per cabin. Two friends standing together share a cabin. Then it does **two full turns without any stop** (about 2:30), and each rider steps off when their cabin passes the bottom.
- While it runs, the counter shows the real time until the next boarding. With more than 40 players, the rest are first next time.
- New at the wheel: the operator Nea Volt at a control desk with lamps (green: come in, yellow: boarding, red: running) and a lever, plus a sparking electric cabinet. Click the desk for a joke; admins get "start now" and "emergency stop".
- Tested in the game on the test server: [zone](minecraft/docs/img/rides/wheel-zone.jpg), [counter](minecraft/docs/img/rides/wheel-counter.jpg), [desk](minecraft/docs/img/rides/wheel-desk.jpg).
### 05:33 — Booth 039 guide for Hackstage.ai judges
- Updated the [pitch](README.md) with the route from the eMagie stand to Arena A and the two reward wheels, the latest menu and show changes, and two renders of our resort.
- Separated the Minecraft demo from past Blocky Studios campaigns. No server changes.

### 04:39 — 47 more people to meet around the resort
- The beaches, food boulevard, shop, brand plaza, skate stands, zipline tower and Big Top have 21 new conversations. Listen for the corn seller or ask the fisherman what he caught.
- Five visitors now answer the original brand hosts. Right-click the cast for short replies, including the people waiting in the old food queues.
- [Cast list and placement checks](minecraft/docs/ZONE-LIFE.md#ambient-cast-added-on-2026-12-13). Checked offline. The server config merge and in-game walk-through are still pending.

### 04:13 — Ferris wheel station models ready for integration
- The [operator’s desk, electrical cabinet and countdown board](minecraft/models/rides/README.md#wheel-station--3-additional-trackers-11-bones-and-one-text-display) are ready for the ride team. The lever moves, the cabinet sparks and the board leaves room for the live countdown. These models have not been deployed.

### 04:13 — Food, shop, skateboards, deliveries and the zipline tower work on the live server
- **Food street:** right-click a kiosk, order, take a number, sit at any table and a waiter brings the food. Ten restaurants, inside, on the terrace and on the roof.
- **NEBUNIRU Shop:** clothes to wear, the IRL Rewards wheel with discount codes, all kept in `/inventar`.
- **Skatepark:** a board appears in your hand; right-click to ride. `/skate` opens the board shop.
- **eMagie deliveries:** click Viorica Viteza at the eMagie stand. A trail of sparks leads you around the walls.
- **Zipline tower** next to the shop, with a line down to the beach, a balloon gallery and the "ring the bell" hammer game.
- **Stage:** the line-up artists perform by the timetable, brands can sponsor a moment, and a player can buy the stage for one song with points.
- **Not played by a person yet:** riding the skateboard with the keys, the two games by the tower and the water lift. Pictures: [food street](minecraft/docs/img/resort/live_food.jpg), [inside](minecraft/docs/img/resort/live_foodin.jpg), [shop](minecraft/docs/img/resort/live_shopin.jpg), [tower](minecraft/docs/img/resort/live_towerb.jpg), [skatepark](minecraft/docs/img/resort/live_skate.jpg).
- **Coming:** a 30-second boarding counter and an electric panel for the Ferris wheel, bumper cars you crash into people with, the Lunapark hammer, the Big Top cannon.

### 03:56 — New menus on the live server
- **Fixed:** the sky behind the menu no longer jumps when you move the mouse.
- **New:** a sunrise with small spaceships behind every menu, and `/warp` with 24 destinations in 7 neighbourhoods, the new quarter included.
- The act at the chessboard is now called *Playboi Cartoane*: without diacritics the old name was a real artist's.
- The Zipline Tower and the Games Corner are already in `/warp`, but they are built in the next step. Until then you land on grass.

### 03:50 — The big update is on the live server
- **Join and look:** the 3D NEBUNIRU gate on both entrances, seven rideable 3D rides in the Lunapark, a beach on every side, the street with 10 restaurants, the shop, the brand plaza, the skatepark, the recoloured map, sunrise and spaceships.
- Everything that was there is still there. The map is saved from before the update, and each part can be undone by itself.
- **Not working yet:** ordering food, buying clothes, riding skateboards and the parcel game. Those buildings are only scenery until their plugins are tested and installed.
- Rejoin and accept the new resource pack, otherwise the models look wrong. Pictures: [gate from the beach](minecraft/docs/img/resort/gate_view.jpg), [Lunapark](minecraft/docs/img/resort/fairground.jpg).

### 03:31 — The NEBUNIRU gate model is back
- Our big 3D entrance gate (the planet with sunglasses and the gold ring) was finished on 12 December, but the plugin that places it was never installed on the server, so the old block gate stayed.
- It now stands on both entrances of the test server and says BINE ATI VENIT on both sides. The old blocks are saved and one command puts them back. [Picture](minecraft/docs/img/resort/gates.jpg)
- Also joined into one build: the seven rideable rides and the new wording (no diacritics, resort instead of festival).

### 03:28 — The AI chat behind the map is in the repo
- The full conversation about the server and the first map (12 December, 10:20 to 14:39) is now in [chat-history](chat-history/2026-12-12-blocky-map-and-server.md): every message, and a short list of the work done in between.
- IP addresses, login codes and similar details are removed. Nothing changed on the server.

### 03:08 — The rides have real 3D models, and you can ride them (ready, not on the server yet)
- The Ferris wheel, roller coaster, carousel, chair swings, drop tower and bumper cars now use 3D models instead of blocks, each with its own entrance sign. The roller rink gets a mirror planet.
- You sit in the real seats: wheel cabins, coaster cars, carousel horses, swing chairs. They move together with you.
- Tested in the game by riding every ride and looking at the pictures: [before and after](minecraft/docs/RIDES.md#3d-models).
- The old block rides are saved first. One command switches to the models (`/ne rides swap all`), one puts the old blocks back (`/ne rides restore all`). Nothing changes on the server until someone runs it.

### 03:02 — Clearer signs and steadier textures around the resort
- We checked 374 models beside a player and reviewed 116 pictures from the resource pack. Both sides of the gate now say BINE ATI VENIT. We enlarged the small restaurant names and cleaned up stretched and overlapping paint on the rides, shop displays and stage equipment. [What changed and what still needs a look](minecraft/docs/TEXTURE-AUDIT.md)

### 03:00 — Big Top games and beach scenes ready for integration
- The circus has 15 new models, including a human cannon act with three hoops and a scoring net, a strength test and a unicycle bear. The game positions and animation cues are ready for the plugin team.
- 24 new beach models have 60 planned spots, from a crab band to a seagull stealing chips. Checked in offline previews. Client rehearsal and installation are still ahead. [Big Top](minecraft/models/circus/README.md) · [Beach scenes](minecraft/models/decor/README.md)

### 02:57 — The new district stands on the test server (not on the live server yet)
- All new areas were built together on a copy of our live map, without errors and without touching what was there: a **beach on every side** with bars, piers and a lighthouse, a **street with 10 caricature fast-food restaurants**, the **NEBUNIRU Shop**, a **brand plaza with 10 pavilions** and a big **skatepark**.
- **The map is more colourful:** 146,000 grey ground and wall blocks became pink, gold, coral and blue. It can be undone with one command.
- **Sky:** it is always sunrise, and four spaceships cross the sky.
- 214 new 3D models are in, including the new Lunapark rides. The code that makes you order, buy, skate and ride is finished next.
- Pictures: [food street](minecraft/docs/img/resort/food_street.jpg), [from above](minecraft/docs/img/resort/food_high.jpg), [shop](minecraft/docs/img/resort/shop_front.jpg), [brands](minecraft/docs/img/resort/brands_high.jpg), [skatepark](minecraft/docs/img/resort/skate_high.jpg), [beach](minecraft/docs/img/resort/beach_s.jpg).

### 01:43 — Menu texts on the server have no diacritics any more
- The gentler descriptions and the texts without diacritics were in the plugin, but the server still used its old text files. They are replaced now, without a restart.

### 01:38 — The big resort update starts: a plan everyone builds from
- **What is on the server stays.** New things are added on top: a street with 10 caricature fast-food restaurants, the NEBUNIRU Shop, a brand plaza, a big skatepark, beach on all sides, better rides, a working eMagie delivery game and more.
- [The plan](minecraft/docs/RESORT-PLAN.md) says where each part goes and which plugin does what, so several AI agents can work at once without getting in each other's way.
- Points, menus and the player's inventory now have one shared interface that every game and shop uses.
- **Words:** NEBUNIRU is a resort, not a festival, and no text has diacritics.

## 2026-12-12

### 20:09 — Presentation tour fixed (0.6.1)
- The tour no longer freezes on the jump to the brand area: the next place is loaded in advance, and far jumps fade through black for a second.
- Cinema black bars; every text now appears in the picture in a framed box at the bottom left, with titles in the middle and a small chapter tag at the top. Nothing in the boss bar or above the health bar, and no points popups. Record with **F1**: it hides the game HUD and keeps the tour's own picture.
- The festival's name no longer appears in the tour; in-game texts that said NIBIRU now say NEBUNIRU.
- New shot: real brands that already ran Minecraft activations with the team (LEGO, NVIDIA, Carrefour, Retele Electrice), as text. The tour now lasts 3:01.

### 20:13 — The main command is now /nebuniru
- `/nebuniru` replaces `/nibiru` (for example `/nebuniru pack build`, `/nebuniru events`). `/nibiru` still works, so nothing breaks. Help texts and docs use `/nebuniru`.

### 20:19 — Tour: the jump to the brand area works (0.6.2)
- On a long jump, the game lost the camera: the picture froze and the texts slid off the screen. The tour now reconnects the camera after every long jump.

### 20:28 — Tour: steady black bars and texts (0.6.3)
- The black bars and the texts shook on screen during camera moves. They are now attached to the camera itself, so they stay perfectly still.

### 20:55 — Tour texts glued to the screen, fireworks lower (0.6.4)
- The tour's black bars, texts and fades are now drawn directly on the screen through the resource pack, so they can't shake. Record **without F1** and with chat hidden.
- Main stage fireworks now burst just above the stage instead of very high, so they fit in the picture.

### 21:14 — Main stage fireworks lower and in front (0.6.5)
- The fireworks now burst just above the roof line, over the front edge of the main stage, so the whole crowd sees them (before, they burst high up behind the stage).

### 21:30 — Big update on the server: stage, stands, disco, reports, no diacritics
- **Main stage:** the block speaker towers and the loose iron bars are gone, replaced by truss towers with hanging speakers and subs, on pads with proper barriers.
- **Brand stands** moved to open, easy-to-reach spots; `/ne brands check` confirms all five are clear.
- **Silent disco:** a DJ at the booth, dancers with headphones, a host and a few lights.
- **Campaign reports:** `/ne report <brand|all>` writes a report per brand (players, plays, time spent, peak hours, trend) with an AI summary.
- **Texts:** no more "nebun" wording and no diacritics in any menu, message or sign text.
- **Custom models** no longer disappear when you stand next to them (BetterModel line-of-sight culling turned off).
- Food court drinks work again.

### 21:59 — Backstage with artist village, new food court (0.6.8-0.6.9)
- **Backstage** behind the main stage: guarded gate (crew or artist pass), stairs up to both stage wings, production and catering corners, staff NPCs.
- **Artist village:** seven decorated cabins (Luma, Rivo, Aura, Kito, Vela, Nori, Sola), each with sofa, lit mirror, rug, plants and rider table.
- **Partner fence:** 44 printed fence banners with the partner brands, readable from the crowd.
- **Food court:** open stalls with awnings, lit menu boards with prices, string lights, people queuing and eating at tables.

### 22:05 — Zipline fixed, central stage turned around (0.7.0)
- **Zipline:** right click on the start post now works in creative too and from anywhere near the post; if a ride can't start, a message says why.
- **Central stage** now faces south, toward the crowd; lights, DJ and steward turned with it.

### 22:40 — Brighter green, no sand at the main stage, real DJ booth on the central stage, new venues (0.7.1–0.7.2)
- **Space Theatre:** reclining seats under the dome and a 2-minute space show (galaxy, Saturn, Earth, comet, nebula); the lights dim while it plays.
- **The Fool:** a comedy club with 30 seats, tables, an NPC audience that laughs and claps, and a comedian on stage with a mic and spotlight.
- **Padel** plays like a real match now (serves, glass walls, net, scoring). Football, padel, basketball and Hype Play table football start against an **NPC opponent** if nobody else joins within 5 seconds.
- **Greener resort:** grass and trees are a brighter, livelier green (new resort biome). If you still see the old colours, rejoin.
- **Main stage arena:** the sand-coloured floor is paved like the other plazas.
- **Central stage:** the DJ now has a real DJ booth instead of the FOH desk.
- Flight case lids in the backstage no longer flicker.

### 22:59 — Giant chess and the maze are playable (0.7.3)
- **Giant chess:** right click the white or black podium to play, with real rules and big pieces. If nobody joins in 10 seconds you play against an NPC. Points: 40 for beating a player, 30 for beating the NPC, 3 times a day.
- **Maze:** step on the start mat; a timer starts. Collect 3 crystals only you can see, reach the lit centre, get points and a place on the best-times board. The guide at the entrance explains it; SHIFT + click him for lantern mode (dark, +10 points).

### 23:01 — Lunapark rides and roller rink work (0.7.4)
- Right click the sign at the entrance of each ride: **Ferris wheel** (one 90-second turn), **carousel** (bobbing horses, waltz), **drop tower** (lift, 3-2-1, free fall, soft brake), **bumper cars** (drive with W/A/S/D, SPACE honks, NPC cars join when few people are there), **roller coaster** (2 laps), **swing ride**. SHIFT gets you off safely at the exit.
- **Roller rink:** walking through the gate gives you skates (faster, slippery). Laps are timed: 3 points a lap, up to 10 laps a day, a 10-point bonus for the day's record. Disco lights and music while someone skates.

### 23:08 — Livelier green, connected glass and bars (0.7.5)
- Grass and trees are a much lighter, brighter green.
- Glass panes, iron bars, fences and walls now join up across the resort (padel, basketball and everywhere else): 3,184 blocks fixed. After building an overlay that adds such blocks, run `/ne blocks connect` again.

### 23:12 — New README: the project pitch
- The GitHub README now opens with a presentation for people who don't play Minecraft: what the project is, why it matters for NIBIRU (brand activations → creators streaming → young players → points → prizes on the website → tickets), what is already built, what brands and artists get, and who builds it (Blocky Studios). The technical docs follow below it.

### 23:22 — Stage wings, crew tunnel, private artist rooms, new food counters, partner fences, Beraria (0.7.6)
- **Stage wings:** both sides of the main stage now have a real side-stage hidden behind black flats: road cases, spare decks and mixers, the next artist's gear waiting and a stage manager desk. A lit walkway leads straight to the DJ booth.
- **Crew tunnel:** a closed, roofed and lit corridor runs from FOH to the runway, with covered stairs onto the B-stage. Crew only.
- **Artist rooms:** the cabins have solid walls, doors with the artist's name and privacy screens. Nobody can see inside from the lane anymore.
- **Food:** 77 old block stalls are gone. 14 open food counters with vendors are spread along the main paths, and you can order at all of them.
- **Partner fences:** 39 printed fence panels for all the brands around the resort (entrance, sports courts, Hype Play, zipline landings, technical areas).
- **Beraria:** three alcohol-free bars (Halba, Limonaderie, Fresh) with free drinks and a point for the first drink each day. A small stage with a house band (singer, guitarist, drummer) plays a 36-second tune on loop, with dancers and fans. 26 picnic tables you can sit at, lounges, lights and an entrance arch. 44 people in total.
- **README:** now includes the declarations the Hackstage rules ask for (AI tools, which parts are AI-generated, libraries and references).

### 23:27 — Black crew tunnel removed
- The black tunnel from FOH to the runway is gone. The technical corridor is open again and fenced like the pit: iron bars on both sides, lights every 8 blocks, a gate at FOH and one at the pit. The stage wings stay.

### 23:44 — New trampoline park in Hype Play (0.7.7)
- The old slime squares are gone. There are now **6 real round trampolines** in 6 colours, with a black mat, padded rim and legs.
- **You bounce higher with every jump** (6 levels, up to about 11 blocks). SHIFT when you land stops you. No fall damage.
- **A glowing ring floats over each trampoline**, each one higher. Go up through all 6 within 2 minutes for 3 points (once a day). The first ring of the day gives 1 point.
- A soft-play floor, a padded wall with two entrances, lights, a rules board, an instructor who explains the game and a kid cheering.
- `main` on GitHub now has everything from the feature branch, including the new README.

### 00:34 — Prize wheel website (Roata norocului)
- **New website** where players spend their in-game points on a prize wheel. You sign in with no password: type `/ne site` in the game and click the link.
- A spin costs 50 points, at most 5 a day. Prizes: 4 free tickets for Promenada NEBUNIRU, a free NIBIRU ticket, 30% / 20% (concerts) / 10% off, free after party entry, a VIP day, a NEBUNIRU T-shirt, 25 points back, or try again. Each prize shows its odds, and the rare ones have a daily stock.
- Voucher prizes get a code (`NBR-XXXX-XXXX`), shown on the site and in the game chat. "Premiile mele" keeps them all.
- Built with Codex (the page) and Claude (the server part, checks). It looks like a festival app, works on phones, and has a demo mode (`?demo`).
- The team tested the prize wheel on a private network. The codes are for demonstration only.

### 19:53 — 0.6.0: brand games, sports, food court, VIP, ziplines, central stage and the presentation tour
- **Brand experiences:** each brand has its own 40-second game with a promoter, live score, finale and daily leaderboard: Bulbuc (catch bottles on a conveyor), Transilvampira (bank gold before the vampire), eMagie (sort parcels), Ladita (stack crates), OPA! (strike the pose before the flash). Brand Quest gives a bonus for playing all five. `/ne brands` shows your progress.
- **Sports:** football you can play (ball, goals, teams, timer), basketball and padel.
- **Food court:** menus with prices; click and you get the food or drink, free and non-alcoholic.
- **Main stage:** the NIBIRU lettering is replaced by a textless planet emblem; the fast arrows on the screens are replaced by slow orbit, wave, starfield and sunset loops.
- **NPCs:** all 51 checked; the ones standing in walls, fences or in the air were moved, and each has a role in its zone. `/ne life check` finds 0 problems.
- **Ziplines** work: board the trolley and ride; **central stage** rebuilt as a real small stage; **VIP decks** rebuilt with ramps, shade, 34 seats and a soft-drinks bar (`nibiru.events.vip`).
- **Fireworks:** six custom shapes, 20–40 blocks wide, visible from far away.
- **Presentation tour** for the video: `/ne cinematic play presentation` flies the camera through every zone (2:46) with titles and narration, the full stage show, a hype-man on stage and dancing NPCs. Recording guide: [docs/CINEMATIC.md](minecraft/docs/CINEMATIC.md).

### 18:40 — Gentler descriptions in the site menu
- Three texts in the festival menu (NibiruUI) read as too harsh. Now:
  - **Silent Disco:** "Pune-ti castile si alege-ti canalul. Trei DJ, o singura petrecere."
  - **Giant Chess:** "Piese cat tine de mari. Fiecare mutare se face cu tot corpul."
  - **Roller Coaster:** "Loopinguri, viteza si cea mai buna priveliste peste plaja."
- The change is in ey's plugin (NibiruUI 0.2.1), made at the organizers' request; ey has been told.

### 18:31 — Lights face the crowd; the 'PLAJA, TE ROG!' text is gone
- **Lights and lasers were shining toward the back of the stage.** The game turns these models by 180°; the setting that corrects it is now on by default and on the server.
- The floating text **PLAJA, TE ROG!** above the stage was removed. A NIBIRU logo hung from the truss will take its place.
- Everything from the entry above (skins, logos, Hype Play, no diacritics) is now on the server.

### 18:23 — Real-looking NPCs, brands with logos, Hype Play with games inside, no diacritics 🎮
- **Speech bubbles fixed:** one bubble per NPC (the new line replaces the old one), short lines over 2–3 rows, and bubbles of NPCs that stand close together no longer overlap.
- **All NPCs have human skins:** 25 original skins for 51 characters (staff, waiters, bartender, security, DJ, artists, families, teens; promoters in t-shirts in their brand's colours). Preview: [docs/img/npc/cast.png](minecraft/docs/img/npc/cast.png).
- **Brands:**
  - an original logo for each of the 5 fictional brands;
  - animated screens that can be seen from both sides (logo, the game, "play for points", BRAVO! on a win);
  - each brand has its own booth model. Preview: [docs/img/brand-loops.png](minecraft/docs/img/brand-loops.png).
- **Hype Play has games inside, like at a real festival:**
  - arcade (reflex, memory, high score), a claw machine, table football for 2, a dance pad on the beat, a photo booth, VR seats, a console corner, basketball and a prize counter;
  - points with daily limits and a daily top 3. Layout: [docs/HYPE-PLAY.md](minecraft/docs/HYPE-PLAY.md).
- **No more diacritics** in the texts players see in our plugin. The strings with diacritics from ey's plugins are listed for ey in [docs/EY-DIACRITICS.md](minecraft/docs/EY-DIACRITICS.md).
### 18:14 — The big main stage: more screens, more lights, Front of House, crew corridor and runway 🎪
- **The stage is about 1.5× bigger:** 149 blocks wide and 44 high, with 4 towers of stacked LED screens, NIBIRU portals in the middle, speaker hangs and 3 layers of depth. Preview: [front](minecraft/docs/img/stage/front.png), [from above](minecraft/docs/img/stage/top.png).
- **Many more screens**, with our own animations (palms and sunset, a planet, an equaliser, stars). Two big side screens show the artist, the track and the BPM.
- **Lights up top and down low:** 132 fixtures on the truss, the towers, under the deck and along the runway, all usable from shows (	owers, underpass, 
unway-sparks...). New demo: `/ne show play main-stage-demo`.
- **Front of House** in the crowd, 50 blocks from the stage:
  - the lighting console opens the operator panel;
  - the mixer shows what is playing, with PLAY / LOOP / STOP / BLACKOUT buttons.
- **Crew corridor** from FOH to the stage, with gates that open only for the team, plus the **security pit** in front of the stage. Anyone not on the team who walks in is gently pushed back out.
- **The runway** goes from the stage into the crowd, 23 blocks, and ends in a small B-stage. Its LED edges light up in time with the music.
- Permissions: `nibiru.events.crew` and `nibiru.events.operator`. Everything is explained in [docs/FOH-CORRIDOR-RUNWAY.md](minecraft/docs/FOH-CORRIDOR-RUNWAY.md).
- **Safety:** before building, the world is put back exactly as it was (from the old copy), and the whole new area is saved first. `/ne stage restore` takes everything back.
### 18:03 — Points in the top-right corner show their digits again 🪙
- The points showed up as empty squares next to the coin. The digits were drawn in the corner's special font, which only has the coin. Now they're written in the normal Minecraft font.
- The glow shader loaded with no errors in the client at the first join after the deploy.

### 17:42 — Fire and CO2 look different now; the glow shader is in the server pack ✨
- **Why the new fire couldn't be seen:** the new texture was in the pack, but each flame was drawn from up to 24 small stacked pieces, so the animation got lost. Now each flame is **3 large pieces** that stay upright from every side. You can see the tongues and the white-hot core.
- **CO2:** bigger, denser clouds made from our textures, with far fewer vanilla particles (those hid the clouds).
- **The glow shader is in the server pack** (26.4 and 26.3). Only our effects shimmer and glow; everything else in the game looks as before.
  - Before it went in, we compiled it on a real graphics card in every mode the game uses: no errors.
  - If anyone's screen turns pink or black, tell the team right away.
- Fixed a few missing line breaks in the shader that would have broken it.
### 17:23 — More natural fire, CO2 and smoke on the server; a glow shader to test 🔥
- **New flame textures**, 4× sharper (64 px) and moving like real fire: tongues that curl and flicker, with a **white-hot core** that stays white whatever the flame colour (blue, purple, pink...). CO2 and smoke are now churning clouds lit from above. Preview: [docs/img/fx/natural.png](minecraft/docs/img/fx/natural.png).
- All the art is our own, generated from scratch. We can't use the textures from the StageExperience mod: they belong to its author.
- **Glow shader (experimental):** makes only our effects shimmer and glow, without touching anything else in the game.
  - It is not in the server pack yet: one shader error would break the texture pack for everyone.
  - It needs a test in the game first. How to test it: [docs/STAGE-FX.md](minecraft/docs/STAGE-FX.md#natural-fx-textures-and-the-glow-shader).
- The stage models now appear by themselves after a restart.
### 17:12 — Everything is live on the server: new stage, big effects, living zones, points 🚀
- **The new Arena A stage is built in the world:**
  - deck with an LED edge, truss arch, animated LED wall, side screens, speakers and a DJ booth;
  - the old blocks are saved, and /ne stage restore puts them back.
- **The new effects are on**, with all the new textures in the server pack: flames, lasers, CO2, confetti, streamers, haze, water and sparks. Try /ne show play mega-demo or /ne console.
- **Living zones, LED screens, brand stands with games, NIBIRU points** and the points counter are all live.
  - **Rejoin the server** to download the new texture pack. Without it, the effects and the stage look wrong.
- A full server backup was taken first (see [docs/SERVER.md](minecraft/docs/SERVER.md)).
### 17:02 — Much bigger stage effects: real flames, layered lasers, CO2, confetti, streamers, haze, water, sparks 🔥
- **The effects now look like a real festival stage**, inspired by what stage-effect mods do, but built for normal Minecraft (no mods needed):
  - **Flames:** tall animated columns in 6 colours (orange, blue, green, purple, pink, white-hot) that flicker and end in a smoke puff.
  - **Lasers:** a bright core plus a soft glow. New looks: fan, tunnel, a low "liquid sky" layer over the crowd, scan and strobe.
  - **Moving heads:** soft light cones with gobo patterns.
  - **CO2:** dense white jets that billow out, with cold fog rolling on the floor.
  - **Fireworks:** ring, heart and NIBIRU-pink bursts.
- **5 new effects:**
  - **confetti** (coloured paper that flutters down);
  - **streamers** (long ribbons);
  - **haze and ground fog**;
  - **water jets**;
  - **cold-spark fountains**.
- **Easier to run live:**
  - /ne console is a button panel for the operator: fire flames, confetti, CO2, blackout...
  - **presets** (/ne preset <name>) and looping shows.
- **New 60-second demo show** with everything synced to 128 BPM: /ne show play mega-demo.
- **Performance cap:** at most 150 effect pieces per burst and 600 at once, so the server stays smooth.
- Details: [docs/STAGE-FX.md](minecraft/docs/STAGE-FX.md). Still to check in-game: how it looks on players' screens and performance with a full crowd.

### 16:52 — NIBIRU points on screen and a personal link to the website 🪙
- **Points counter at the top right:** a gold coin with your points, always visible, updated live. Players can hide it with `/ne hud off`.
- **`/ne site`** gives every player a link in their own chat that opens the NIBIRU website already signed in to *their* Minecraft account. Rewards there: ticket discount codes and free tickets.
  - Nobody else can get into your account. The link is only in your chat, works only once, expires in 10 minutes, and a new link cancels the old one.
  - The server never stores the link itself, only an unreadable fingerprint of it.
- **Ready for the website:** a small private API lets the website check a link, read your points and spend them on a reward, never twice for the same order. It is off until the website exists. Details: [docs/POINTS.md](minecraft/docs/POINTS.md).

### 16:50 — The site comes alive: characters in every zone, LED screens, brand stands with games 🎭
- **Every zone has something going on** ([docs/ZONE-LIFE.md](minecraft/docs/ZONE-LIFE.md)):
  - when you arrive, a short intro flies the camera around the place and tells you what happens there (SHIFT skips it);
  - then characters keep the place alive: a comedian tells jokes at the stand-up corner, the grill man shouts at Food Corner, fans jump at the Arena, and more;
  - right-click a character to talk to it.
- **LED screens** ([docs/SCREENS.md](minecraft/docs/SCREENS.md)) at the entrance, the Arena and every brand stand: welcome texts, what's next on stage, the clock, brand ads. Shows can flash them in sync with the music.
- **5 brand corners with games** ([docs/ACTIVATIONS.md](minecraft/docs/ACTIVATIONS.md)), with parody brands, because we can't use the real names:
  - **Bulbuc Cola**: shake the bottle;
  - **Banca Transilvampira**: crack the safe;
  - **eMagie**: catch the flash deals;
  - **Lădița**: remember the shopping list;
  - **OPA!**: lightning selfie.
  - Each game gives points, with a daily limit.
- **To check in-game:** the positions of the brand corners, the stand-up corner and the screens are estimates. Move them with `/ne anchor set <id>`.

### 16:38 — New stage gear and a modern main stage, made with Codex (GPT-6.3-Astra) 🏗️
- **New style rules for textures:** [docs/TEXTURE-STYLE.md](minecraft/docs/TEXTURE-STYLE.md). They are built from the Blockbench and Faithful guides and the Minecraft look: 16 pixels per block, 3–5 shades per colour, light from above, no noise or gradients.
- **6 models for the stage gear** ([models/stagefx/](minecraft/models/stagefx/README.md)), each with its animations:
  - flame unit, CO2 jet, firework rack, laser box, moving head and blinder.
  - The gear now has a visible body on stage from the start, not only when it fires.
- **7 pieces for a modern main stage** ([models/stage/](minecraft/models/stage/README.md)): black deck with an LED edge, aluminium truss arch, animated LED wall, side screens, hanging speakers, subwoofers and a DJ booth.
- **The new stage goes on top of the old one; ey's generator is not changed** ([docs/STAGE-OVERLAY.md](minecraft/docs/STAGE-OVERLAY.md)):
  - `/ne stage build` saves the old stage blocks, clears them and puts up the new stage.
  - `/ne stage restore` brings the old stage back exactly.
- Not yet on the server: the models still have to be copied into BetterModel and the stage built in-game.

### 16:20 — The menus become a real full-screen UI, and five packs of 3D models arrive 🎡
- **New menus, built from zero:** full-screen pages with our own mouse pointer, glowing buttons, a night beach, a crowd and a
  turning Ferris wheel behind them. No Minecraft windows, no extra mod, and not based on MeridianUI.
- **Same content as before**, now easier: hover a show to see when and where, hover a pin on the map to read about the place,
  click to go. **Shift** goes back.
- Tested with real 26.4 and 26.3 game clients: every page, clicks, settings, teleports, wide and small windows.
- **3D models**, all in Minecraft's own pixel style: animated Ferris wheel, NEBUNIRU entrance gate, 16 plants, 18 pieces of
  furniture and the whack-a-mole machine *Dă-i la cap!*.
- **Not on the server yet:** it needs a restart, and people are testing shows on it right now.
- Previews: [`references/renders/ui-v2/`](minecraft/references/renders/ui-v2/) and [`models/`](minecraft/models/).

![Welcome page](minecraft/references/renders/ui-v2/welcome.png)

### 16:00 — The stage FX textures are in the server texture pack 🎨
- The server's texture pack now also has our effects: laser beams, light cones, light lenses, the CO2 cloud, the flame and smoke sprites, and the stage sounds. Players get the new pack the next time they join (or with `/nibiru pack send`).
- Before the change: a backup of the core and events settings. The server was restarted afterwards and started cleanly.
- All three plugins were rebuilt from the repo. The server already had the latest versions, so no plugin needed replacing.

### 15:49 — Stage FX and the events module are live on the server 🚀
- **NibiruEvents 0.2.0 is on blocky.** The server was restarted with two testers online and started cleanly: the core lists it as the module `events`, all 30 stage fixtures found their place on the main stage, and the demo shows loaded.
- A full backup of the world and plugins was taken right before.
- Try it in-game (op): `/ne fixture flames fire chase`, `/ne fixture heads sweep`, `/ne show play pyro-demo`, `/ne blackout`.
- Our textures (laser beams, light cones, CO2 cloud) were added to the server texture pack at 16:00.
- The server really runs **Paper 26.4** (checked in the log). The module is built for 26.3 and runs fine on 26.4.

### 15:30 — The events module is plugged into the core (NibiruCore 0.4.0) 🔌
- NibiruEvents now **registers itself as the `events` module** of ey's core. `/nibiru modules` lists it, and every `/ne` command also works as `/nibiru events …`.
- What it shares with the core:
  - **Stage points:** the core's teleport points (`/wp`). A builder can move a stage point with `/wp set events-stage_front`.
  - **Areas:** a show can play for everyone in the core's `arena`.
  - **Clock:** the rehearsal time shift applies to shows too.
  - **Statistics:** they go into the core's daily log.
  - **Shows seen per player:** ready for the passport in the menus.
  - **One texture pack:** sent by the core, so there is never a second pack.
- Without the core on the server, NibiruEvents works on its own exactly as before.
- Note: this module builds against Paper 26.3; the server runs 26.4 (confirmed at the 15:49 deploy), where it works too.
- 23 automatic tests pass. **Not yet tested on the server.** Details: [EVENTS-MODULE.md](minecraft/docs/EVENTS-MODULE.md#with-nibirucore-the-events-module).
### 15:22 — Stage FX on the music: flames, fireworks, CO2, lasers, lights (written, not deployed yet) 🔥🎆
- The main stage now has a festival rig on the stage itself. It is controlled from shows, on the beat of the music:
  - **6 flame jets** on the stage front. They light up the stage around them for real.
  - **4 CO2 jets.** A white column that hisses and leaves a cold fog.
  - **5 firework racks** behind the stage, with 9 shell types: peony, chrysanthemum, willow, palm, ring, crossette, strobe, crackle, salute. They **burst exactly on the beat**: the launch starts early by the flight time.
  - **5 lasers.** Single beams or fans of 12, sweeping the crowd on the rhythm and stopping on walls.
  - **8 moving heads + 2 blinders.** Coloured light cones that move and strobe. **The floor really lights up** where they land.
- **Shows are written on the music**, like in a DAW: "at bar 2 of the drop, beat 1" instead of seconds. The same patterns as a lighting desk: chase, bounce, alternate, inside-out...
- For realism:
  - our own textures in the resource pack, animated by the player's game;
  - beams that look like they glow;
  - real light only for the audience;
  - sound that travels at the speed of sound (the back of the crowd hears the boom later).
- **BetterModel** is wired in for the bodies of the gear (moving heads, flame units), animated from Blockbench. **ItemsAdder** can now deliver our textures and sounds in its single server pack.
- A **1-minute demo show** with a metronome: `/ne show play pyro-demo`.
- The module now builds against **Paper 26.3** (switched back from 26.4 for ItemsAdder). The stage anchors moved to the stage's new spot in **Arena A**.
- The textures and sounds are placeholders, and the demo track is a stand-in for the real one. **Not yet tested on the server.**
- Docs: [STAGE-FX.md](minecraft/docs/STAGE-FX.md), [MUSIC-SYNC.md](minecraft/docs/MUSIC-SYNC.md).

### 15:15 — The menus are live on the server 🎉
- Join and you get the **welcome window**; `/menu` or **G** opens the main menu. Say **yes** to the texture pack for the full look (without it, the menus are plain text).
- Core 0.4.0 went live too, with all 12 teleports moved over. Full backup taken first.
- Checked on the server: all 248 screens build, every teleport lands safely, and the textures download.

### 15:10 — NEBUNIRU gets its own menus: welcome window, live map, programme, passport 🪐
- **First join:** a "Welcome to NEBUNIRU WORLD" window with the planet mascot, and buttons for the tour, the programme, the map and the passport.
- **Main menu** (`/menu`, or the **G** key):
  - **Programme:** what is live, what is next, "take me there", and a reminder 10 minutes before a show.
  - **Map:** our site map with your face on it and a dot for each area. Click a place to go there.
  - **Passport:** 12 stamps, collected by walking around the festival.
  - **Guided tour** (7 stops), games, food with a "What do I eat today?" roulette, settings, help.
- **Event bar** at the top of the screen: what is on now, or the countdown to the next show.
- **For organizers:** a hidden **Backstage** menu to start, stop or shift a show and to announce to everyone.
- Everything is in **Romanian and English** and works on 26.4 without mods.
- **The line-up is a caricature**, like the logos: *Wiz Cafealifa* (yoga after the third coffee), *Playboi Cărți* (giant chess), *Tigaia* (rap off the grill), *Don Tolănit* (sunset in the Ferris wheel), *Lil Auzi?* (silent disco), *A$AP Imediat*, headliner **50 de Bani**, and the after-party with *Bad Bunica*. All names are invented. **Times and stages are placeholders** until the team picks them.
- Tested on a copy of our world: all 248 screens build and all 20 teleports land safely.
- Previews: [`references/renders/ui-v1/`](minecraft/references/renders/ui-v1/). Plugin: [`plugins/nibiru-ui/`](minecraft/plugins/nibiru-ui/).

![Main menu](minecraft/references/renders/ui-v1/hub.en.png)

### 14:40 — BetterModel installed: animated 3D models on 26.4 🧊
- **BetterModel 3.9.0** compiled from source (commit `2f3a960`) and running on the server: Blockbench models (`.bbmodel`) with animations, shown through item displays, with no client mods.
- Two small local fixes so it runs on 26.4 (kept in [`patches/`](minecraft/patches/)): we skip the modules for old versions (1.21.4–1.21.8), and the command system uses the classic registration (the library's new Brigadier mode doesn't know 26.4 yet).
- It generates its own resource pack (`build.zip`). Next step: host the pack, then make our own models (food stalls, the mascot, Ferris wheel gondolas).

### 14:00 — Parody logos in-game, new attractions instead of parkour/spleef 🍉
- At the team's request, the real names no longer appear in-game. Instead there are **caricatures of the logos**:
  - **NEBUNIRU** ("nebun" = crazy): a 199 × 46 block billboard on the north meadow. It has the wide geometric wordmark with bouncing letters, a dripping "U" (melting in the heat), and a **planet mascot in sunglasses** with a huge grin. Under it: *"cel mai nebun loc de pe litoral"*.
  - **PLAJĂ, TE ROG!**: the festival's green triangle turned into a **watermelon slice** (rind, red flesh, seeds), with white letters and a navy shadow like the original. It stands 62 blocks tall on stilts on the beach.
  - Entrance arches: "NEBUNIRU / ORAȘUL FESTIVAL"; the arena reads "PLAJĂ, TE ROG!".
- **Hype Play:** parkour and spleef removed. In their place:
  - **Silent Disco**: a round light-up dance floor of colored glass over froglights, a DJ booth, speakers, and a headphone stand.
  - **Selfie wall** with the mascot.
- The logos are drawn as images (1 pixel = 1 block) → [`references/renders/site-v1.1/`](minecraft/references/renders/site-v1.1/). Generator: [`tools/make_murals.py`](minecraft/tools/make_murals.py).
- **Core API v1** (the base for minigame modules: zones, points, brands, telemetry, resource pack) is ready for review in PR #1.

### 13:45 — NibiruCore becomes the "core" every feature plugs into 🧩
- **Why:** shows, minigames and food will be separate **modules** (the first is NibiruEvents, by Askarion). They all need the same basics, so these now live once, in NibiruCore, for every module to use.
- **What modules get:**
  - **Places:** named points (the `/wp` teleports) and **zones**, the festival areas as boxes on the map. The core knows who is in which zone and tells modules when someone walks in or out.
  - **Brands:** each brand's name, colour and logo, shared by everyone.
  - **Statistics:** a log of what happens (joins, zone visits, show starts) into one file per day, for the organizers.
  - **Player progress:** saved per player, for example shows seen or food tokens.
  - **One resource pack** for the whole server. Modules add their own textures and sounds to it. If ItemsAdder (or BetterModel) takes over textures later, the core can hand the pack over to it with one setting.
  - **Commands:** modules add their own under `/nibiru` (for example `/nibiru events …`).
  - **Show rules:** effects only reach the players they are meant for (for example, everyone in the arena), never the whole server. Shows run on the real clock, so a slow server never makes them drift.
- **For builders, nothing changes:** `/spawn`, `/wp`, `/fs`, `/nv`, `/bp` and `/nibiru gen` work as before. The 12 zone teleports (arena, foodcourt, lunapark…) move over automatically on the next restart.
- **New for admins:** `/nibiru zone define <name>` turns a WorldEdit selection into a zone. `/nibiru modules` shows which modules are running.
- How to write a module: [`docs/CORE-API.md`](minecraft/docs/CORE-API.md). It is built and tested (54 automatic tests) but **not on the server yet**: it goes live with the next deploy.

### 13:40 — ItemsAdder tested: it doesn't run on 26.4 yet; the server stays on 26.4 ⚙️
- Goal: real custom textures and models (custom blocks, furniture, food items, logo murals).
- Tried **ItemsAdder** (the Garden build, then **5.0.0-beta-9** + its new dependency **NativePackets**): both stop at startup on Paper 26.4, because their internal tables stop at 26.3.
- For a few minutes the server was moved to 26.3/26.2 to test; at the team's request it was **put back on Paper 26.4** with the original world restored from backup. **The site is intact**: 7/7 block checks and the props are present.
- The plan for textures: **BetterModel** (compiled from source, it has 26.4 support) for animated models + our own resource pack, until ItemsAdder catches up.

### 12:35 — The whole festival site is built: food court, minigame area, lunapark, planets, arena 🗺️
- **New generator:** `/nibiru gen site paste` builds the entire Nibiru site from the **official 2026 map**, 1 block ≈ 1 m. It covers **764 × 516 blocks** with **1.75 million blocks placed in 8 s**. It replaces stage v1, which now sits inside Arena A.
- **Food court (Food Corner, stands 1–48):**
  - 23 stalls on the north street, 2 curved rows of stalls around the central park, and 13 stalls along the east promenade.
  - Every stall has a counter, a kitchen with smoker and campfire, a striped awning, and a lit name sign (SHAORMA, LANGOȘI, KURTOS, MICI…).
  - Picnic tables, parasols and string lights.
- **Berăria (zona C):** a reed-roofed beer hall with a bar, a big garden of picnic tables with parasols, and warm string lights.
- **Minigame area, Hype Play (zona E):** playable arenas:
  - spleef (snow floor over a pit)
  - giant chess with all pieces
  - hedge maze (with a guaranteed path)
  - rainbow parkour
  - trampolines
  - skate bowl
  - arcade dome
  - the 2-storey HYPE PLAY hall
- **Lunapark (zona F):** a 40 m Ferris wheel with 20 gondolas, a roller coaster, a drop tower, a carousel, a chair swing ride and bumper cars.
- **Sports:** a basketball court, 2 padel courts with glass walls, the roller rink (Q), and 2 ziplines (J).
- **Planets Museum (G):** 10 giant planets (including Saturn with its ring) and the striped big top.
- **Landmarks:**
  - the NIBIRU / FESTIVAL CITY entrance arches and the 13 m astronaut holding the pink planet
  - giant NIBIRU letters
  - the Space Theatre dome, the amphitheatre (The Fool) and the Central Stage (B), turned to match the map
  - the beach with dunes and the sea, plus the rusty shipwreck offshore
- **Arena A:** the Beach, Please! stage on a sand-coloured plaza with the pink swirl logo, palm roundels and VIP decks.
- **Professional style rules** in [`docs/STYLE.md`](minecraft/docs/STYLE.md), researched from professional build teams' guides:
  - textures in gradients and clusters, not random speckle
  - worn path centres, kerbs, and coarse-dirt edges where lawn meets path
  - the shoreline steps through dry sand, wet sand, shallows and deep water
  - building facades have 3 depth planes
  - lamps no more than 13–18 m apart
  - custom palms and trees, not saplings
- **"Models":** about 1,300 display entities, with no resource pack needed, so 26.3 and 26.4 clients both see them:
  - glowing zone signs
  - stall menus
  - string-light bulbs
  - the zipline cables
- **Teleports:** `/wp arena`, `/wp foodcourt`, `/wp crescent`, `/wp beergarden`, `/wp lunapark`, `/wp hypeplay`, `/wp planets`, `/wp sports`, `/wp centralstage`, `/wp spacetheatre`, `/wp entrance`, `/wp beach`.
- A full world backup was taken before the build. Previews (rendered from the real block textures):

![Site from above](minecraft/references/renders/site-v1/site-top.jpg)

| | |
|---|---|
| ![Hype Play](minecraft/references/renders/site-v1/zone-hypeplay.jpg) | ![Food court](minecraft/references/renders/site-v1/zone-foodcourt-crescent.jpg) |
| ![Lunapark + Berăria](minecraft/references/renders/site-v1/zone-beergarden-lunapark.jpg) | ![Arena A](minecraft/references/renders/site-v1/zone-arena.jpg) |

More views: [planets](minecraft/references/renders/site-v1/zone-planets.jpg) · [sports + zipline](minecraft/references/renders/site-v1/zone-sports-zipline.jpg) · [Central Stage + beach](minecraft/references/renders/site-v1/zone-central-stage-beach.jpg) · [domes, amphitheatre, wreck](minecraft/references/renders/site-v1/zone-domes-amphi-wreck.jpg) · [entrance + astronaut](minecraft/references/renders/site-v1/zone-entrance-astronaut.jpg) · [whole site, 3/4 view](minecraft/references/renders/site-v1/site-oblique.jpg)

### 12:29 — Decision: modular core with an API 🧩
- NibiruCore becomes **the** core and exposes an API. Features such as events, minigames and food plug in as **modules** through that API, which keeps the project flexible.
- NibiruEvents is the first module. It runs on its own until the API ships, then connects to it.
- What the events module needs from the core API (zones, points/anchors, brands, telemetry, resource pack, commands): [docs/CORE-API-NEEDS.md](minecraft/docs/CORE-API-NEEDS.md).

### 12:25 — Events module: NibiruEvents 0.1.0 written (not deployed yet) 🎆
- New plugin [`plugins/nibiru-events/`](minecraft/plugins/nibiru-events/). It turns NIBIRU into an **event platform**: brand campaigns, plus artist announcements and concerts in the style of Fortnite and Roblox. It runs alongside NibiruCore, which stays the build-tools plugin, and uses its own command, `/ne`.
- **Events:** a schedule with countdown boss bar, a show that starts on the exact second, attendance tracking, and repeated runs for different audiences.
- **Show engine:** shows are written in YAML with timestamps from the track, such as `0:35`: "flash + pyro + fireworks". Shows stay in sync even when the server lags.
- **Stage FX:** flame jets, smoke columns, spark fountains, confetti, fireworks, sweeping lasers and a full-screen flash. Only the audience sees them.
- **Brands:** campaigns with goals (visit the brand zone, attend the show, collect items) and rewards (cosmetics, messages). Every visit and every attendance is measured for brand reports.
- **Resource pack** in [`resourcepack/`](minecraft/resourcepack/): animated flame and smoke textures, the flash font, a brand logo font, show sounds and a demo cosmetic. All placeholders for now.
- Demo shows: a 90-second **artist reveal** and a 3-minute **concert** with scene transitions. The pyro and laser positions are set on the generated main stage.
- Builds against Paper 26.4. 10 unit tests pass. **Not yet tested on the server.** Docs: [docs/EVENTS-MODULE.md](minecraft/docs/EVENTS-MODULE.md).

### 11:30 — Beach, Please! main stage, first version, built on the server 🏗️
- A generator in NibiruCore (`/nibiru gen mainstage`) builds the stage from the measurements in the render: **191 × 229 × 30 blocks, 76,806 blocks placed in 1.4 seconds**.
- Includes: the green-and-black stage with stepped truss towers (peaks at 28 m), 4 screens, speakers, a catwalk + B-stage, the FOH tower, 5 delay towers, barriers, the lawn with the roundel and paths, the VIP side decks, the service yard with tents.
- Placement: the front of the stage at **0 80 120**, facing spawn (spawn is in the middle of the audience).
- It's also saved as a schematic (`nibiru-mainstage.schem`), so anyone can move it with WorldEdit; the area was backed up before placement.
- Previews: [front](minecraft/references/renders/mainstage-v1-front.png) · [from above](minecraft/references/renders/mainstage-v1-top.png)

![Main stage v1 — front view](minecraft/references/renders/mainstage-v1-front.png)

### 11:25 — FastAsyncWorldEdit back on 26.4
- The team replaced WorldEdit with FastAsyncWorldEdit, but the uploaded version didn't support 26.4 and the server crashed on restart.
- Fix: installed the FAWE build with 26.4 support (from the official update still in review). The server is back up, FAWE works.
- Two players were added to the whitelist.

### 11:05 — Render described: the main stage has dimensions 📐
- Astra 6.3 watched the video and wrote the builder's reference → [`references/nibiru-render/DESCRIPTION.md`](minecraft/references/nibiru-render/DESCRIPTION.md).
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
- Downloaded the Nibiru promo render from Facebook (46 s, 1080p) → `references/nibiru-render/render.mp4` (third-party video, removed from the repo on 2026-12-13).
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
- Source: [`plugins/nibiru-core/`](minecraft/plugins/nibiru-core/).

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

Plan by phase: [`docs/ROADMAP.md`](minecraft/docs/ROADMAP.md) · Technical server state: [`docs/SERVER.md`](minecraft/docs/SERVER.md)
