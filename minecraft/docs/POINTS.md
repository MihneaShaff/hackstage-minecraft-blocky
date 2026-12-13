# NIBIRU points

Players earn points at the brand activations ([ACTIVATIONS.md](ACTIVATIONS.md)), see them in the **top-right corner of the screen**, and spend them on the **NIBIRU website** for ticket discount codes or free tickets. Each Minecraft account gets a personal one-time link to the website, so nobody else can get into it.

Code: `ro.nibiru.events.points` (`PointsService`, `PointsLedger`, `PointsHud`, `LinkTokens`, `PointsApi`). Settings live in the `points:` section of `activations.yml`.

## For players

| Command | What it does |
|---|---|
| `/ne puncte` | Your balance and today's points (out of the daily cap) |
| `/ne puncte top` | Top 10 |
| `/ne site` (or `/ne cont`) | Your personal link to the website, in your chat only |
| `/ne hud on\|off` | Show or hide the points counter |

## The counter (top right)

A small gold coin, the balance and the word "puncte", near the top right of the screen. It updates the moment points change.

- Vanilla Minecraft has no HUD slot in the corner. The counter is a personal **boss bar** whose text our resource pack pushes to the right (font `nibiru:hud`, space glyphs).
- The pack also makes the **WHITE** boss bar invisible, which is why only the counter uses WHITE. Our other bars (event countdowns, NibiruUI) are PINK and still show normally.
- `hud.shift` (default 160 GUI pixels) sets how far right it goes. It is always at the top, but how close it gets to the edge depends on the window size and the GUI scale. 160 puts it in the right third on common setups.
- Without the resource pack (it failed or was declined), the counter shows centred at the top as `★ 125 puncte`, with a thin white bar.
- The counter takes the first boss bar row, so other boss bars show one row lower.

> **The website exists now:** the prize wheel ([PRIZE-WHEEL.md](PRIZE-WHEEL.md)) runs inside NibiruEvents at the address configured by the operator. `/ne site` links go there (`wheel.yml` `site.public-url` replaces `website-url`), and it spends points directly, without the server-to-server API below.

## The personal website link

`/ne site` sends the player a clickable **[Deschide contul meu NIBIRU]**. The link opens the website already signed in to *that* Minecraft account.

How it keeps the account safe:
- **Only the account owner gets it.** The link appears only in that player's chat, after they type the command while logged in to their Minecraft account.
- **It is a random 256-bit key**, so it can't be guessed. The server stores only its SHA-256 hash (`link-tokens.yml`), so even a copy of the server files can't be used to sign in.
- **It works once.** As soon as the website uses it, it is gone.
- **It expires** after `link-minutes` (10).
- **Only the newest link is valid.** Asking for a new one cancels the old one, and players can ask at most once every `link-cooldown-seconds` (30).
- **It stays out of logs.** The key is in the URL fragment (`https://…/cont#t=<key>`), which browsers don't send to web servers, proxies or `Referer` headers. The website's page reads it in JavaScript and sends it to its own backend.
- **The website checks every key with the server** before signing anyone in (API below). A made-up or reused key gets `404`.

Players are told in chat: "don't give the link to anyone; whoever has it gets into your account".

## Rules

- `daily-cap` (300) points per player per day, across activations, Brand Quest, sports, first tastes and other earned rewards. Above it, players can keep playing for fun.
- Each activation also has its own `cooldown` and `daily-limit`.
- Admins can correct balances (`/ne puncte give <player> <±points>`). Corrections ignore the cap and are written to the ledger.
- The website can only **spend** points, and only with a unique order id (no double spending). It can never add points.

## Settings (`activations.yml`)

```yaml
points:
  unit: "puncte"
  daily-cap: 300
  website-url: "https://nibiru.example/cont"   # placeholder until the website exists
  link-minutes: 10
  link-cooldown-seconds: 30
  hud:
    enabled: true
    shift: 160
  api:
    enabled: false
    bind: "0.0.0.0"
    port: 8765
```

## Website API (server to server)

The website's **backend** calls the Minecraft server. Never call it from the browser: the secret would leak.

- **Turning it on:**
  1. Set `points.api.enabled: true` and pick a `port`. On Pterodactyl, the server needs an extra port allocation.
  2. Run `/ne reload`.
  3. The first start writes a random secret to `plugins/NibiruEvents/data/points/api-secret.txt`. Give it to the website team privately; it never goes in the repo.
- **Every call** (except health) sends `Authorization: Bearer <secret>`. Ten wrong secrets from one address lock that address out for 10 minutes.
- **HTTPS:** run it behind HTTPS (a reverse proxy) or on a private network between the website and the server.

| Call | Body | Answer |
|---|---|---|
| `GET /v1/health` | – | `{"ok":true}` |
| `POST /v1/link/redeem` | `{"token":"<key from #t=>"}` | `200 {"player":"<uuid>","name":"DemoPlayer","balance":125,"lifetime":340,"unit":"puncte"}` or `404 invalid_or_expired`. The key is used up. |
| `GET /v1/players/<uuid>` | – | `200` same account object, or `404 unknown_player` |
| `POST /v1/players/<uuid>/spend` | `{"amount":100,"order":"WEB-000123","reason":"Reducere 20% bilet"}` | `200 {"status":"ok","balance":25}` · `200 already_done` (same order again, nothing spent) · `409 not_enough` · `404 unknown_player` · `400 bad_request` |

### Website flow

1. The player types `/ne site` in-game and clicks the link: `https://<site>/cont#t=<key>`.
2. The website page takes `t` from the fragment, removes it from the address bar (`history.replaceState`), and posts it to the website backend.
3. The backend calls `POST /v1/link/redeem`, gets the player's UUID, and creates its own login session for that UUID (an HttpOnly, Secure cookie). The UUID is the account id on the website.
4. The website shows the balance (`GET /v1/players/<uuid>`) and the rewards. When the player redeems one, the backend calls `/spend` with its own order id, and issues the discount code or ticket only after `status: ok`.
5. To sign in again later (new device, expired session), the player types `/ne site` again.

Still to decide with the team: the exchange rates (points per discount or ticket), and GDPR (what the website stores and for how long).

## Files (`plugins/NibiruEvents/data/points/`)

| File | Content |
|---|---|
| `balances.yml` | Per player (UUID): `name`, `balance`, `lifetime`, `day`, `today`. Saved every 5 minutes and on shutdown. |
| `ledger.jsonl` | **Append-only**, one line per change: `{"ts","player","name","delta","balance","source","reason"}`. Spends have `source: site:<order>`. The source of truth for audits. |
| `link-tokens.yml` | Live website links: **hash** of the key → player, name, issued, expires. |
| `orders.yml` | Website orders already paid with points (order → player:points). Keeps spends from happening twice. Don't delete it. |
| `api-secret.txt` | The API secret. Private: don't commit it or post it. |
| `export-YYYYMMDD-HHmm.csv` | `/ne puncte export`: `uuid,name,balance,lifetime` |

## Analytics

| `event` | When |
|---|---|
| `puncte.castig` | Points earned (`sursa`, `cerut`, `primit`) |
| `puncte.link_site` | A player asked for their website link |
| `puncte.cont_legat` | The website used a link (a player signed in) |
| `puncte.cheltuit` | Points spent on the website (`puncte`) |
