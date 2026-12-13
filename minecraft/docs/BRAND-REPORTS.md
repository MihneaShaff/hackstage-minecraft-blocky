# Brand campaign reports

`/ne report` turns the NibiruEvents analytics into one campaign report per brand activation: a self-contained HTML page (no scripts, no external files, opens offline and prints well) and the same numbers in Markdown. The executive summary and the recommendations are written by Claude when an API key is set, and by a fixed template otherwise. All text is Romanian without diacritics.

## Running it

| Command | What it writes |
|---|---|
| `/ne report bulbuc` | All recorded days for Bulbuc |
| `/ne report all 7` | The last 7 days (today included) for every brand |
| `/ne report opa --from 2026-07-15 --to 2026-07-19` | Those days, inclusive. Either side can be left out. |

`<brand>` accepts `bulbuc`, `demo-bulbuc` or the activation id (`bulbuc-shake`). Admin only (`nibiru.events.admin`). The work runs on a background thread; the command answers at once and then replies with the paths of the written files (click a path to copy it).

Files: `plugins/NibiruEvents/reports/<brand>/<date><suffix>.html` and `.md`, where `<date>` is the day the report was made and `<suffix>` is empty for all days, `_7z` for "7 days", or `_<from>_<to>` for a range (`inceput` / `azi` for an open side). Running it again on the same day replaces the file.

Daily automatic run: set `reports.auto-time` (for example `"23:30"`, festival time) and optionally `reports.auto-period` (`"1"` for that day only). The files land in the same folder and the console logs one line.

## What is in a report

| Metric | How it is counted |
|---|---|
| Unique players | Distinct players who started or finished a round |
| Plays | `activare.start` lines (or `activare.final` for older data without starts) |
| Repeat players | Players with two or more plays, also as a share of unique players |
| Completion rate | Finished rounds marked `complet` / all finished rounds. Abandoned rounds (walked away, logged out) count as not complete. Older lines without `complet` count as complete when the score is above 0. |
| Average and best score | `scor` of finished rounds, shown as a percentage of the game's target (0 to 100%) |
| Points awarded | Sum of `puncte` paid by the booth (the Brand Quest bonus is not included) |
| Play time | Average `secunde` of a round |
| Dwell time | `activare.vizita`: time a player spent within 10 blocks of the stand, average per visit and total. "Nemasurat" before this event existed. |
| Impressions | `activare.impresie`: a player came within 10 blocks (once per visit), plus how many different players; zone intros and promoter talks of `corner-<brand>` are listed next to them |
| Peak hours | The three hours (festival time zone) with the most plays |
| Daily trend | Plays and players per day: a bar chart, with a table under "Tabel" |
| Hourly heatmap | Plays per day and hour (one row per date up to 14 days, otherwise per weekday); darker = more plays, hover a cell for the number |
| Brand Quest | Players of this brand who finished the Brand Quest (any booth), and how many finished it at this booth |
| Top 5 | Best score per player, then number of plays; names come from the analytics or the server's player cache |
| Sponsored moments | `sponsor.start`, `sponsor.participare`, `sponsor.final`: runs on the [main stage](PROGRAMME.md#sponsored-moments), people there, people who played, things caught, points paid. Only for brands that had one; a brand without a booth gets a report too |

The numbers are computed in `report/CampaignMetrics.java` and covered by `BrandReportTest` on a synthetic two-day JSONL folder (`src/test/resources/report/analytics`).

### Older data

Lines written before 2026-12-12 have no `secunde`, `complet`, `nume`, `activare.impresie`, `activare.vizita` or `brand.quest`. Reports over those days still show plays, players, scores, points and hours; dwell shows as "nemasurat", and Brand Quest is counted from `puncte.castig` lines with `sursa: brand-quest`.

## AI summary

| Key in `config.yml` | Default | Meaning |
|---|---|---|
| `reports.folder` | `reports` | Output folder inside `plugins/NibiruEvents` |
| `reports.auto-time` | `""` | Daily run at HH:MM; empty = off |
| `reports.auto-period` | `""` | Period of the daily run: empty = all days, `"1"` = that day, `"7"` = last 7 days |
| `reports.ai.enabled` | `true` | Use Claude when a key is available |
| `reports.ai.api-key` | `""` | Anthropic API key. Prefer leaving it empty and setting the `ANTHROPIC_API_KEY` environment variable on the server. Never commit it. |
| `reports.ai.model` | `claude-opus-5-5` | Model id |
| `reports.ai.effort` | `medium` | `output_config.effort` |
| `reports.ai.timeout-seconds` | `120` | Per request |

- The call is a plain `POST https://api.anthropic.com/v1/messages` through `java.net.http` (`anthropic-version: 2026-10-21`, server-side refusal fallback `fallbacks: "default"`), off the main thread, with two retries on 429, 529 and 5xx.
- Only aggregated numbers go to the API: the same "facts" list the template uses (counts, percentages, hours, days). No player names or UUIDs.
- The model must answer in a fixed `REZUMAT:` / `RECOMANDARI:` format and use only the given numbers. The plugin checks this: if the format is wrong, a number appears that is not in the facts (0 to 10 are allowed), or the call fails, the report uses the template and the console says why. The report footer of the summary card says which one was used (`Text: AI (model)` or `Text: sablon`).
- The key is never written to the log, the report or the command output. The console only says "rezumat AI (model)" or "rezumat din sablon" at load.

The template gives the same summary from fixed sentences and rule-based advice (low completion, few passers-by who play, few returning players, one dominant hour, very high scores), so reports also work offline.

## Example reports

Real output of `/ne report all` on the live server, made on 2026-12-13 10:51 (festival time) from the team's playtests of 12 and 13 December. The summaries use the template (`Text: sablon`), because no API key was set. The numbers are small because only two team accounts played.

| Brand (fictional) | Activation | Plays | Players | Report |
|---|---|---:|---:|---|
| Bulbuc Cola | Banda cu bule | 1 | 1 | [Markdown](reports/demo-bulbuc/2026-12-13.md) · [HTML](reports/demo-bulbuc/2026-12-13.html) |
| eMagie | Curierul magic | 5 | 2 | [Markdown](reports/demo-emagie/2026-12-13.md) · [HTML](reports/demo-emagie/2026-12-13.html) |
| Ladita | Turnul pietei | 1 | 1 | [Markdown](reports/demo-ladita/2026-12-13.md) · [HTML](reports/demo-ladita/2026-12-13.html) |
| OPA! | Studio OPA! | 2 | 2 | [Markdown](reports/demo-opa/2026-12-13.md) · [HTML](reports/demo-opa/2026-12-13.html) |
| Banca Transilvampira | Aur la miezul noptii | 2 | 2 | [Markdown](reports/demo-transilvampira/2026-12-13.md) · [HTML](reports/demo-transilvampira/2026-12-13.html) |

The Markdown reports show directly on GitHub. GitHub shows HTML files as source, so download the HTML page and open it in a browser to see the charts. The top 5 lists only the team's own test accounts.

## Sharing

Reports are aggregated, except the top 5, which shows player names. Remove that section (or ask the players) before sending a report to a brand. Brands in the default files are fictional (`demo-*`).
