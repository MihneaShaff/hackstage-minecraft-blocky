# NIBIRU points

Players earn points at the brand activations ([ACTIVATIONS.md](ACTIVATIONS.md)). Later a website will turn them into **ticket discount codes or free tickets**. This page is the contract between the server and that website.

Code: `ro.nibiru.events.points` (`PointsService`, `PointsLedger`) · Settings: the `points:` section of `activations.yml`.

## For players

| Command | What it does |
|---|---|
| `/ne puncte` | Your balance and today's points (out of the daily cap) |
| `/ne puncte top` | Top 10 |
| `/ne cont` | A one-time code (8 characters, valid 10 minutes) to link your Minecraft account on the website |

## Rules

- `daily-cap` (300) points per player per day, from all activations together. Above it, players can keep playing for fun.
- Each activation also has its own `cooldown` and `daily-limit`.
- Admins can correct balances (`/ne puncte give <player> <±points>`); corrections ignore the cap and are written to the ledger.

## Files (`plugins/NibiruEvents/data/points/`)

| File | Content |
|---|---|
| `balances.yml` | Per player (UUID): `name`, `balance`, `lifetime`, `day`, `today`. Saved every 5 minutes and on shutdown. |
| `ledger.jsonl` | **Append-only**, one line per change: `{"ts","player","name","delta","balance","source","reason"}`. The source of truth for audits. |
| `link-codes.yml` | Live link codes: `code → player, name, expires`. |
| `export-YYYYMMDD-HHmm.csv` | `/ne puncte export`: `uuid,name,balance,lifetime`. |

Ledger example:

```json
{"ts":"2027-07-17T18:04:11Z","player":"<uuid>","name":"DemoPlayer","delta":30,"balance":95,"source":"activare:bulbuc-shake","reason":"Agită sticla!"}
```

## Planned: the website (not built yet)

1. The player runs `/ne cont` in-game and types the code on the website. The website asks the server who that code belongs to, and the accounts are linked.
2. The website shows the balance and offers rewards (discount codes, free tickets). Redeeming spends points with a negative ledger entry (`source: site:<order>`).
3. The server stays the owner of the points. The website never writes balances directly; it asks the server to spend them.

What is still to decide with the team:
- how the website talks to the server: a small HTTP API in this module with a shared secret, or the NibiruCore web server (NibiruUI already serves files on port 7009);
- the exchange rates (points per discount);
- GDPR: what the website stores and for how long.

Until then, `link-codes.yml` and `ledger.jsonl` already hold everything the website will need.
