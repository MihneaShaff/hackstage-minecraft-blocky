# Brand Quest

Start at any promoter. Click the booth, read the one-line rule and wait for the three tones. One visitor plays per booth for 40 seconds. Only the player sees the controls. The booth flashes its colour for the crowd. Stay within 12 blocks to finish. A final flash, sound and copyable slogan close the round.

Use `/ne brands` for today's personal bests, top three per booth, distance and coordinates. Hover for the rules. Finish with a positive score at each booth to collect up to **50 bonus points once per festival day**. Progress survives restarts. Replay during cooldown for a better record. All payouts share the [daily points cap](POINTS.md), initially 300.

| Fictional brand | How to score | Target | Max points | Paid rounds/day | Cooldown |
|---|---|---:|---:|---:|---:|
| Bulbuc Cola | Click when a full bottle crosses the centre. Clicking early, late or on an empty bottle costs one. | 12 | 30 | 3 | 10 min |
| Banca Transilvampira | Collect gold, then click the vault before the fangs strike. Only deposits count. | 38 | 40 | 2 | 15 min |
| eMagie | Match each arriving parcel to a coloured bin. Every fourth consecutive match scores double. | 25 | 35 | 3 | 10 min |
| Ladita | Drop a swinging crate over the top crate. Five aligned drops finish a tower and earn two extra. | 15 | 35 | 3 | 10 min |
| OPA! | Stand, crouch or look up as instructed. Hold the new pose for the flash. Ten shots. | 8 | 25 | 3 | 10 min |

## Walking route

![Five crossroads signs](img/brands/lineup.png)

All positions use world Y 80. The booth and sign columns give X, Z. Prefix each suffix with `brand_` or `route_` respectively.

| Suffix | Booth | Sign | Approach |
|---|---|---|---|
| transilvampira | -294.5, -256.5 | -295.5, -247.5 | Entrance walk |
| bulbuc | -32.5, -165.5 | -46.5, -172.5 | Across from the north food promenade |
| ladita | 24.5, -120.5 | 11.5, -120.5 | Outside the crescent stalls |
| emagie | 116.5, 40.5 | 111.5, 34.5 | North approach to Hype Play |
| opa | 107.5, 99.5 | 109.5, 89.5 | Selfie walk south of Hype Play |

These positions move the booths towards paths and leave the hall and crescent interiors clear. Walk both directions on the live map. If scenery hides a sign, stand at the path edge facing visitors and run `/ne anchor set route_<suffix>`. Move the booth separately. The sign reports east/west and north/south offsets. Check sight lines to the promoter and rear screen.

## Opening and reporting

1. Install the [festival booths](../models/festival/) and five [route models](../models/grounds/) in BetterModel. Run `/bm reload` and deliver its merged pack with the NibiruEvents pack.
2. On upgrades merge the shipped brand and route anchors in `zones.yml`, the five entries in `activations.yml`, the promoters in `life.yml` and the playlists in `screens.yml`. Preserve the existing activation IDs for campaigns and limits. Copy updated artwork from `screens/brands/` because existing images are preserved. Run `/ne reload` outside a show. See [activation commands](ACTIVATIONS.md).
3. Check both stage map screens during a break. The 12-second now-playing slot rotates the five brands between sets. A running set or show cue takes priority.
4. Use `/ne brands stats` with `nibiru.events.admin`. Share only `data/brands/report-YYYY-MM-DD.yml`. It counts completed rounds including zero scores and unpaid replays, unique players, average percentage of target capped at 100%, and actual booth points. The quest bonus is separate. Abandoned rounds are excluded. Keep `players-YYYY-MM-DD.yml` private because it holds names, UUIDs, records and quest claims.
