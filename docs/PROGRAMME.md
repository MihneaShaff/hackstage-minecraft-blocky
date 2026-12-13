# The programme on stage

The acts of the daily timetable really perform: they walk on, sing their own song, talk to the crowd, bow and leave.

## Songs
`tools/make_act_tracks.py` composes nine original loops (75-80 s each), one per act plus "Restul", the encore of 50 de Bani. Every sound is
computed (`tools/music/synth.py`), nothing is sampled and no melody is borrowed. Run it on the host, where numpy and libvorbis are:

```bash
tools/rt sh 'python3 tools/make_act_tracks.py --stats'          # all songs; --only tigaia,restul for some
```

It writes `resourcepack/assets/nibiru/sounds/music/act_*.ogg` (32 kHz mono, about 0.5 MB each, 4.6 MB together), their entries in
`sounds.json` and `programme/tracks.yml`. One table in the script holds tempo and sections, so shows and music can't disagree.

| Track | Style | BPM | Sections (first bar) |
|---|---|---|---|
| `act-wiz-cafealifa` | lo-fi with waves and a coffee spoon | 88 | intro 1, verse 5, hook 9, break 17, hook2 21, out 25 |
| `act-playboi-carti` | rage trap on a chess board | 150 | intro 1, verse 9, drop 17, break 33, drop2 37 |
| `act-tigaia` | boom-bap, a frying pan for a ride cymbal | 94 | intro 1, verse 3, hook 11, break 19, hook2 23 |
| `act-don-tolanit` | slow, sliding R&B | 72 | intro 1, verse 3, hook 11, break 15, hook2 17 |
| `act-lil-auzi` | minimal house; twice somebody takes your headphones off | 122 | intro 1, groove 9, drop 17, break 25, drop2 33 |
| `act-asap-imediat` | drill on a waiting-room clock | 142 | intro 1, verse 5, drop 13, break 29, drop2 33 |
| `act-50-de-bani` | orchestra and a cash register | 96 | intro 1, verse 5, hook 9, verse2 17, hook2 25 |
| `act-restul` | festival house, the encore | 128 | intro 1, build 5, drop 9, break 25, drop2 33 |
| `act-bad-bunica` | dembow with accordion and pot lids | 98 | intro 1, verse 5, hook 13, break 21, hook2 25 |

All choruses sit between -10.9 and -11.9 dB RMS, so no act is louder than another.

## Artists
`models/acts/` holds the eight acts and the host, see its [README](../models/acts/README.md).
