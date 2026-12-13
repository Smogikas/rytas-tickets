# rytas-tickets

Ticket sales tracker for Vilniaus „Rytas" home games on [bilietai.lt](https://www.bilietai.lt),
seat by seat, with a live web page:

**https://smogikas.github.io/rytas-tickets/**

- **Games**: every upcoming / played game with the expected crowd (season tickets + single
  tickets sold), available tickets, club revenue and average ticket value; actual attendance
  for played games.
- **Arena plan**: pick a game; sections coloured by % taken or price, or every seat ("Vietos": season ticket / sold / free;
  bilietai.lt gives seat positions only within each section's own plan, so each section's real
  rows are drawn in its map shape: one map row per plan row (row 1 by the court), each row
  stretched across the shape's width at its depth (short rows at most 1.5x the usual spacing,
  staying compact where the plan has them), seats in their plan columns (aisles and gaps kept); spacing differs between sections; one dot size, smaller only in a cramped row; every dot
  clear of its outline and of overlapping smaller sections (VIP over 120-121, 113/114); light theme
  uses teal / orange / white rings / purple); the expand
  button on the map opens it full screen (any view, with its colour key; pinch / mouse wheel to
  zoom, drag to move, double tap to reset; Esc or Back closes it); click
  a section for its numbers, every seat (season ticket / sold and at what price / available)
  and its price history; a table of all sections below.
- **Season tickets** (Abonementai): season seats per section with the club's 2026/27 membership
  prices and a revenue range (low = holders renewed at the renewal price where there was one,
  high = all paid the open-sale price).
- **Insights** (Analizė): single-ticket sales curves by days before tip-off (7 / 14 / 30 days / all;
  „Rungtynių diena": tickets sold in each clock hour of the selected game's day, 00:00 to tip-off.
  GitHub starts the hourly runs 25-50 min late, so the scan times of the game day are kept
  (`day_scans` in `_events`) and the tickets sold between two scans are shared out over the clock
  hours between them in proportion to time; the other charts use each scan as it is;
  hover any line for its game, days before tip-off and tickets sold), the game's price changes
  listed below the chart, and for played games expected vs attended and attendance by
  opponent, weekday, tip-off time and competition (once attendance is typed into the Sheet).
- **Sales map** (Pardavimų žemėlapis): a section that opened (or closed) after tracking began is drawn
  dashed (not on sale) until that hour; the openings are listed and marked on the slider (click to jump).
- **Sales map** (Pardavimų žemėlapis): replay how a game's sections filled up over the last 7 / 14 / 30 days or
  all of tracking (slider / play), and section popularity over played games (average fill rate incl. season
  tickets, and average seats taken; far-away games are left out so they don't pull the averages down).
- Game cards show tickets sold today (from 00:00) and yesterday; ▲ / ▼ when today is above / below yesterday.
- Lithuanian / English, light / dark (follows the system by default).

Everything runs on GitHub Actions; the collected data is stored in a Google Sheet, not in
this repository.

## How the numbers are worked out

bilietai.lt's own JSON (`https://www.bilietai.lt/api/v1`, anonymous session from
`POST /login/express`):

| Endpoint | Gives |
|---|---|
| `/series/<id>` | all games of the season |
| `/events/<id>` | game name, start, venue layout id |
| `/store/events/<id>/prices` | open sections: price, fee |
| `/store/events/<id>/sections/<s>/seat-map` | every seat: row, place, position, status (1 available / 0 taken) |
| `/store/seat-map/<layout>.svg` | section outlines for the arena map |

Seat ids are the same in every game, so for each game:

- **Taken** = seats − available = **expected crowd** if every season holder comes
- **Season tickets** (estimate): seats seen in 3+ games (2 while fewer games have seat data) and
  **taken when first seen in every one** (games of the same competition; all games if it has
  fewer than 3). The set does not shrink during the season: holders can return their seat for a
  single game, and it then goes on sale - in that game it counts as free, or as a single ticket
  once bought; it stays a season ticket in the total and in the other games (Nanterre, Nov 2026:
  114 row 7 seat 5, 104 Lounge row 8 seat 8, and 1 seat of 107).
  Far-away games, with few single tickets sold yet, keep seats sold to single buyers out.
  They cluster in the central sideline sections (108, 116–120, lounges 102–104), mostly in
  the middle rows, in blocks of 2–10 seats.
- **Single tickets** = taken − season
  - **sold while tracked**: seen going available → taken, priced at the price in force then
    in the seat's own price zone (a seat's price class = the zone id; a section can have
    several zones, e.g. 21-ta kaina 79 €, 22-ta kaina 69 €)
  - **sold before tracking began** (5 Nov 2026): priced at the first logged price (estimate)
  - **taken when a section opens later** (e.g. 123–126 for Nanterre): counted as sold at the
    moment the section first appeared, at its price then, so they count in that day's sales
- **Club revenue** = **ticket value = price − fee**. The bilietai.lt price includes fees
  (booking, Arena Vilnius, venue administration, lounge), which do not go to the club:
  e.g. a 45 € lounge ticket = 30 € ticket value + 15 € fees.
- Prices are logged hourly whenever they change, so price changes before a game are kept.
  Only changed rows are written, so each zone's last price is carried forward to rebuild the
  full price list at any moment; a zone selling out is not a price change.
- Only sections sold online are counted; sections that open later are picked up.
- Placeholder seats (place "NĖRA" = none; 9 in 403–404 row 9) are not real seats: left out of every
  count, grey in the seat plan. Seats without a price class but real (a block in 119–120 rows 16–19)
  count like any seat: taken in every game, they are season tickets.
- A section off the sale list still returns a seat plan, but with every seat "taken" (= can't be
  bought), so it is not read; e.g. 409 is off sale for Nanterre and Žalgiris while almost empty
  in other games. The sold-out / withdrawn rule decides instead.
- **B Tribūna** (110–111, the ultras' sections) is not sold on bilietai.lt: its full capacity (from
  the venue plan) is added to the expected crowd as an estimate, unless it appears on sale.
  For some games (Žalgiris) B Tribūna covers 109–112: sections 109 and 112 count as B Tribūna (full)
  in a game where they are not on sale online but are on sale in other games.
- **B Tribūna on sale** (110-111, e.g. Jonava, 15 Nov: 3 + 1 seats at 10 EUR): the seats already taken
  are the fans' - counted in B Tribūna (expected crowd), not as single tickets or revenue; a seat seen
  sold later is a single ticket.
- **107** (137 seats) was sold out as memberships (club posts, Aug 2026): all 137 are season tickets.
  When 107 is not on sale the section is shown closed and all its seats count; when a holder returns
  a seat for a game (Nanterre, 9 Nov: 1 seat at 30 EUR) 107 is read like any section that game - the
  seats taken stay season tickets, the returned seat is free, or a single ticket once bought.
- A section is shown sold out (hatched) when every seat is taken or bilietai.lt lists it as sold out. (107 AMUSNET Lounge, the 20-seat corner, is read normally.)
- **BCL Top 8** games are not covered by memberships: every seat is a normal ticket there, no
  season tickets are counted.
- Season seats in a section that is not on sale online for a game still count (as season tickets,
  taken, expected crowd) in that game.
- The full venue plan gives the seat count of every section and the arena capacity (Sheet tab
  **Talpa**; `rytas.py capacity`) and seat positions of sections never on sale.
- A section leaving the sale list is **sold out** (last seats counted as sold, striped on the
  map) if it had an exact count (< 22) left, or the game is one whose sections sell out
  (Žalgiris), or it sold at least as many seats in the last 24 h as it had left. Otherwise it
  was **withdrawn** (nothing counted as sold, dashed outline, closing date shown); free seats in
  withdrawn sections are not counted as available tickets.
- Price changes: the section's price history card (first → now, and every change with ▲/▼);
  ▲/▼ next to the price in the sections table.
- Tracking of a game stops at tip-off, so sections closing at the start are not seen as withdrawn.
  Seats already seen sold always stay sold, also in a withdrawn section.

## Schedule (GitHub Actions, `.github/workflows/snapshot.yml`)

- **hourly (:12 UTC)**, started by the **Clock** workflow (`clock.yml`): tests → load data from the Sheet → prices for every upcoming game;
  full seat plans hourly in the last 5 days before a game, every 6 h within 14 days, daily
  otherwise; **hot games** (Žalgiris, BCL, or any game selling 50+ seats in 24 h) hourly
  however far away → save new rows to the Sheet → rebuild and publish the page.
  Between full scans, when the hourly price check sees a section open or close, a price
  change, or fewer tickets left in a section showing under 22, that section's seat plan is
  read right away (sections showing "22+" give no signal and wait for the full scan).
- **Clock**: GitHub drops many scheduled runs (from 12-03 only 3-6 of 24 a day started), so
  the hourly runs are not left to GitHub's scheduler. One Clock job stays up for ~5.5 h, starts
  the collection every hour at :12 UTC (a manual-type start, which GitHub does not drop) and,
  before it ends, starts the next Clock. Its own schedule (every 3 h) only restarts the chain if
  it ever stops; one Clock runs at a time.
- **backup (:17 UTC schedule)**: if GitHub does start it, it checks whether a collection run
  started in the last 50 minutes and, if not, does the full hourly run itself (otherwise it
  stops within seconds). In the last 5 days a seat scan is due 35 min after the previous one,
  so every run that happens scans.
- **10 minutes before tip-off**: a final full check (every seat and price) of that game, in
  its own job started by the hourly run that sees the game starting within 75 minutes.
- **daily at 23:12 (Vilnius)**: the hourly run also looks for new or rescheduled games of the
  tracked season.
- **1st and 15th of the month**: the workflows (snapshot and Clock) are re-enabled, since GitHub switches off
  schedules of public repositories after 60 days without repository activity (the data goes to
  the Sheet, not the repo).
- **code push**: tests, then the page is rebuilt (no data collection).
- **manual** (Actions → *Ticket snapshot* → *Run workflow*): track a season or a game,
  look for new games, fetch seat plans now.

Played games are kept: tracking stops at tip-off, the data stays.

**Warnings**: a small ⚠ badge next to "Duomenys atnaujinti" on the page (tap it for the list) when
the page has not updated for 3+ hours, a game could not be read from bilietai.lt, saving to the
Sheet or the new-game check failed, or a game's seat plans are missing or overdue. Details are in
the run logs (GitHub → Actions). GitHub also emails the repository owner when a run fails.

## Data: Google Sheet

Tabs: **Rungtynės** (overview, one row per game), **one tab per game** (e.g. `2026-11-11 Nanterre 92`: every price change and seat change, „Įrašas" = kaina / vieta) **Talpa** (seats per section and arena capacity) and hidden technical tabs (`_events`, `_series`, `_layout`, `_shapes`, `_capacity`).
Game rows are only appended, never changed. **Actual attendance**: type it into the last
column „Lankomumas (įrašykite)" of the Rungtynės tab (the job never overwrites that column); it shows on the page
after the next hourly run.

Setup (once): a Google Cloud service account with the Sheets API enabled, its JSON key in
the repository secret `GOOGLE_SA_KEY`, and the Sheet shared with the account as Editor.
The Sheet id is in the workflow file.

## Local use

```bash
pip install google-auth requests                  # only for sheets.py
export SHEET_ID=... GOOGLE_SA_KEY="$(cat key.json)"
python3 sheets.py pull                            # Sheet -> data/, events.json
python3 rytas.py report                           # one line per game
python3 rytas.py report PNJMMUNJYB                # one game, per section
python3 rytas.py season                           # season-ticket seats by section
python3 rytas.py export _site && cp site/index.html _site/   # the web page, locally
python3 -m unittest discover -s tests             # tests (no network)
```

Other commands: `add-series <url>`, `add <url>`, `discover`, `snapshot [--seats]`,
`attendance <id> <number>`.

Requests are spaced out (0.4 s between seat plans). Personal analytics project, not
affiliated with bilietai.lt or BC Rytas.

## Phone widget (Android)

`android/` is a tiny app (≈40 KB, no libraries, Android 5.0+) whose only job is a home-screen
widget: the next home game, its expected crowd (as on the page's game card), the page's bar
(season tickets, B Tribūna, singles, free), sold today / yesterday and the data time. It reads
`widget.json` (exported with the page, the next game only) every 30 minutes; tapping it opens
the page. Lithuanian or English by the phone's language, light or dark by the phone's theme.

- **Build and publish**: `.github/workflows/android.yml` builds the APK on every change in
  `android/`, installs it on an Android emulator, adds the widget to the home screen and takes
  screenshots (light/dark, LT/EN). On `main` it then publishes a GitHub release `widget-vN`
  with `ryto-bilietai.apk`; the page footer links to the latest one. `widget-*` branches are
  test builds (screenshots also pushed to `widget-shots-30` / `widget-shots-36`). Tests run on Android 11 and Android 16.
- **Updates**: the app checks the latest release twice a day; when a newer one is out, the
  widget shows „Yra nauja versija – atnaujinti" (tap = download). Every version is signed with
  the same key (repository secrets `ANDROID_KEYSTORE`, `ANDROID_KEYSTORE_PASS`), so a new APK
  installs over the old one and the widget stays on the home screen.
