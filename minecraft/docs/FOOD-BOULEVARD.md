# Food boulevard: order at a kiosk, get served at your table

Ten caricature fast-food restaurants. You order on a kiosk, pay with points, put a number on any free table, and a waiter walks out of the kitchen with your tray. Plugin: [plugins/nibiru-food](../plugins/nibiru-food), core module `food10`. The houses, interiors and models come from the boulevard builder (`gen/resort/food`, `models/food10`, `layouts/food.json`).

![The ordering page, in its dialog version (Pizza Hat, special of the day first)](img/food10/menu.jpg)

## What a player does

1. Right-click a **kiosk**. The full-screen menu opens, with the special of the day first.
2. Pick a dish, add extras, put it on the tray (up to 5 dishes). **Pay** with points.
3. Walk past the **stand with the numbers**: your locator jumps into your hand.
4. Right-click any table with a free seat: inside, on the street terrace or on the roof. Click a chair to sit.
5. A waiter picks the tray up at the pass, walks to you (stairs, doors and people included), says something silly, leaves the food and takes the number back.
6. Once seated, any right-click picks up a dish; **hold right-click to eat**. The next dish follows by itself. Every dish has a small effect: a few seconds of speed, a glow, fire breath, a burp. All drinks are alcohol-free.
7. Stand up (Shift). Staff clear the table.

![Served on the roof](img/food10/roof.jpg)

![Served inside, at a booth](img/food10/inside.jpg)

![Locator 57 on a terrace table, the waiter on the way](img/food10/terrace.jpg)

Two friends can share a table: each seat has its own tray and its own number.

The action bar shows the order all the time, the screen in the restaurant shows every number ("GATA 42").

**To go:** don't put the number down. When the order is ready, click a member of staff (or the number stand) to get everything in your hand.

Every action starts at something you can see: a kiosk, the number stand, a table, a chair or a member of staff. There are no invisible click spots (since 0.1.1).

| If | Then |
|---|---|
| you can't pay, the inventory is full, the kitchen has 12 open orders, or you already have an order | you are told why, no points are taken |
| there is no way to your table, or somebody builds a wall on the way | the waiter goes back, the order waits at the counter, you can choose another table |
| somebody stands in the waiter's way | they ask politely, walk around, and after about 2 seconds squeeze past |
| nobody collects a finished order for 10 minutes | the points come back |
| you leave the game before the food arrives, or an admin reloads the plugin | the points come back, the number and the table are cleared |
| the server crashes | the points come back 2 seconds after your next join (see "Known limits") |
| you walk away from your food | the table is cleared after 20 seconds away, or after 4 minutes |
| you lose the number (death, `/clear`) | pick a new one up at the stand |

**Loyalty card:** every paid order is a stamp, valid in all ten restaurants. 10 stamps are a free menu: the tray page gets a "Gratis (card)" button. **First taste:** the first meal ever at each restaurant pays 5 points (inside the normal daily cap).

## The restaurants

MineDonalds, KMC Pui de Cub, Burger King Kong, Pizza Hat, Subwai, Taco Bloc, Starbarks, Dunkin' Donkey, SpringTimid, Saorma Cosmica. Each has 6 dishes of its own, staff with their own jokes and an apron in its colour. NPC guests queue at the kiosks, put numbers on tables, get served by the same staff, eat and leave, so a restaurant is never empty. They always leave 2 tables free on every floor and never use the first kiosk.

Staff and guests exist only while a player is within 56 blocks of the restaurant. Orders go on without them.

## Organizers and admins

| Command (`nibiru.admin`) | What |
|---|---|
| `/nebuniru food10 status` | Every restaurant: awake or asleep, every open order with its step, guests, staff, who sits; and what all of it costs the server per tick |
| `/nebuniru food10 stats` | Today's counts per restaurant |
| `/nebuniru food10 check` | Missing points in the layout, and every table, kiosk and pass that can't be walked to. Run it after each change to a building. |
| `/nebuniru food10 open <restaurant>` | Opens the menu without a kiosk, to test prices |
| `/nebuniru modules reload food10` | Re-reads `food.yml` and `food.json`. Orders that are not served yet are paid back. |

### Numbers for sponsors

One line per event in the core telemetry (`plugins/NibiruCore/telemetry/<day>.jsonl`):

| Event | Props |
|---|---|
| `food10.order` | restaurant, number, price, free, items, extras, specials |
| `food10.served` | restaurant, where (`inside`, `terrace`, `roof`, `counter`), table, seconds from paying to eating |
| `food10.eaten` | restaurant, dish |
| `food10.refund`, `food10.blocked` | restaurant, price, reason |
| `food10.card_full` | restaurant |
| `food10.day` | after midnight, one per restaurant: date, orders, points, served, served_inside, served_terrace, served_roof, served_counter, eaten, refunds, free_menus, wait_seconds (total, divide by served) |

The counts of today live in `modules/food10/stats.yml`, so a restart keeps them. NPC guests are never counted.

## Change a menu, a price or a name

Edit `plugins/NibiruCore/modules/food10/food.yml` (made on the first start from [the one in the repo](../plugins/nibiru-food/src/main/resources/food.yml)), then `/nebuniru modules reload food10`. Plain letters only, no real brands.

```yaml
restaurants:
  minedonalds:                 # id: the prefix of its points in food.json
    name: "MineDonalds"        # rename freely
    color: "#ffc72c"           # name, apron, signs
    accent: "#c8202a"
    text: "Burgeri patrati, zambete rotunde."
    staff: [waiter_1, chef_1]  # skins, one per staff point (docs/ZONE-LIFE.md)
    lines: ["Un {dish}, cald ca lava!"]   # {dish} {n} {name} {misname}
    dishes:
      mac_cub: {name: "Big Mac&Cheese-Cub", price: 14, text: "...", effect: [speed 15, burp], extras: [branza, dublu]}
      cola_redstone: {name: "Cola cu Redstone", price: 5, kind: drink, text: "...", effect: [speed 20], extras: [gheata]}
```

- Effects with seconds: `speed`, `jump`, `glow`, `slowfall`, `haste`, `night`, `regen`, `dolphin`. Moments: `burp`, `hearts`, `flames`, `sparkle`, `donkey`. Each extra adds 5 seconds.
- `settings:` has the walking speed, cooking time, guests per restaurant, discount, stamps and time limits, each with a comment.
- A mistake in the file is written to the console and the old menu stays.

## Add a restaurant

1. **Menu:** a new block under `restaurants:` with at least 6 dishes. Dish ids are unique over all restaurants and are not `burger`, `pizza`, `langos`, `kurtos`, `gelato`, `lemonade`, `smoothie`, `coffee` or `garden` (models of the old food court).
2. **Pictures:** one line per dish in `DISH` of [tools/icons.py](../plugins/nibiru-food/tools/icons.py) (a drawing and its colours), then run it. It writes the item in the hand (`nibiru:food10/<dish>`) and the menu card (`food_<dish>`) into `src/main/resources/pack`, which travels in the jar. New extras get a line in `TOPPING`. A BetterModel model `food_<dish>` is used on the tray if there is one.
3. **Place:** points and boxes in `layouts/food.json`:

| Point | What |
|---|---|
| `<id>.kiosk.N` | where the customer stands, yaw towards the kiosk. The kiosk is the nearest `food_kiosk*` model within 2.6 blocks, otherwise the block right ahead |
| `<id>.locators` | in front of the number stand (nearest `food_numbers` model). Without it the number comes straight into the hand |
| `<id>.pass` | where waiters pick trays up, on the floor or on the counter (players can't click it: take-away goes through staff) |
| `<id>.screen` | optional: the middle of the order screen and where it looks. Otherwise it floats over the pass |
| `<id>.staff.N` | where each member of staff waits |
| `<id>.door` | outside the entrance: guests come and go here |
| `<id>.table.N` | middle of a table, y of its top. N from 1 inside, from 50 street terrace, from 100 roof |
| `<id>.seat.N.M` | seat M of table N, y of the cushion, yaw towards the table: the tray stands straight in front of it |
| boxes `<id>.inside`, `.terrace`, `.roof` | everything the restaurant covers |

4. Build, paste, `/nebuniru food10 check` until it says OK.

`models` in the same file are shown by this plugin (within 48 blocks, only to who is near). Without BetterModel, plain items stand in for `food_tray` and `food_locator`.

## How it works

- `Menu`, `Layout`, `Order` and `Grid` know nothing about the server and have unit tests. An `Order` only moves forward (`COOKING, READY, SERVING, SERVED, CLEARING, CLOSED`), so a click, a walk or a cancel that comes too late does nothing.
- **Money:** one basket is one payment id, so a double click pays once. From paying until the food arrives the order is also noted in the player's data; that note is what a refund after a crash uses.
- **Ways:** `Grid` searches inside the building at once, over stairs, slabs, doors, railings, furniture and people. If it finds no way, the resort's [PathFinder](CORE-API.md) is asked (with `gentle`: no jumps with a tray). It is the second choice because it answers later and knows neither chairs nor people: a chair is a stair to it, and a waiter would walk over it.
- **Menu:** the core's `Menus` (NibiruUI); without it the same pages open as plain game dialogs.
- Everything that stands in the world is tagged, not saved with the world, and removed when the last player leaves the area, on reload and on stop.

## Install

1. `cd plugins/nibiru-food && ./gradlew build`: `build/libs/NibiruFood-<version>.jar` (the repo's `layouts/food.json` is inside; a `food.json` in the module folder wins over it).
2. Needs NibiruCore 0.5.0. Uses NibiruEvents (points), NibiruUI (menus) and BetterModel (models) when they are there.
3. Copy `models/food10/*.bbmodel` into BetterModel's `models`. The sprites and menu cards are in the jar.
4. Restart, `/nebuniru pack build`, put the new sha1 in the core config, `/nebuniru reload`.
5. `/nebuniru food10 check` has to end with `Probleme: 0`.

Test blocks without the real houses: `python3 plugins/nibiru-food/tools/test_site.py OUT` writes a layout with three plain restaurants and the console commands that build them.

## Known limits

- After a hard crash (not a normal stop) a refund can be one order too much: the order's note is saved every minute, the balances of NibiruEvents less often, so the payment itself may be lost too. Every refund is in the telemetry (`food10.refund`, reason `crash`).
- Menu cards show about 13 letters; the full name of a dish comes with the mouse on the card.
- A player who holds a dish can't click kiosks or tables until it is eaten or another hotbar slot is selected: the click is for eating.
