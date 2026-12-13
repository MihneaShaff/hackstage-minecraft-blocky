# Roata norocului (prize wheel website)

Players spend the points they earn in NEBUNIRU on a prize wheel website and win festival rewards: free tickets, ticket discounts, free entry to after parties, a VIP day, merch, or points back in the game.

- **Local example.** Use `http://localhost:7010/` on the same machine. For a live installation set `site.public-url` in the server copy of `wheel.yml` to an HTTPS address reachable by players. Keep deployment-specific values outside Git.
- **Frontend:** `web/` in the repo. It was made with Codex and reviewed by Claude. Static files only, with no build step and no external requests.
- **Backend:** `ro.nibiru.events.web` in NibiruEvents (`WheelSite`, `Wheel`). It serves the `web/` files from the jar and the API below on its own port. The prize is drawn on the server, never in the browser.

## How a player uses it
1. Play on NEBUNIRU and earn points at the brand activations, Brand Quest, sports, trampolines, chess, maze and the Beraria ([POINTS.md](POINTS.md)).
2. Type `/ne site` in chat and click the personal link. It opens `https://wheel.example.org/#t=<key>`, already signed in.
3. Spin: each spin costs **50 points**, at most **5 spins a day**. The wheel lands on the prize the server drew. Voucher prizes show a code (`NBR-XXXX-XXXX`) to copy. The code also arrives in the game chat if the player is online.
4. "Premiile mele" lists every prize won, with its code.

The link is good for one use, expires after 10 minutes and works only for the newest link. The site then keeps an HttpOnly session cookie for 12 hours. To sign in again, type `/ne site` again.

## Prizes (`wheel.yml`)

| Prize | Chance | Daily stock (all players) |
|---|---:|---:|
| 4 bilete gratis pe Promenada NEBUNIRU | 1% | 2 |
| Bilet gratis la NEBUNIRU | 2% | 3 |
| 30% reducere la biletul NEBUNIRU | 6% | - |
| 20% reducere la biletele de concert | 10% | - |
| Intrare gratuita la un after party NEBUNIRU | 4% | 10 |
| O zi cu acces in zona VIP | 2% | 3 |
| 10% reducere la biletul NEBUNIRU | 20% | - (the fallback) |
| Tricou NEBUNIRU | 5% | 20 |
| 25 de puncte inapoi in joc | 25% | - |
| Mai incearca | 25% | - |

- A prize whose stock for the day is used up turns into the **fallback** (10% off). The odds shown on the site never change during the day.
- To change prizes, odds, the cost or the spins per day, edit `plugins/NibiruEvents/wheel.yml` and run `/ne reload`. The site sends the segments in the file's order, clockwise from the top pointer.
- Each segment has `id`, `short` (wheel label), `title`, `description`, `icon` (`ticket`, `ticket4`, `percent`, `vip`, `party`, `shirt`, `coin`, `retry`, `star`), `color`, `weight`, and `voucher: true` (gives a code), `points: N` (given back in the game) and/or `daily-stock: N`.
- **Demo:** the codes are not valid at the NIBIRU box office yet. The partners have to agree to the real prizes and odds first, and the site footer says so.

## API (same origin, JSON)

| Call | Answer |
|---|---|
| `GET /api/wheel` | Cost, spins a day, unit, segments (`id`, `title`, `short`, `description`, `color`, `icon`, `chance` %) |
| `POST /api/login` `{"token"}` | Redeems the `/ne site` key, sets the `nbr_session` cookie: `{name, balance, unit, cost, spinsToday, dailySpins}`, or `404 invalid_or_expired` |
| `GET /api/me` | The same account object, or `401` |
| `POST /api/spin` `{}` | `{segment, prize: {id, title, description, code}, balance, spinsToday}` · `409 not_enough` · `429 daily_limit` · `401` |
| `GET /api/wins` | `{wins: [{at, id, title, code}]}`, newest first |
| `POST /api/logout` | `204` |

How it stays safe:
- **Every POST must be JSON.** The session cookie is `HttpOnly; SameSite=Strict`, so other sites can't spin for a player.
- **Failed logins are limited.** Ten failed logins from one address lock that address for 10 minutes.
- **No double spending.** The points are spent with `PointsService.spend` on the main thread, with a unique order (`WHEEL-…`), so a spin never charges twice.
- **Static files** are only the whitelisted types from the jar, with a strict Content-Security-Policy (`script-src 'self'`, no frames).
- **HTTPS.** Set an HTTPS public URL when serving players. The plugin then marks its session cookie as `Secure`.

## Files (`plugins/NibiruEvents/data/wheel/`)

| File | Content |
|---|---|
| `state.yml` | Today's spins per player and prizes given per id (stock) |
| `wins.jsonl` | Append-only: `{at, id, title, code, player, name, order}` per spin. The source for the box office to check codes |

Points spent and given back also go to `data/points/ledger.jsonl` (`site:WHEEL-…`, `roata:<id>`).

## Settings (`wheel.yml`, `site:`)

| Key | Default | Meaning |
|---|---|---|
| `enabled` | true | Start the site |
| `bind`, `port` | 0.0.0.0, 7010 | Where it listens. On Pterodactyl the port must be an allocation of the server. |
| `public-url` | `http://localhost:7010/` | The address `/ne site` links go to. It replaces `points.website-url`. |
| `session-hours` | 12 | How long a sign-in lasts |

## Preview without the game
Open `web/index.html?demo` through any static server (or `http://localhost:7010/?demo`). Demo mode uses a fake API in the browser with the same prizes. See `web/README.md`.
