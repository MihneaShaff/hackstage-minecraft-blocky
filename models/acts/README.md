# The artists

`python3 models/acts/make.py` builds nine characters on the skeleton of a player (2 blocks tall, front to the north). Built from their joke
names, not from real people.

![The cast](preview/cast.png)

| Model | Who | Recognise by | Cubes |
|---|---|---|---|
| `act_wiz_cafealifa` | Wiz Cafealifa | a mug for a hat, beach shirt | 25 |
| `act_playboi_carti` | Playboi Cartoane | white king's crown, checked jacket, a fan of cards | 29 |
| `act_tigaia` | Tigaia | chef's hat, moustache, a sausage in the pan | 24 |
| `act_don_tolanit` | Don Tolanit | pyjamas, nightcap, pillow on his back | 23 |
| `act_lil_auzi` | Lil Auzi? | headphones twice his size | 27 |
| `act_asap_imediat` | A$AP Imediat | a station clock on his chest, three watches | 24 |
| `act_50_de_bani` | 50 de Bani | a 50 coin on a chain, coins on the hat | 28 |
| `act_bad_bunica` | Bad Bunica | flowered headscarf, a ladle for a microphone | 26 |
| `act_gazda` | the stage host | pink glitter jacket, golden quiff | 18 |

`act_deck` is not an artist but the small travelling stage they stand on outside Arena A and Central Stage: deck, truss and lamps, half a block high.

Animations, the same for all: `idle`, `walk`, `sing`, `hype`, `talk`, `dj`, `photo` (loops), `wave`, `bow` (once) and `dance`, which is different
for each act. They are written at 120 BPM; the plugin plays them at song tempo / 120.

The files go to `plugins/BetterModel/models/` on the server, then `/bettermodel reload`.
