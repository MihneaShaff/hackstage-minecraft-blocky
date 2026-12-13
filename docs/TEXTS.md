# Texts players see

The organizers' rules ([RESORT-PLAN.md](RESORT-PLAN.md), "Words in the game"): the place is **NEBUNIRU, a resort** (`statiune`). No "festival", no "NIBIRU", no "Beach, Please!", and no letters outside plain ASCII in anything a player can read: chat, signs, menus, screens, models, NPC lines, the website, command help.

## Writing a text

- Say it naturally, do not search and replace: `biletul NEBUNIRU`, `bilete la NEBUNIRU`, `o zi in statiune`, `prietenii de vacanta`.
- Plain letters: `statiune`, `sah`, `langos`, `kurtos`. Plain signs: `"`, `'`, `-`, `...`. Symbols drawn by a font (star, coin, arrow, bullet, `»`) may stay.
- The command is `/nebuniru` or `/ne`. `/nibiru` still works when an operator types it, but it is removed from everybody's suggestions (so are `nibirucore:...` and `nibiruevents:...`), and `/plugins`, `/version` and `/help` are for operators.
- Code names stay: packages, `nibiru:` keys, permissions, plugin and file names.
- Every text NibiruEvents sends through `Text.mm` also has its letters made plain on the way out, as a safety net. That does not change words.

## Check before a commit

```
python3 tools/check_texts.py            # the repo; exit 1 when something is wrong
python3 tools/check_texts.py <path>...  # some files, or a server's plugins folder
```

It reads the string literals of Java, Python and JavaScript, the values of YAML, JSON and `.bbmodel` files, and HTML. Comments and YAML keys are skipped. It cannot see:

- **pictures**: open every image that has lettering;
- text put together from pieces (`"festi" + "val"`).

`NAMES` at the top of the script lists the identifiers that are taken out of a text first, and `ALLOW` the few places where a finding is fine, each with its reason. A text that a player can see never goes there: rewrite it.

## Repair what is already on the server

A new jar never overwrites files in `plugins/`, and signs and text displays stay as they were generated. For those (operators only):

| Command | What it does |
|---|---|
| `/ne texts scan` | Looks for old words and letters, changes nothing |
| `/ne texts fix` | Backs up, repairs, then reloads NibiruEvents and NibiruCore |

- **World**: every chunk saved in the main world, loaded or not. Signs (both sides), text displays, names of entities, and names and lore of items in containers, item frames, item displays and equipment. Colours and gradients are kept.
- **Files**: all YAML and `pack.mcmeta` of NibiruEvents and NibiruCore (menus of NibiruUI included) and the prize history of the wheel. Only values change; keys, ids, comments and layout stay, and a file is left alone if it would not read back the same.
- About 10,000 chunks take 25 seconds. The chat shows the first lines of each kind; everything is in `plugins/NibiruEvents/data/texts/<scan or fix>-<time>/report.txt`.
- The backup of a fix is next to the report: `plugins/` holds the old files, `world.txt` has one line per changed text (`x y z | what | old text as JSON`). To undo, copy the files back and reload; world texts go back by hand with `/data merge`.

The replacement table is `WORDS` in `ro.nibiru.events.texts.TextRules`. Whole phrases come first, so a sentence still sounds right. Keep it in step with `WORDS` in `tools/check_texts.py`.

Not covered: items in players' inventories, saved copies of old venues (`/ne stage restore` can bring back an old title: scan again after a restore), and letters built from blocks or painted on models.

### The beach sign

The big `PLAJA, TE ROG!` logo on the beach is made of blocks. `/nebuniru gen plaja paste` repaints only its face in a world that still has the old letters (default place 284 86 -76, with a backup schematic like every generator).

## Pictures with lettering

| Picture | Made by |
|---|---|
| Entrance gate (`NEBUNIRU / STATIUNE DE LUX`) | `models/entrance/make.py` |
| Menu board | `models/furniture/make.py` |
| Whack cabinet (`DA-I LA CAP!`) | `models/whack/make.py` |
| Beach sign and billboard | `tools/make_murals.py` (needs the Impact font, so run it on a Mac or Windows) |
| Brand screens and stands | `tools/make_brand_art.py`, `models/festival`, `models/backstage` |
| Menu art that shows the gate and the cabinet | `plugins/nibiru-ui/tools/make_sprites.py`, from the model previews |
