# NEBUNIRU Shop, IRL Rewards and /inventar

What points are for: merch to wear, and a wheel with discount codes for NEBUNIRU tickets. Plugin `plugins/nibiru-shop`, core module `shop`.
The building, the models and the merch art are described in [SHOP-BUILD.md](SHOP-BUILD.md), points in [POINTS.md](POINTS.md).

<p align="center"><img src="img/shop/wheel.png" width="860" alt="The IRL Rewards wheel in the shop"></p>

## For players

| Command | What |
|---|---|
| `/inventar` (`/inventory`) | codes, merch, gear and souvenirs; wear or take off merch; how to redeem a code |
| `/castiga` (`/puncte`) | every game that pays points: how much, paid rounds left today, who is there now; a click takes you there |
| `/magazin` | to the shop door |

In the shop:
1. **Racks** sell one collection each: hats, accessories, clothes, and the drop of the day. Click a rack, pick a piece, try it on or buy it. The reception sells everything.
2. **The drop of the day** is one model with 12 pieces for the whole server. Another one takes its place at midnight (Romania time).
3. **Trying on** is free and takes 30 seconds. You go to a fitting room, where a mirror shows you yourself. Everybody sees it on you. When all three rooms are taken, you still wear it.
4. **Merch is only for looks.** It can't be dropped, traded or lost, your real armour stays where it is, and it is still on you when you come back.
5. **IRL Rewards**: 40 points a spin, at most 5 a day. The big wheel turns for everybody near it, one spin at a time, up to 5 people in line.

<p align="center"><img src="img/shop/odds.png" width="49%" alt="Prizes and odds"> <img src="img/shop/voucher.png" width="49%" alt="A code and how to use it"></p>

### Odds

| Prize | Chance | At most a day, for everybody |
|---|---|---|
| -10% | 20% | |
| -20% | 11% | |
| -30% | 6% | |
| -40% | 3% | |
| -50% | 1.5% | 5 |
| -80% | 0.45% | 2 |
| -99% | 0.05% (1 in 2000) | 1 |
| 25 points back | 20% | |
| Merch (a piece the player doesn't own yet; 30 points if they own all of them) | 8% | |
| Try again | 30% | |

The page shows these numbers, computed from the same table the draw uses. When a prize is gone for the day, its chance goes to -10% and the page shows 0% for it.

### Prices

A game pays 20 to 40 points and a player earns at most 300 a day, so the cheapest piece takes two or three games and the crown more than a day.

| Collection | Pieces |
|---|---|
| Hats | cap 90, cat ears 100, bucket hat 120, star visor 130 |
| Accessories | flag 60, sunglasses 90, bum bag 110, headphones 150, rocket backpack 200 |
| Clothes | towel cape 160, planet hoodie 240 |
| Drop of the day | alien antennae 180, flamingo ring 260, glowing crown 350 |

## For organisers

| Command (permission `nibiru.shop.admin`, default op) | What |
|---|---|
| `/nebuniru shop status` | models and staff, drop stock, odds right now, prizes given today, disk state |
| `/nebuniru shop code NBN-XXXX-XXXX` | who won it, when, what, until when it is valid |
| `/nebuniru shop code NBN-XXXX-XXXX use` | marks it as used; a second time is refused |
| `/nebuniru shop export` | all codes as CSV in `plugins/NibiruCore/modules/shop/export/` |
| `/nebuniru shop open <player> <shop\|rewards\|inventar\|castiga>` | opens a page for a player |
| `/nebuniru modules reload shop` | reads the settings again; a mistake in them is reported and the old ones stay |

**The codes are a demo.** The voucher page says so and shows a made-up ticket site in four pictures. To make them real, the ticket shop has to accept the codes of the CSV; then take the demo line out of `Pages.voucher`.

### Settings
`plugins/NibiruCore/modules/shop/`:
- `shop.defaults.yml`, `games.defaults.yml`: everything with comments, written again at each start. Read only.
- `shop.yml`, `games.yml`: only what you change. They start empty. Example:

```yaml
items:
  flag: {price: 75}
wheel:
  price: 50
```

- `wheel.segments` is a list, so change it as a whole and keep the order: it is the one painted on the wheel.
- `layout.json`: put one here to use another layout than [layouts/shop.json](../layouts/shop.json), which is inside the jar.
- `journal.jsonl`: every order, prize and used code. **Back it up and never edit it while the server runs.**

A new piece of merch needs an entry in `items`, the item model `nibiru:merch_<id>` in the pack (chest pieces also `equipment/merch_<id>.json`) and a picture `plugins/nibiru-ui/art/cards/merch_<id>.png`. The other pictures come from `plugins/nibiru-shop/tools/make_cards.py`.

## How nothing gets lost or paid twice

- **The prize is decided first.** `SecureRandom` draws it, the order goes into the journal and to the disk, then the points are taken, then the wheel starts. The wheel only shows it, so quitting, a reload or a crash changes nothing: the prize is in `/inventar` and the player is told when they come back.
- **Every order has its own id** and `PointsBank.spend` charges an id once. After a crash between two steps, the next join finishes the order with the same id.
- **Full disk:** the order can't be written, so no points are taken and the player is told. `status` shows lines that are still waiting.
- **Codes** have 8 characters out of 31 (no 0, O, 1, I, L), about 850 billion combinations. An unknown code is never valid.
- **Merch is never an item in an inventory.** It is drawn with equipment packets, so there is nothing to drop or copy. The creative client sends its armour back to the server; pieces with our mark are refused.

## For developers

- **Rewards of other modules:** `Rewards.find()` (core API) is implemented here. `grant` with a stable id puts things under `/inventar`.
- **Menus:** every page goes through `Menus` of the core API (NibiruUI). Without NibiruUI the shop says that the menus are off.
- **Read-only coupling to NibiruEvents.** Two of its files are followed while they grow: `data/points/ledger.jsonl` (points earned today, for `/castiga`) and `data/wheel/wins.jsonl` (codes won on the website wheel, shown in `/inventar`). If their format changes, those two lists stay empty and nothing else breaks.
- **Games list:** `games.yml`. `source` is the start of the ledger's `source` field; `needs` hides a game until its plugin is on the server.
- **Wheel:** `WheelShow` computes the angle from the clock, and BetterModel asks for it on its own thread, 20 times a second. Server lag can't move the place where it stops. BetterModel only looks at a bone when a keyframe passes, so `shop_wheel` has the looping animation `turn` with a keyframe every tick.
- **Tests:** `gradlew build` runs them: double clicks, a crash before and after paying, limits, 5000 spins against the table above, a torn journal line, a full disk, codes used once.

## Putting it on a server
1. Plugins: `NibiruShop-<version>.jar`, NibiruCore with the generator `shop`, NibiruUI with `Menus`.
2. `models/shop/*.bbmodel` into `plugins/BetterModel/models/`, then `/bettermodel reload`.
3. `resourcepack/` into `plugins/NibiruCore/resourcepack/base/`, rebuild NibiruUI's pack (`python3 plugins/nibiru-ui/tools/make_ui_pack.py`, then its jar), `/nebuniru pack build`, set the printed sha1.
4. `/nebuniru gen shop paste` (once; it saves what was there before).
5. Check `/nebuniru shop status` near the shop: all models there, 5 staff, menus on, points on.
