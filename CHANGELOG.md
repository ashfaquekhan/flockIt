# FlockIt changelog

All app changes, newest first. Update this file (and [ISSUES.md](ISSUES.md)) in the same commit
as every release, so earlier changes and fixes are never forgotten or repeated.

Install note: unless a version says **DB bump**, it installs over a live flock without clearing
anything. A DB bump clears the phone's local cache and re-pulls everything from the Google Sheet.

---

## v146 — 2026-12-21 · The birds' heat decides the break, fans count as heat, ★ allows half a bag · no DB change
Asked for by the farm the same day, after the research report "Broiler heat feed break rules" (Downloads/reports).
- **Heat break (no feed in the heat) from day 21 on days with 2 or more hours the birds would pant in:** N hours by age (5 h to day 27,
  6 h to day 34, 8 h after), the pans empty by the peak less max(3 h, N − 2 h) and filled about 2 h after the peak. The day's bags are not cut,
  only kept out of those hours. Shown as "No feed · heat" (dashed) and "Heat break 10:30–15:30 · 5 h". Under day 21 never; other days the
  warm-hours clean-out as before.
- **Hot hours are the birds':** the house against the °C these birds pant at by weight and humidity (De Baets 2026), less the tunnel's air
  on feathered birds (1 °C day 21–27, 2 °C from day 28 when half the fans or more run), **or the fans all running** (the controller holding
  the heat back while the house stays at its set). Fans running come from the controller's Fans column (HouseDay.Reading.fanShare).
- **Why, on the chart:** "No heat break · peak 14:00 26.4° · birds pant 28.0° · fans 40 %" (or "under day 21").
- **★ allows half a bag:** a feeding short of every open pan by less than half a bag counts as filling them (day 21: 16.0 against 16.01
  put the ★ on one feeding of 32).

## v145 — 2026-12-21 · ★ back on 2 feedings, running / next marked, clearer titles, light hold buttons · no DB change
Asked for by the farm the same day (day 21: ★ stood on 1 × with 32 bags).
- **Why the ★ was on 1 ×:** a pour counted as reaching all 448 pans only with 90 % of it in when the sensor trips; 16 bags fell 0.1 short, so 2 ×
  showed red and the plan took 1 ×. The feedings, their chips and the plan now judge a pour at 95 % in (LineReach.IN_MOST), as each feeding's
  pans already were (they showed All on for 16). The split's least pour is the one that reaches every open pan (half bags, up) when the bags
  allow it evenly, so night first can no longer leave the day pour short of the lines (14 | 18 became e.g. 15.5 | 16.5).
- **Running / next:** each feeding's pans (under the split) and the Feedings line show "Feeding N" as a title with its hour; the one being
  eaten is tinted green with a beating "running" chip (its dot on the line rings), the next tinted blue with a "next" chip, done ones
  marked done. Its bags are no longer repeated in the pan rows, the lone number and dots under the split bar are gone.
- **Titles and small words brighter:** section titles white and bold, "empty", "bags", lasts/wait and the line/feeding/day ranges brighter;
  the lasts · wait line wraps instead of being cut.
- **Hold buttons (Entry):** very light green (save) and very light red (clear) with dark text; held, a stronger bar loads across.

## v144 — 2026-12-21 · Widget marks as in the app, roomier top line · no DB change
Asked for by the farm the same day.
- **The app's own marks on the widget:** ▲ ▼ filled triangles and = (drawn like the app's TrendIcon), the app's rule (trendOf, within 3 % on par),
  green when that is good, rose when bad. The number itself coloured as in the app: green when entered today, white from an earlier day
  (with its day); FCR shows its day when not today's.
- **Top line less crowded:** taller (26 dp) with room under it, farm and day larger and white, the Updated chip wider with more padding.

## v143 — 2026-12-21 · Each feeding's entry under it, dates instead of "When" · no DB change
Asked for by the farm the same day.
- **Loaded / Empty entry opens under the feeding it is for** (feeding 1's under feeding 1, then feeding 2), not under the whole list; last night's under last night.
- **"When" in grey is gone:** the part is headed "Feedings" with the day's date and the time now ("Mon 21 Dec · 16:10"), white. The entry's clock is
  labelled with the date it is for (the next day for an hour past midnight), not "time".

## v142 — 2026-12-21 · Refresh that shows it worked, the night first on cool days, cFCR checked · no DB change
Asked for by the farm the same day.
- **Widget top line:** farm and day on the left; on the right "⟳ Updated 04:12" (when this phone last read the sheet), a Refresh tap at any time,
  "Reading…" while it reads. "⚠" in sand when what is shown is old (house out of focus as before) or the sheet could not be read ("⚠ Not read · 04:12").
  Before, Refresh was only there with no readings and nothing showed that a refresh had happened. "No internet" now asks the phone's network (before: the sign-in).
- **Vent level** of the controller on the fan line: "Level 3  4 of 8 fans · …". Day and reading hour left the house picture (now on the top line).
- **Opening a farm or a flock reads the sheet every time** (before: not within 20 s of the last load), its newest sensor rows first.
- **Split, the night first also with no warm hours** (day 21: 16.5 | 15.5 → 14.0 | 18.0 of 32): the evening pour lasts as long as the bags allow;
  the stretch before it takes the gap, up to the day's limit, the night giving up to 2 h only past it. A fuller evening pour is never too much: what the lines
  do not take is poured a little later.
- **Alarms for each sensor, with a wait** (sample approved 21 Dec): every T sensor rings on its own when it is colder or hotter than the controller's setting by the house's
  margins or its own (tap the sensor: two sliders, "Like house" to go back); H1 with its own limit. A switch per sensor. "Wait": a value must last that many minutes
  (every reading in between) before it rings, for the house's alarms too; 0 = at once. Kept with the sensor setup, saved for all phones.
- **Alarm settings folded** to one line ("Alarms on · 3 sensors · wait 10 min ▾"); open: house as tiles (Colder, Hotter, Humid, No reading, Wait), one slider under the one tapped.
- **Feedings as one line down the day:** each feeding a dot on a rail (solid once loaded, dashed to come), its hour, bags, then its empty time with "lasted / lasts" and
  "wait" to the next one (rose past the limit). The column headings are gone; the cells, taps and entry under it are as before.
- **Widget numbers coloured as in the app:** weight, dead %, FCR, cFCR against the company's for the same day: green better, rose worse, ↑ ↓ the way they are off, – on it.
- **FCR / cFCR checked** on the farm's days 1–19 against a hand sum (cumulative feed ÷ live kg; + (2 − kg) × 0.25): equal to 4 places. One fix: the projected
  cFCR used the morning's weight with the clock's FCR; now the weight that FCR was made with (and the lifted birds).

## v141 — 2026-12-20 · The farm on the home screen (widget) · no DB change
Design approved by the farm the same day. Phone's home screen → hold → Widgets → FlockIt → Farm (4 × 2, can be made bigger).
- **Shown:** the house from a corner as on the Air card, coloured by its sensors, with the wind and the running fans moving; T and H sensors that
  are on, house / set / outside °C; fans on of all and their timer, heater, pads; next feeding (hour, bags, pans of that feeding); weight, dead today
  and in all, FCR, cFCR (company). A number from an earlier day is named: "Weight d19". A feeding past its hour says "due", never "now".
- **No readings:** house, fans, heater and pads out of focus, "No readings since 11:42" and a Refresh button; "Sheet not read since" when it is this phone that
  could not read it. What the farm entered stays sharp. Same limit as the alarm's (farm settings, 5 minutes at least).
- **Kept up** by the farm watch with what it already reads, drawn again only when something on it changed; at once when the screen comes on or the app is left;
  every half hour by Android, then it reads the sheet itself. Shows the farm last opened in the app. A tap opens FlockIt.
- **Movement** is 10 pictures turned over, the only way a widget can move by itself; still while no fan runs.

## v140 — 2026-12-20 · Time to load, hotter/colder than usual, runs with the phone locked, the house's effect on the feed, "why did it last longer" · no DB change
Asked for by the farm. Checked on its own days 12–19 (readings and feedings replayed minute by minute).
- **Time to load (notice, with sound):** the pans are empty and the house is back at a good temperature with no heat still ahead, or the
  planned hour has come. Never while the house is hot. Feeding no., bags, house °C, empty since. Again every 2 h until entered. Bags left
  of the day count too when only part of it was poured. "Pans empty?" comes at the hour the feed should run out, also for a feeding
  loaded on another phone.
- **Hotter / colder than usual:** the house 1.5 °C, outside 4 °C off the same hour of the last 3 days (about twice their normal stray).
- **With the phone locked:** the farm watch reads the whole sheet every 10 minutes (before: only the sensor rows; the day rows waited for the
  app to be open), is started again by a timer when the phone stops it, and asks Android once to be left running. Alarm settings show
  "With the phone locked" and when the sheet was last not read. Opening the app reads what is missing at once.
- **With the house now (Feed card):** the bags needed as today's heat and humidity stand against the last 3 days, following each reading, and a
  "now" mark on the bags slider from half a bag off: a tap takes it. The plan's bags and hours do not move by themselves. From day 21
  (1.4 % a °C); cold, low water, medicine and routine are named without a number.
- **Feed lasted longer:** 20 % and an hour over this flock's own speed: asks medicine, routine, water: yes or no, all three. Medicine's
  time and name optional. What the app sees itself is shown with it. Kept in the Events tab.
- **One list each:** feed factors `domain/FeedFactors.ALL`, notices `notify/FarmNotices.ALL`, events `EventKind`: a new one is one entry; the
  factors' links in the property graph come from the list.

## v139 — 2026-12-19 · Pans on the options fit the smaller feeding, no midnight feeding on a missing evening loading · no DB change
Found while testing v138; the changes were shown to the farm on its own days first.
- **★ option, pans on 2 ×/3 ×/4 ×:** worked out from the ★ (night-first) split, so the pans are those the smallest feeding fills. Before
  (since v129) an even split was used: day 16, 24.9 bags as 8 + 16.9 showed 336 pans, now 224. 3 × and 4 × can turn unsafe by it. The
  pans of each single feeding, the bags, the split and the hours are not touched.
- **First feeding:** not before 04:00 when yesterday's evening loading is not entered. Day 13 was planned at 00:00 in v138, as the day's
  pans seen empty at 15:50 were taken for the night's. With it entered the 2 h after empty pans stay, before 04:00 too.

## v138 — 2026-12-19 · Shorter wait before dawn, 5 h empty a day without heat, a cool house with empty pans is told · no DB change
Research of 19 Dec ("Broiler gaps in cold hours"); asked for by the farm.
- **First feeding:** at most 2 h after the night's pans ran empty (before: the day's gap limit, 4 h, and never before 04:00). Pans empty
  at 03:18 → 05:15, at 01:00 → 03:00. Run out later than that, the usual hour stays. An hour the farm set itself stays too.
- **Pans empty in the day:** warned from 5 h in all when no hour is hot enough for the birds to pant (before 8 h); in heat 8 h, or 12 h
  from day 35, as before. "Bags last" turns red at the same limit. The hours after the last feeding count to tomorrow's own first
  feeding, on the table as on the plot.
- **Cool house, empty pans:** a quiet notice when the house ran 1 °C or more under the controller's target over the last 15 minutes
  (the middle reading) while the pans are empty; again after 2 h if it lasts. "Empty since" when entered, "expected empty" when worked
  out, the latter for 4 h at most. It follows this phone's alerts switch, and needs the farm watch on. Also a line on the Feed card.

## v137 — 2026-12-19 · Sliders follow the finger at once, the card moves with them, no squeezed words · no DB change
- **Split slider:** the edge is drawn at the finger, not at the last half bag. While it moves, the pans, hours, entry box and the feed
  plot follow it (before: only its own bar until it was let go). The page working itself out no longer ends a drag.
- **Bags slider and barricades:** the knob stays at the finger; the card's numbers are worked out off the screen's thread, newest only.
- **Bags slider locked once the last feeding is loaded:** the day's bags are what was loaded; no knob, taps set nothing.
- **A pick is quick:** bags, split, times, 2 × / 3 × / 4 × work out only what they change (`OutputData.withChoice`), with no wait first.
- **Drawings:** the house air, feeder, walking birds, fans, litter, nipple and alert drawings stand still while scrolled out of sight, and each
  card, slider and moving drawing has its own layer: before, one turning fan drew every chart of the page again, each frame.
- **Build:** the APK is no longer marked debuggable (Android runs such apps much slower). Same key, installs over v136, keeps all data.
- **Time rail and day bar:** the page follows 70 ms after the finger rests (was 140).
- **Words:** chart keys go to the next line whole ("empty too long" stood one or two letters a line). The plot says the split's own numbers
  (10.8 | 19.2, not 11.0 | 19.0).

## v136 — 2026-12-19 · Days to come open with their projections, one soft blue on the day bar, time rail on the left · no DB change
- **Days to come:** a running batch opens to day 50, or 30 days past today once that is later (day 70 at most). v135 moved only the
  bar: the app still stopped at tomorrow on a batch with no harvest day set. One rule now (`PhysiologicalEngine.lastOpenDay`).
- **Projections far ahead count the days in between:** FCR, cFCR, live birds and mortality on a day to come use the feed and the
  deaths projected for every day up to it (before: day 42's weight on day 19's feed, FCR 0.76; now about 1.5).
- **Day bar colours:** shades of one soft blue, a little deeper each period, the names in the same shades. The pink is gone: a batch
  with no harvest day was read as harvested on day 1, so nearly the whole bar was "past harvest".
- **Time rail:** on the left edge; while it is touched the time stands big at the top of the page, clear of the thumb. Now: bottom left.
- **Stock:** looks ahead to day 42 when the batch has no harvest day set (before: no day ahead). On a day to come it shows today's store.

## v135 — 2026-12-19 · Day bar a week ahead over the whole cycle, calm colours, the split bar always shown · no DB change
- **Day bar:** reaches 7 days past today (v132 stopped at tomorrow). The bar is drawn over the whole cycle to the planned harvest:
  days that can't be chosen yet are faint, so brooding / growing / finishing show their full length.
- **Calm colours:** the periods on the day bar are soft sand, sage, sky and rose (were strong orange, green, blue, red). The app's
  status, trend and alert colours (good / warn / bad, feed card greens and ambers, FCR line, water low) moved to the same soft
  sage / sand / rose / sky; dark greens, browns and reds are gone. The logo keeps its own colours.
- **Split:** the split bar is always shown for the whole day. Feedings loaded are sage parts (fixed), feedings to come soft blue,
  too few soft rose, thin white handles between the ones to come. Before, with one feeding loaded and one left, there was no bar.

## v134 — 2026-12-18 · The split stays once all is loaded; the loaded/set bags are a white mark on the slider · no DB change
- **Split:** once every feeding of the day is loaded the split no longer disappears: "Split 13.0 | 14.0" with a bar in the loaded
  parts and ★ ticks where the ideal split would cut it (and "★ 16.0 | 12.0" beside it).
- **Bags slider:** the bags loaded (all feedings in) or set by the farm stand as their own white chip ("loaded 27.0" / "set 27.0"),
  outlined as the one in use, with the knob on them; predicted is no longer outlined then. A tapped mark (ideal, com …) stays itself.

## v133 — 2026-12-18 · Birds coloured by how they feel, walk lines at three feeders, shorter feed words · no DB change
- **Birds' window:** each bird is tinted by what it feels most: hot (panting), cold, thirsty, hungry, far (more than 2 m to an
  open pan or 3 m to a nipple), humid; plain when fine. One small row in the window names only the feelings showing, with counts.
  The animation itself is unchanged.
- **Walk lines:** at three feeders in the window, a thin line from the pan to the farthest bird eating there and a dashed one on to
  its nearest nipple, each with its ft on a dark pill; amber past the limit.
- **Feed plan words:** "Feeding 1 empty", "Feeding 2 loaded", "Feeding 2 plan", "Last night, empty"; the empty note is only the
  time it lasted ("4 h 50 m"); the ladder's formula line and "pans in 0–299 ft" dropped; "Barricades", "Across", "56 a line";
  the walk key in one row. A test keeps every Feed card text to 40 characters or less.

## v132 — 2026-12-18 · v131 look kept; no loadings in the future, day bar to tomorrow, Tasks gone, a Stock tab that looks ahead · no DB change
- **Look:** the grouped one-page UI tried on branch `next-ui` is not released (user: the v131 look was better). This version is
  built on v131 and keeps its look.
- **No loading in the future:** a Feed card loading (first or later) set later than now (5 min grace) is not saved and says
  "A loading can't be in the future"; the clock marks such a time "after now". Days to come had no Loaded buttons already.
- **Day bar:** reaches tomorrow only (was the harvest age), or the last day entered.
- **Tasks removed:** no Tasks tab, no task alarms (those set before are taken back), and the day clock under it is gone with it.
  The checks by age (nipple line, feeder line, flushing, raking) are no longer shown or sent; all other alerts and alarms stay
  (controller alarms, the important alerts after the entry and at midday, pans-empty and next-feeding reminders).
- **Stock tab:** "Store lasts" days (to the day it runs out at the company's feed, amber when 3 days or less) beside the days to harvest;
  a store chart of bags in store each day entered, received bags as bars, and the company's feed running it down from today (dashed)
  to the day it is empty; per feed type "To harvest" bags (com, and from which day) with Short or Spare. Number chips lost their outline.
- **Page keeps its place:** a card starting just below the top edge counts as the one being read when the day changes.

## v131 — 2026-12-18 · The feed plot shows the bags left in the pans, the loadings always lead, the Entry box comes filled · no DB change
- **Feed in the pans, as bags left (asked 18 Dec):** the day's bar is now a line of the bags in the pans hour by hour: green as loaded,
  blue as expected, the ★ split dashed. Each feeding drops to its Empty (or carries what is left into the next pour); the pans empty sit
  on the zero line, grey to the limit and amber past it, with how long; the house hot is a faint amber band, the no-feed hours outlined;
  each pin shows its hour and bags. A finger on the plot reads the hour: bags left, to when and how much longer, ★ bags left.
- **Loadings lead:** a day's feed for the feed model is its Feed card loadings whenever all are in, however far off the Entry bags;
  only without them the Entry bags count (v130 dropped a total more than 15 % off).
- **Entry page:** yesterday's feed box comes filled with the Feed card's loadings when it is blank (one feed type); Use stays for a changed one.

## v130 — 2026-12-18 · The Feed card's loadings and the Entry page's bags keep to their own jobs · no DB change
- **Loadings lead the feed model (asked 18 Dec):** a day's feed for the feed need is its loadings on the Feed card when all are in
  (they carry the hours), else the bags typed on the Entry page the next morning (a day's total, no hours). A total more than 15 % off
  the entry is not taken. Saving yesterday's bags after the morning's loading no longer moves today's bags, split or times
  (sheet days 13–17: loadings 21 · 23 · 24 · 25.5 · 26, entries 21 · 23 · 24 · 25 · 26).
- **Every empty stretch counts:** the appetite learned from a day looks at the pans empty after every feeding to the next loading,
  the night's included (day 17: 14:00–16:45 and 01:50–02:40), not only the first feeding's (`OutputData.gapsOf`, `FeedNeed.Day.gaps`).
- **Entry page:** under yesterday's feed, "Loaded on the Feed card · 2× · 26.0 bags" (amber when the bags typed differ), Use puts it in.

## v129 — 2026-12-18 · The day starts at the ★ split (night first), the ★ day over yours, the hours the bags last, side holes and pads · DB 32 (farm.padThickIn, no clearing) · sheet: _Farm key padThickIn
- **Night first (research 17 Dec 2026, reports/Broiler air inlets pads and feed split.md):** when the bags are fewer than the hours eat,
  every stretch but the hot one gets what the birds eat until the next pour, the evening (night) first; the stretch with the heat takes
  the rest, so its pans run out as the heat starts and the cool night stays fed (`FeedSplit.pours`). Still never under the bags that
  reach the sensor pans. Before, a short day was cut from every stretch alike and the night went empty.
- **The day starts at ★:** not moved on the slider, the split is the ★ one for the whole day, set in the morning from the speed up to
  yesterday (`OutputData.autoShares`; on the farm's day 15 it gives 40 | 60, the farm poured 8 | 16; day 17 9.0 | 16.5 where 13 | 13 was
  poured). Even is now a split of its own (saved when tapped).
- **★ day over yours:** above the feed bar an outlined row: the ★ split at the same hours, nothing entered counted (`idealDay`). Over the
  bar "★ 9.0 | 16.5 · yours 13.0 | 13.0". Under each stretch its ★ range and length when 10 min or more off.
- **Empty pans:** faded grey up to the age's limit, amber stripes for the time past it, on both rows; the list says "Empty · 46 m over".
- **Finer time scale:** a tick every hour, the hour written every 2 (06 08 10 …).
- **Bags last:** under the bags, how long the day's bags keep feed in the pans on the ★ day and the empty time ("20 h 40 m · empty 3 h 20 m"):
  birds eat faster than bags ÷ 24 while feed is there, so the day's bags run out before 24 h; that is normal, where it falls is what counts.
- **Side holes (Air → fans):** the least open area for the fans running (else the minimum air) at the pressure that throws the air to the
  middle: 0.0025 in a ft of house width (Cobb: 0.01 in for every 2 ft, holes on both walls), more in a cold brooding house
  (500 + 27 ft/min a °C inside over outside, UGA), 0.05–0.15 in; area = cfm ÷ (0.6 × 4005 × √in) (UGA 750 cfm a ft² at 0.10 in).
  Shown in inches of water (was Pa). Replaces the "Air inlet" line.
- **Through the pads:** air speed through the pads' face with every tunnel fan on (fans × rated cfm × (1 − derate) ÷ pad area) against the
  most the pads take (350 ft/min 6 in, 225 ft/min 4 in; Ross 2025, UGA), the least pad area, and the house 0.05–0.10 in in tunnel.
  **Open end, no pads:** cfm ÷ 900 ft/min.
- **Pad thickness** in Farm settings beside the pad area (inches, default 6).
- **A feeding in the night saves (18 Dec):** a loading before the day's entry made "Day entry not found"; the day's row is now made for it
  (`FlockRepository.dayRowOrNew`, also for later feedings).
- **Warnings never block:** a time that looks wrong ("after now", "before the first", "too near feeding 2"…) asks in a popup —
  Save anyway / Back — instead of greying out Save.
- **Bags to the heat:** in the loading entry, "to 13:00 heat · 16.0 bags": what lasts from the time set until the no-feed hours start,
  by the flock's speed (feed already in the hopper not counted); one tap puts it in (`OutputData.bagsUntilHeat`).
- **Each feeding's pans under the split:** one line a feeding: hour, bags, ●●●○, "3 on · 1 off", pans open in the house.
- **Short of bags, a night break:** when even night first the hot gap would go past its limit, the night gives up to 2 h at its end
  (`FeedSplit.NIGHT_BREAK_H`): 21 bags at 1.08 an hour → the heat's gap 4 h, the night 33 m.
- **Feed bar pins only show** (the ★ split, the farm's or what was loaded) and move with the entries, not by hand; times are set in the
  feedings table. A finger on the bar reads the hour: "14:20 · Empty · 1 h 20 m of 4 h 31 m · ok to 4 h · house hot", and the ★ stretch
  there. Each empty stretch says how long it may last: the heat's window in the hot hours, the cool hours' limit elsewhere.

## v128 — 2026-12-17 · Split suggested, a clearer feed bar, how hot is hot by weight, the Feed card in groups · no DB change · no sheet change
- **Split suggested (★):** next to Even, "★ 9.0 | 13.5": each feeding still to come gets what the birds eat until the next one (the
  flock's speed), less the empty hours allowed (the hot stretch at this age), never less than a feeding needs to reach the sensor pans,
  in half bags (`OutputData.suggestedShares`, `FeedSplit.pours`). A yellow dot on the bar marks it; one tap sets it. Even stays the
  start, as agreed in v118.
- **Feed bar, calm colours:** blue feed expected, green feed seen, grey empty, amber only for what needs a look (empty too long, hot
  hours, the no-feed window as a dashed amber frame). Under the bar every stretch with its time range and how long:
  "Feeding 1 06:10–14:53 8 h 43 m", "Empty 14:53–17:00 2 h 7 m", … "No feed 13:00–17:00 4 h". The house row: green at target,
  amber hot. The heat strip uses the same colours (outside blue, hot amber).
- **Feed card in groups:** Next feeding, then How much (bags), How (auto/by hand, feedings, split), When (the feedings table, the bar,
  the heat, the hour-by-hour ladder), Where (each line, the pans, the feeder drawing, barricades), Numbers. The second bags slider
  ("glance a pattern") is gone: the bags slider and the split say the same.
- **Heat strip** under "Feed in the pans" / "Slide the times", on the same hours: the house (white; from the sensors' usual hour, dashed
  "house ≈" when worked out from the weather), outside (sky), the target range (green band), and the temperature these birds pant at
  (amber dashed, "hot ≥ x°"). The hot line is the broiler pant index for today's weight (De Baets 2026) turned into °C at each hour's
  humidity: it comes down as the birds grow (about 28.1° at 1 kg, 26.4° at 2 kg, 24.6° at 3 kg at 60 % RH) and with humid air.
  Drawn from day 14; the feedings dodge it from day 21 as before (`HouseDay.hotC`, `OutputData.heatHours`).

## v127 — 2026-12-17 · The research applied: turns at the pan, the heat window by age, the day's empty hours · no DB change · no sheet change
- **Turns at the pan:** a 33 cm pan seats about 14 birds at once (11 at 3.5 kg) and a meal takes 8.4 min (Li 2021, Alves 2024). Each
  feeding whose feed should run out before every bird of a pan had a meal (birds a pan ÷ seats × 8.4 min) shows
  "⚠ empty in 35 m · turns 42 m". The day: hours with feed in the pans against birds a pan × eating minutes (feed ÷ 2.3 g/min,
  at least 70) ÷ (seats × 0.6); short: "⚠ feed in pans 7.5 h · turns 9.8 h". Only shown when short (`PanSpace.firstTurnMin`,
  `feedHoursNeeded`, `OutputData.turns`).
- **Heat window by age:** the longest the pans may stand empty over the hot hours is now 5 h at days 21–27, 6 h at 28–34, 8 h from 35
  (was 6 h from 21). Cool hours unchanged: none in week 1, 2 h to day 9, 4 h after — heavier birds get longer only in heat.
- **The day's empty hours:** more than 8 h empty in all (12 h on days with an 8 h heat window) shows "⚠ pans empty x h in the day".
- **Restart after the heat** stays as built since v109/v111 and matches the research: no feed in the hot stretch, the next feeding
  planned for the first hour after the peak when the house is back at its target (felt temperature), set in the day's times and
  free to slide.

## v126 — 2026-12-17 · Empty times for the feedings to come, alarm switches saved for all phones, research on empty pans / heat / pan turns · DB 31 (migration, keeps data) · new _Farm key alarmsAll
- **Empty time for every feeding:** the feed table showed "≈ empty" only for the feeding loaded now. Each feeding still to come now
  shows when it should run out too, from its planned hour and bags at the flock's eating speed, with feed left from the one before
  carried over (`OutputData.emptyProjected`). A feeding whose pans will not be empty before the next one is loaded shows "—".
- **Save for all phones:** the flock card's ⋮ menu has "Save for all phones" under "Alarms on this phone" / "Alerts on this phone".
  It saves this phone's two switches for the flock in the farm (`farm.alarmsAll`, _Farm key `alarmsAll`); every phone sharing the
  farm takes them once when it next reads the farm (farm watch or opening the farm). After that each phone may change its own again
  until someone saves for all phones again.
- **Research:** reports/Broiler empty pans heat and pan turns.md. The app's empty-pans limits (none in week 1, 2 h to day 9, 4 h after,
  6 h from day 21 in heat) already match it; heavier birds get longer only in heat, never in cool weather.

## v125 — 2026-12-17 · A weighing at any hour (and again the same day) counts the same, every weighing kept, the clock pops up, a maths check · no DB change · no sheet change
- **Weighing at any hour:** every number made from a weight now takes it to the hour of the day's first feeding (else 08:00), later or
  EARLIER (v123 only took later ones back): FCR, FCR with the dead, gains (today, yesterday, the flock book, the sheet report), the feed
  need, the projections and their accuracy, the flock's own curve, the growth forecast, the weeks. The same birds weighed at 05:00,
  12:00, 18:00 or 22:30 give the same FCR, gain, feed need and weight age. The weight shown is the one weighed.
- **Weigh again:** saved weights lock; "Weigh again" opens them for a new weighing at the time now (tap the time to change it), one
  Save. The day's numbers use the last weighing; every weighing stays in the log (Events tab) whole — each sample and its time, not only
  what changed — and the day's weighings are listed under the samples (time · average · birds).
- **Time:** only the time is shown; a tap opens the round clock over the page (sun 00–11, moon 12–23), Save or Cancel. No − / +.
- **Maths check (SanityTest):** live birds, mortality %, FCR by hand, feed a bird, any weighing hour, both weighings kept, the split and
  the day's bags, the ladder's hours, the week's bags and deaths, the units (ft, cfm, ft/min) — all agree.

## v124 — 2026-12-17 · The split moves freely, the Feed card in order, the round clock · no DB change · no sheet change
- **Split slider was held:** a part could not go over one full line × the lines (4 lines × 3.5 = 14.0), so 27 bags in 2 feedings could only be
  13.0 | 14.0 and the handle seemed stuck. A pour over a full line waits in the hopper and runs on as the pans empty (as LineReach already
  reckons), so the cap is gone: each part goes from the least a feeding takes to the rest. The part over a full line is striped, with
  "+x hopper" under it. The end of a drag now saves the parts as dragged.
- **Feed card order:** Next feeding, 1 the day's bags, 2 Auto / By hand and how many feedings, 3 the split (each feeding's bags and pans),
  4 the feedings and their times, then the ladder, the pans and the floor. Before, the split came after the times.
- **Round clock:** a tap on any time (the clock mark) opens a round clock under it: HH : mm on top, the sun for 00–11 and the moon for 12–23,
  12 hours on the ring written 24 h; tap or slide the hour, then the minutes (5 a step). − / + stay. Open at once in the feeding entry.
  Replaces the v123 hour/minute strips.

## v123 — 2026-12-16 · FCR at the hour the feed was eaten by, feedings set ahead + 15 min notice, time strips, alarms/alerts per phone per flock, flock weeks, version shown · no DB change · no sheet change
- **FCR with a weighing later in the day:** the feed entered up to a row (row N = day N−1) is eaten by the day's first feeding. A weighing
  after that hour (first feeding entered, else 08:00) is taken back along the curve to it for FCR, cFCR and the days carried on from it;
  the weight shown stays the one weighed. Before, an evening weighing counted the day's growth without the day's feed (FCR ~4 % low on day 15).
- **Feedings to come can be set:** tap a feeding still to come (today or a day ahead): its time and bags; Save puts the time in the day's
  times and the bags in the split (the last one left: the day's bags). The next feeding's "loaded at" set after now is saved as planned.
- **15 minutes before the next feeding** a notice ("Feeding 2 at 17:30 · Day 15 · 9.0 bags"), only when the farm set the feedings to come,
  only for the next one (`NextFeedNotify`).
- **Time entry:** under − time + an hour strip (00–23) and a minute strip (00–55): tap or slide, any time in two touches (every time field).
- **Flock ⋮ → Alarms on this phone / Alerts on this phone:** per flock, kept on the phone only. Alarms off: the controller alarms don't ring
  here for the farm's running flock. Alerts off: feeding, pans empty, checks, tasks and outside-rise notices are not shown here.
- **Week tab rebuilt:** flock weeks W1 (1–7), W2 (8–14) …; weight at the end, gained (+ g a day), deaths, feed a bird, the week's own FCR
  (feed ÷ kilos grown in the same days), water; com and ideal for the same days; a table of all weeks, tap a row to pick. Before, the
  week's feed and its gain were taken over different days.
- **Version** shown under the farms list (FlockIt v123); versionCode/versionName now follow the release.

## v122 — 2026-12-16 · Feed ladder: the day's feed hour by hour, up in the cool hours and down in the hot ones · no DB change · no sheet change
- **Feed card → Feed ladder** (under the split): one step an hour = the day's bags ÷ 24 × the feed factor of that hour's air. The factor is
  the one the app already uses for the birds (felt − target: −1.5 % a °C from +2 °C, −3.5 % a °C past +8 °C, +1 % a °C below −2 °C, to +10 %).
  The air is the house sensors' (measured hours green, the rest expected from the last days, yellow), else the house worked out from the weather.
- Behind the steps: the sensor °C, the weather's house °C and the target °C. Flat lines: the day's bags ÷ 24 and the ideal.
- The feeding times are lines on it; over each stretch to the next feeding its bags and ▲/▼ against the flat day.
- On top: the ladder's day total against the day's bags (%) and the ideal. Bags | g a bird.
- Under it the formula: "day ÷ 24 × factor = total", and the factor curve with each hour of the day as a dot on it.
- Shown only: the day's bags, the split and the times stay as they were (weight, curves, feeding checks: v97).

## v121 — 2026-12-16 · Bigger numbers, the Feed card in the farm's order, the split shows its bags, feed bars, a week view · no DB change · no sheet change
- **Key numbers bigger:** every number on the Output lines is 22 sp (was 16), its unit 14 sp, so it can be found at a glance.
- **Feed card order:** Next feeding first, then 1 the bags (slider with min, ideal, predicted, com, max), 2 Auto / By hand and 2 × / 3 × / 4 ×,
  3 the feedings table and the times bar, 4 the split. Before: the table, split and times came first and the bags and feedings after them.
- **Split slider:** a thicker bar with each part's bags written in it, next to the handle on each side (2 feedings: 8.6 | 8.6); the handle
  held shows both sides over it. Under each part only its pans (the bags were shown twice).
- **Graphs → Feed a day:** a bar each day: eaten (green) inside the company's outline (lavender), the ideal a blue tick, the days to come
  dashed yellow, the flock's own curve orange dots.
- **Birds: Day | Week.** Week shows the last 7 days up to the day shown: weight gained (two weighings about 7 days apart, put to 7 days),
  deaths and their %, feed per bird and the bags, FCR of the week, water and L a kg of feed — each against the company's and Ross for the
  same days. White: from entries on days before.
- The graphs already overlay present, projected, ideal, company and own on every chart; unchanged.

## v120 — 2026-12-16 · CO₂, ammonia and the flock's water from the birds and the air moved · no DB change · no sheet change
- **Air view:** "CO₂" in ppm (max 3,000) for the air the fans move (the controller's, else the plan's for the hour), and "Water
  breathed out" in L an hour with the flock's heat in kW. CIGR 2002: 10.62 × kg^0.75 W a bird, 2 % less a °C above 20 °C,
  0.185 L CO₂ an hour per W, the water from the latent heat.
- **Ammonia** (Litter view, the litter drawing and Glance) is now what the birds give off on new bedding by age (Wheeler et al.
  2006/2008: none to day 6, 0.25 g a bird a day at day 21, 0.63 at 35) in the air moved; reused litter's figure under it.
  Before: a made-up litter formula.
- Numbers are worked out (yellow), never green; a CO₂ or NH₃ sensor would be the measured one.

## v119 — 2026-12-15 · Weights entered or updated at their own time · no DB change · no sheet change
- **Weight samples have their own time and Save**, like the lifting: "weighed at" (as saved; today now, a past day 08:00 until moved) and
  "Hold to save the weights" under the samples. Saving them leaves mortality, feed and the rest of the page as saved or as typed.
- **Open on a saved, locked day:** the weights can be entered later in the day or corrected without unlocking it; weights saved alone do not
  lock the day.
- **The day's Save** keeps both times: the weighing at "weighed at", the other entries at the time over the Save button ("time, as saved"
  = when they were last saved that day). Moving only "weighed at" and saving moves the weighing's time.

## v118 — 2026-12-15 · Golden feeding times; the day's bags split by the farm on one slider · no DB change · no sheet change
- **The feeding times stay:** worked out once for the day from the flock's eating speed up to yesterday, the usual house and the bags, and
  kept. Loading an hour early or late is entered as it was; Loaded and Empty no longer move the feedings after it. Pans standing empty too
  long still show in red under the feeding.
- **Split:** under the feedings, one bar of the day's bags with a handle between each two feedings (2 feedings one handle, 3 two, 4
  three). Even until moved (the marks), half-bag steps, "Even" puts it back. Under each part its bags and its pans (●●○ = 2 on · 1 off), red
  "too few" below what the lines can feed. Once a feeding is loaded its bags are as loaded and the rest is split. Kept for the day only.
- **Least–most:** a line, a feeding and the day at that many feedings (line 2.2–4.0, feeding 8.9–16.0 on 15 Dec).
- The split replaces the hours-lasted split (5 bags morning, 17 at night) and the "Left today" box. The bags (Ideal / Com / Predicted
  marks on the slider, a tap takes one), the 2 × / 3 × / 4 × chips with ★ and the Loaded / Empty table are as they were.

## v117 — 2026-12-15 · Readings gap said as the sheet shows it; no "Dark" with lights 24 h · no DB change · no sheet change
- **"Controller 21:16 · 16 min" while the controller ran:** the readings had stopped reaching the sheet (the farm PC's Google sign-in
  had run out). The veil, the Controller card and the alarm now say "No readings since 21:16 · 16 min"; "Board not reached" or
  "Controller silent" only when the uploader marked it so. The veil also shows when the uploader's mark is the newest row.
- **"Dark 05:00–05:00"** on the house view with the lights on all day: now "Lights on 24 h".

## v116 — 2026-12-15 · Each feeding its own pans; what is left of the day, picked the farm's way · no DB change · no sheet change
- **"Each line 4.35" into pans set for 2.34:** the pans were set once a day for the smallest feeding, and the plan gave the evening
  feeding the rest of the day's bags (about 5 in the morning, 17 at night: the night is long). Now every feeding has the pans its
  own bags take: the most pans, safe for the birds, with 90 % of it in when the feed reaches the sensor (95 % when that is the only
  safe way); the rest comes from the hopper when the sensor clears. The table shows them under each feeding to come (●●●○ = 3 on ·
  1 off; "too few" in red), and the pans drawing and the farm view show the next feeding's.
- **Left today:** once a feeding is in, a box under the table gives what is left as 1, 2 or 3 more feedings, shared evenly, each
  with its pans, pans on, birds a pan and the hours; red with "needs 8.9" when the lines can't feed the birds with so few bags,
  red when the pans would stand empty too long. A tap picks it; the 2 × / 3 × / 4 × chips are hidden then.
- **What is left is shared evenly** over the feedings still to come (before: by the hours each had to last).
- **The feedings picked stay as many:** the morning's feed lasting past a planned time dropped that feeding and put its bags into
  the next. Now the next comes when the pans run out and the others are spread from it.
- The farm, 15 Dec (684 g, 22.5 planned, 8 loaded at 07:00): 14.5 left: 1 × 14.5 on 3 on · 1 off, 336 pans, 47 a pan; 2 × 7.2 too
  few for the lines (8.9 the least a feeding).
- Carries v114 and v115, finished on 13–14 Dec and not sent before.

## v115 — 2026-12-14 · Feeding entered in the card, no popups; less on the screen · no DB change · no sheet change
- **The feedings are one table** (loaded, bags, empty) with one entry box under it, always out: − and + for the time (5 min) and the bags (half a
  bag), then Save. The box stands at what comes next; a tap on any cell moves it there. Held, − and + go on. The dialog with the clock is gone.
- **Save stores what is shown**, the bags too: untouched they are the plan's, in half bags. (v101–v114 saved no bags until they were typed.)
- **The pans' empty hours** are said in words only past the limit, in red; the bar shows the rest.
- **No clock popup anywhere:** every time in the app is set in place with − and +.
- **Entry:** the time stands over the Save button and the lifting's time over its own; holding saves at once. Unlock is one tap. Removing a
  lifting is asked on its own line, and the after-lifting reminder is a card in the page.
- **Overlaps:** the pans drawing has "hopper" and "sensor" only; the barricade slider's names stand clear of its marks; Glance has four tiles and
  no dots. "To the sensor" moved to More numbers.
- Still dialogs: deleting and closing a batch, the settings, the task and batch forms, ⓘ.

## v114 — 2026-12-13 · The day's total is what was loaded; the bags slider moves only by its knob · no DB change · no sheet change
- **"Yours 18.0" on a day with 10 and 11 loaded:** the number was the Bags to use slider's, never the feedings'. Now, once every feeding of
  the plan (or the plan's bags) is loaded, the line reads **Bags loaded 21.0** with "planned 18.0" under it, and the kg, Feed per bird
  and the mind map's bags are worked out from the loaded bags. Until then the plan stays, with "loaded 10.0" beside it.
- **Glance a pattern** starts at the loaded bags; "yours" is now "planned", and "loaded" stands beside it.
- The pans do not move: they stay as set for the plan.
- **The slider** is set only by a drag that starts on its knob, or by a tap on a name under it. A tap on the line, a swipe across it or a
  drag the page takes over sets nothing.

## v113 — 2026-12-13 · The farm's way of setting the pans: the line's own bags, regular patterns, 90 % in at the sensor · no DB change · no sheet change
- **"Bags to fill 1 line" as entered** (4): with some pans off, the open pans take their share of it. v81–v112 took a worked-out tube (1 bag) off the 4,
  so the pans seemed to take 3: 3 on · 1 off read 8.9 bags for the house where it takes 12. "Pans shut" stays optional: entered, the tube
  is added to every feeding's fill; left empty, it is not used.
- **90 % in at the sensor:** the pattern is the most pans whose fill, with what the birds eat while the line runs, is 90 % of the feeding.
  The rest waits in the hopper and is pulled as the sensor pan empties. Too few pans for the birds that way: up to 95 %.
- **Regular patterns only** (N on · 1 off, 1 on · N off), the pans off spaced evenly. The Spread / Even chips are gone.
- **Birds a pan:** up to 80 for birds to 1 kg (Ross: 45–80, fewer for bigger birds), 65 at 2 kg as before, 45 from 3.5 kg.
- The two feedings are evened out when the smaller one would stop short of the sensor. The day's bags do not change.
- The farm, day 13–14: 1 on · 1 off, 224 pans, 71 birds a pan, from 9.3 bags a feeding.

## v112 — 2026-12-13 · The feed gets to the sensor: spare feed in the pan pattern · no DB change · no sheet change
- Farm, day 13: 10 bags with 3 on · 1 off stopped short of the sensor. Those pans alone take 8.9 bags, and the pattern could be picked with
  nothing to spare (it even allowed 3 % too little). Feed eaten while the line runs was not counted.
- **Now counted** (`domain/LineReach`): the birds eat on the way at 2.5 × the day's even rate, for the minutes of Farm settings' "Feeder move",
  and 15 % of every pour is kept spare. 3 on · 1 off now asks for 10.9 bags; about 9.5 bags get 5 of 8 on, 10 bags 2 on · 1 off.
- One rule for the pan pattern, the number of feedings, the smallest feeding, grown birds' floor plan and the feeder drawing. The day's bags do not change.
- **To the sensor** under "Each line": the bags and kg a line needs for the feed to get to its sensor with these pans on.

## v111 — 2026-12-13 · The no-feed hours marked on the feeding bar · no DB change · no sheet change
- **No feed 13:00–17:00** (the farm, day 13): a hatched window on the feeding bar and its hours under it. It is the peak of the house's heat,
  as long as the pans may stand empty at the age: none in week 1, 2 h to day 9, 4 h from day 10, 6 h from day 21 in panting heat.
- From the sensors of the last 3 days at each hour; today's readings, and the forecast for the hours to come, change an hour only when they
  are at least 0.5 °C past the line, and move the window only when its end shifts by 2 h or more. No sensors: the outside air of the forecast against the target. Neither, or the same heat all day: none.
- The plan's feedings keep out of it; a time slid into it turns red. Pans that run out in it wait for its end. Pans that run out in the warm
  hours before it start it then, when the house is cooler by its end; while the heat still rises they are filled at once.

## v110 — 2026-12-13 · Feeding times and bags from the flock's own eating speed · no DB change · no sheet change
- **Eating speed** (More numbers): bags an hour, from every feeding with its Loaded, bags and Empty in the last 7 days; kept as a multiple of
  the need at the birds' weight, so it grows with them; day and night apart once a night one is seen. None entered: as before.
- **The bags follow the hours** each feeding has to last, not equal parts. The longest gap goes before the end of the house's warm hours
  (the last 3 days'), the rest is shared. The day's bags do not change.
- **Longest gap by age:** none in week 1, 2 h to day 9, 4 h from day 10, 6 h from day 21 while the house is in panting heat (was 2 h, 3 h
  from day 14). Over it: red. From day 14 such a gap no longer counts as hunger in the bags.
- **Empty on every feeding**, with the hour it is expected under it (≈); yesterday's last feeding stands on top until it is entered. The
  "Pans empty?" reminder comes at that hour, night too. Kept in the same sheet column, behind the first one.
- The first feeding moves back to the usual hour by at most an hour a day; earlier when the night's gap would pass the limit.
- The pans are set for the day's smallest feeding and stay so through the day.

## v109 — 2026-12-13 · A feeding due in the heat waits for the cool · no DB change · no sheet change
- **Next feeding:** due while the house is over its target, it waits for the first hour at the target (the blue line under the bar), up to
  the empty-pans limit (2 h, 3 h from day 14). 13 Dec: pans empty 15:10 at 28.9 °C, target 25.9: now 17:00, it said "Now".
- No hour at the target that soon: the end of the limit when the house is at least 0.5 °C cooler by then; while the heat is still rising
  (pans empty 11:30) it stays "Now". The same for the second, third and fourth feeding of the plan. The bags do not change.

## v108 — 2026-12-13 · Green only for today's entries · no DB change · no sheet change
- **Green = entered on the day shown, or the controller's reading at the time shown.** A value from a day before, and the batch's facts
  (placed, received, stock, barricades as set, light), are white (`ValueKind.EARLIER`).
- **Birds, before the day's entry:** the projection leads (yellow), the last value entered stands under it with its day ("day 12 · 398.9").
  After the entry it is as before: the entry in green, its projection under it.
- The arrow and the bar compare the day's own number: before the entry they set yesterday's weight against today's company weight.
- Flock book: the row of a day whose deaths are not in shows its carried counts white and its deaths blank (was a green 0).

## v107 — 2026-12-13 · Glance a pan pattern for any bags; the whole house's air on the sensors' own readings · no DB change · no sheet change
- **Glance a pattern** (Feed, under the pans): a slider over the bags that changes nothing in the day's plan. For those bags, 2 ×, 3 × and
  4 × each show their pattern, pans on, bags a feeding and birds a pan; red when not good. Green on the line: from the fewest bags that
  are good with the picked number of feedings (min safe) to the most these birds take (max safe). It starts at the day's bags; tap
  ideal, predicted, com or yours to start there. Each number of feedings has its own min.
- **House air** (was "House heat map"): the whole house from a corner at its true proportions (was: its side, stretched), two fingers to
  zoom. Temp, Humidity, Litter, Density; a slider over the day's readings and ▶. The fans by number as the controller runs them, with
  their timer; the air drawn from the pads to the fans at its own speed (times 20); outside → front → middle → fans in °C and % RH.
- **Every sensor that reads is shown.** H1 was missing: the farm's setup had no line for it; now it stands mid-house with ⚠ until its
  place is set in Batch settings. A listed probe that is silent no longer hides one that reads on another wire.
- **Real data:** the house map took only the controller's average; now the air goes through each probe's own reading (T1 and T3), and
  the humidity is H1's water in air of the temperature at each place. Between the sensors a straight line; the ends are worked out.
  The same map feeds the farm window. Litter and density stay worked out (birds, weight, barricades, air).
- With a controller the second house drawing in the Air card is gone (it had posts "where sensors would stand").

## v106 — 2026-12-13 · The day's feed rebuilt from the ground up; times that stay put; pans on every chip · no DB change · no sheet change
- **Bags to use = live birds × what a bird of the flock's weight eats × the farm's factor**, nothing on top (`domain/FeedNeed`). Gone: hold
  yesterday's bags, +15 % a day at most, +5 / +10 % after an empty pan, the 5 % margin. They hung today's bags on yesterday's: 13 Dec
  was given 16.1, 21 and 18.4 bags for the same birds. Now 19.1 before the weighing.
  - Weight: all the weighings along the breed's growth, not the last one alone. A weighing 5 % off moves the bags by under 1.
  - Eats at that weight: the middle of Ross 308 AP and Cobb500 2022.
  - Farm factor (0.85–1.15): feed poured ÷ those curves, from the curves, the farm's earlier batches at the same weight, and the last 7
    days added up, each by how sure it is. Feeding checks count in their direction only. "More numbers" shows the three.
  - Replayed on September (days 5–33): the bags changed by +1 to +15 % from one day to the next (v105: −31 to +48 %); against the next
    3 days' feed 10.9 % off (v105: 12.8 %). On November so far it asks for more than was poured: 12.0 % off (v105: 8.3 %).
- **Min and max** are the breeds' curves at the flock's weight, 15 % either side (they were of the age). The marks stand in the order of
  their bags, min and max with them.
- **Feeding times stay put through the day:** they rest on the last 3 days' house at each hour. They moved with each controller
  reading and forecast. The usual first feeding is the middle of the last 7 loadings (3 before).
- **2 ×, 3 ×, 4 × all show pans on** (384, 224, 152), red when the pans are crowded, too far or short of feed. 3 × and 4 × showed
  birds a pan beside the pans of 2 ×.
- What the birds have eaten so far is worked out from the same number (it had a forecast of its own).

## v105 — 2026-12-13 · The bags after a feeding check count the real second feeding · no DB change · no sheet change
- **Hours the pans stood empty** run to the second feeding as it was loaded (12 Dec: empty 15:50, fed 18:30 = 2 h 40 m, +5 %). They ran to
  the plan's 12 h after the first (4 h 40 m, +10 % and no limit on the rise): 13 Dec asked for 21 bags, now 18.4.
- **Yesterday's bags** are the feedings as loaded (8 + 8 = 16) until the morning's entry; it was the day before's 14.
- Checked day by day (13 Dec): the company chart, the Ross 308 AP and Cobb500 2022 tables against the breeders' PDFs, and the bags by hand.

## v104 — 2026-12-13 · Commercial feed on its right day again · no DB change · no sheet change
- **Commercial feed:** day 12 shows the chart's 75 g, 19.8 bags (v99 to v103: 66 g, 17.4). The chart's day N is a bird after N days of
  feed, and the arrival day is its day 1: 13 g eaten and 50 g at its end, and the farm's chicks weighed 54 g one day after they came.
  Yesterday's feed, the company's total feed, the feed chart, the own curve and the sheet's reports move with it; the company's total
  feed now adds up to the one its FCR is made from (466 g on day 12).
- Commercial weight, FCR, cFCR and deaths keep the day's own row: they are read in the morning. The recommended bags do not use the chart.

## v103 — 2026-12-12 · How long the feed lasted, in words · no DB change · no sheet change
- **"lasted 7 h 20 m"** under Empty and in its dialog, "in 4 h 30 m" for the next feeding. Written as 7:20 h (and 19:20 h for the wrong
  entry) it was read as the time of the next feeding.

## v102 — 2026-12-12 · The Feed card opens with the next feeding; lights never off; every feeding entered · no DB change · no sheet change
- **Next feeding first:** the time (or "Now"), its bags and kg, on top of the Feed card. Under it a row for each feeding with its own
  Loaded button, and Empty on the first. A later feeding is kept with its bags in the day's Feedings; tap a green row to correct it.
- **One bar for the day** with the times to slide: feed in the pans (green seen, yellow expected), pans empty (red), hot hours, now. The
  temperature lines are off it (they are in Air). Then the bags, then how they are given, then the pans and the barricades. The feed
  numbers that do not go with the floor open with "More numbers". The running bag counter under the house drawing is gone.
- **Lights never off** (the farm, 12 Dec): feedings are spread over 24 h from the farm's usual first feeding (the middle of the last 3
  days' loadings, else 06:00), the last by 23:00. The eating, the hunger, the clock and the feeding check count 24 h: 2 feedings are 12 h
  apart (they were 9 h), so pans eaten in 7:20 h now count as empty early. Air shows 24 h beside the programme's ideal.
- **Feeding times by the target temperature:** a feeding moves to the hour nearby with the house (measured, or expected from the last 3
  days and the outside to come) nearest the controller's target over the 3 h it is digested in: up to 2 h earlier, or later. The hours at target are
  marked blue under the bar; the house and its target stand in the Next feeding box. The bags do not change.
- **Pans empty, clamped:** no planned feeding waits more than 2 h (3 h from day 14) after the pans run empty, for a cooler hour either. Tomorrow's first
  feeding moves earlier (not before 04:00) when tonight's feed runs out long before it. A pin stops sliding where the pans would be empty over 4 h.
- **A time that can't be is not taken:** 03:50 was saved for 15:50 (the dial had 24 h only). The dial follows the phone (am/pm or 24 h),
  shows the time and how long the feed lasted, and does not save a time after now. One already saved is marked ⚠, not used, and opens on the right one.
- **Pans seen empty before the farm's own slid time:** the next feeding is due then; a time slid on the same day stays.

## v101 — 2026-12-12 · Bags with Loaded and Empty, their pins on the day plan, the day runs from the real loading · no DB change · no sheet change
- **Bags poured:** Loaded and Empty also ask about how many bags the first feeding took (− / + half bags from the plan's number, or
  typed). Left alone, nothing is saved. Empty asks once a loading time is set. Kept in the day's Feedings ("05:40=8.5"), already in the sheet.
- **Loaded and empty pins** on the day plan, with the hours the feed was in the pans (green) and the pans-empty hours from what was seen.
- **The day follows the real loading:** the next feedings are due when the birds have eaten what was poured, counted from then, or when
  the pans were seen empty; they share the bags that are left ("Next feeding"). The same on the day clock, the farm views, the walks
  and the hunger. Feeding times the farm slid itself stay. The day's bags do not change.
- The "Pans empty?" reminder is no longer set again when Loaded is corrected after Empty was entered.

## v100 — 2026-12-12 · The number of pans on the feeding plan · no DB change · no sheet change
- **Pans on, the whole house:** on each feeding choice (★ 320 pans; it said only "5 of 7 on") and under the pans drawing, beside the pans on a line.

## v99 — 2026-12-12 · Slide the feeding times, long gaps marked; the company chart by its own day · no DB change · no sheet change
- **Feeding times are pins** on the day plan: slide them in 15 min steps (in the light, an hour apart at least). They are kept for
  every day on the phone while as many feedings are picked; ★ with the plan's times takes them back.
- **Pans empty:** the hours the pans would stand empty are drawn red on the day line and counted in the box of the feeding they
  wait for. ⚠ and red over the limit (2 h, 3 h from day 14), amber under it.
- **Company chart one day ahead:** flock day 12 now reads the chart's day 12 (66 g, 17.4 bags; it showed day 13's 75 g, 19.8). The
  same for yesterday's feed, the company's total feed, the feed chart, the own curve, deaths and the sheet's reports. Weight, FCR and cFCR already read the day's own row. The predicted bags do not use it.
- The feeding check counts to the farm's own second feeding when the pins are set.

## v98 — 2026-12-12 · The day plan: when to feed, from your own house · no DB change · no sheet change
- **Feeding times follow the birds:** the first at lights on, each next one when the birds have eaten the one before. 2 feedings
  are at 05:15 and 14:15 (they were at 05:15 and 20:30, 15 hours apart); 3 at 05:15, 10:30 and 17:45.
- **Day plan** on the Feed card, under the pans: the house measured so far and expected for the rest of the day, the outside, the
  dark, the hot hours, and each feeding with its time and bags.
- **Expected house:** the last 3 days' readings at that hour, the outside to come, and how far today runs off them (`HouseDay`).
  On 6–11 December the day's peak was within about 1 °C.
- **Hot hours** (from day 21): the hours the birds would pant in at their weight, in the farm's own house. A feeding in them waits
  until they are over if the pans stay empty no more than 3 h, else it goes before them. The bags do not change.
- **Pans empty early** counts from the real time between feedings (9 h for 2, 6 h for 3). It took 12 h and 8 h, so pans eaten on
  time could add 5 %. With no feedings picked it counts 4 × in week 1 and 2 × after (before: always 3 ×).

## v97 — 2026-12-12 · The bags on weight and the ideal curves only · no DB change · no sheet change
- **Heat no longer changes the bags** (predicted, min or max): not from the house sensors (it did from day 21) and not from the
  weather switch. It is not confirmed on this farm. The bags come from the weight, the Ross and Cobb tables and the farm's own
  feeding checks. "Feed for the heat" is still shown, with its ⚠. Feeding times still keep clear of the hot hours.

## v96 — 2026-12-12 · Your own bags on a slider, with the pans for them; four rules from the biology review · no DB change · no sheet change
- **Bags to use is a slider** from the age's min to max with ideal, com and predicted marked on it. Drag to any half bag, or tap
  a name for exactly its number. The bags a feeding and a line, the pans on and off, the birds a pan and the times sit right
  under it and follow the finger. What is set is kept for that day on the phone; the next day starts at the predicted.
  Auto / By hand, the feedings and Spread / Even stay as picked.
- **Feed trim − / + / Save is gone.** A trim saved earlier no longer changes anything (the column stays in the database and the sheet).
- **Birds a pan** over the pan drawing: blue to the ideal 45, white to the limit of 65, red over it.
- **Humidity in the heat rule (from day 21):** the broiler index, 0.85 × air + 0.15 × wet bulb (Tao and Xin 2003, De Baets 2026),
  instead of 0.15 °C a percent. 80 % humidity at the set temperature takes off under 1 % of the feed, not 4 %.
- **Light:** 18 h until 3 days before lifting, then 23 h. It rose over the last week.
- **Pans empty:** from day 14 the +5 % comes after 3 h, not 2 h. The 4 h alarm is unchanged.

## v95 — 2026-12-12 · The bags rise with the birds, ideal curves on the breeders' tables, no crowded pan, the by-hand sign · no DB change · no sheet change
- **Bags stuck at 14 (the running batch, day 11; the birds needed about 15.5):** the v93 rule "no rise while the feed to
  date is over 1.05 × the weight's" is gone. Feed given in past days never holds today's; "Feed for weight" only warns, and
  a day not entered yet is no longer counted as a day without feed. At most 5 % is poured over the need (was up to about
  8 %) unless a check shows the pans empty early. The same batch, day 11: 16.1.
- **Ideal curves:**
  - Cobb: Cobb500 2022, day by day to day 56 (an older Cobb's weekly points before; 7 % light at day 42).
  - Ross: one table (Ross 308 AP 2022) for the ideal lines and the feed plan; the plan had its own Ross 308 copy.
  - House temperature: Aviagen's 50 % RH column; days 12–27 were 0.3–0.8 °C under it. The controller's SET and HEAT follow.
  - Light: 24 h the first day, 23 h to day 5, then 18 h in one step at 130–180 g (Cobb). Before, it slid down from day 2.
  - Barricades: the ideal from day 11 is the whole house until birds are lifted. It was the floor at the most density, 60 ft
    for the whole flock on day 12.
  - Checked and left: humidity, air speed, 7-day deaths, water to feed. Not confirmed: O159. Nipple height has the ⚠.
- **No crowded pan:** 65 birds a pan at most (45 from 3.5 kg), 5 % over taken; it was up to 160 for chicks. An auto feeding
  over it is not safe and its chip says so ("97 a pan").
- **By hand:** the pour is shared by the trays on the floor and the pans, at least 0.3 kg in each; ★ is as often as the age
  wants with no feeder crowded. The running batch: days 1–7 by hand 4 ×, 40–60 chicks a pan or tray; from day 8 the lines
  2 ×, 35–67.
- **"Manual feeding preferred"** is back under the bags line, whenever no auto feeding (2, 3 or 4 ×) is safe, or the farm
  picked one that is not.

## v94 — 2026-12-11 · "Feedings and pans" card taken off
- The Feed card no longer shows the "Feedings and pans" chart and its limit lines (max feedings, walk, birds a pan,
  least to fill a line, least a feeding, a feeding a line). The feedings chips (★ the plan's pick), the pans strip, the
  pour table and the Pans / Walk to feed lines stay. FeedPlanChart deleted; V82Test checks it is gone.
- No DB bump.

## v93 — 2026-12-11 · Feeding check (loaded / empty), water, and a feed plan that cannot confirm itself
- **Feeding check** on the Feed card, once a day, for the first feeding: two buttons, **Loaded** and **Empty**. Each opens a
  time picker set to now; any time (earlier or later) can be saved; Empty also has **Not empty** (still feed in the pans at
  the next feeding) and Clear. The time it took shows beside them. Saving Loaded sets a "Pans empty?" reminder 3 h later
  (Snooze 30 min); saving Empty takes it away.
- **Water (L)** in the day entry, under the feed used yesterday (same rule: the entry holds yesterday's water).
- **The feed plan (domain/FeedDecision, from the research report "Robust feed decisions under error")** replaces the old one
  (company chart corrected by the bags entered, which could only confirm whatever was poured — O149):
  - need = birds (mid-day) × what birds of the flock's weight eat by tonight (midpoint of Ross 308 and Cobb500 2022 tables,
    domain FeedReference) × the flock's own appetite × heat × the farm's trim; a margin of 0.67 of its error on top;
  - the appetite is learned ONLY from days with a feeding check: eaten on time (≤ 2 h empty before the next feeding) = a
    reading; empty earlier = "would eat more"; Not empty = "ate less"; wild entries (> 5 SD) left out;
  - pans empty 2–4 h early → +5 % next day; > 4 h → +10 % and no rise cap;
  - the pour falls below the last one only after 3 days running of Not empty, 5 % a day at most; otherwise it holds;
  - it rises 15 % a day at most, and not at all while feed poured to date is > 5 % above what birds eat to reach the
    flock's weight, unless a check shows pans empty early;
  - heat: from day 21 only, −1.4 % a °C the house ran above its target (controller readings, T + 0.15 × (RH − 60)).
  - The age's span (ideal × 0.85–1.25) stays the outer bound; company and ideal stay as references.
- Feed card: Bags to use shows need, pour (whole bags), held / −5 % / +15 % max / +% pans empty; new lines Need per bird
  (Ross, Cobb, weight by tonight), Appetite (checked days, last 3 checks), Feed for weight (×, ok / check pans / waste?),
  Water : feed (yesterday, low when under 0.85 of the flock's recent ratio).
- DailyData gets three columns: FeedLoadedAt, PansEmptyAt, WaterL (one tidy rewrite of the tab on the next sync, no snapshot).
  A time typed into the sheet by hand (a day fraction) is read back as HH:mm.
- **DB bump 29 → 30 by migration**: the three columns are added in place; nothing is cleared or re-pulled.

## v92 — 2026-12-11 · The v91 check now really catches the 29 sheets
- v91 looked for "upgraded from 0" as the text "0", but the phone reads the sheet's number 0 as "0.0", so on the phone
  the check never matched and the sheets stayed (some even re-listed). Now compared as a number (FarmCheck.upgradedFromZero),
  in the farm check and in the write guard. Tests use the value as the phone reads it.
- No DB bump.

## v91 — 2026-12-11 · The app never writes into a sheet that isn't a FlockIt farm; the 29 changed sheets leave the list
- Found (read-only check of Drive, 11 Dec): on 9 Dec 17:19–19:58 the sheet upgrade wrote FlockIt's tabs (_Meta, _Farm,
  _Config, _FeedTypes, Flocks, DailyData, Tasks, FeedLedger, DailySummary, Computed, Projections, Formulas, ActivityLog)
  into 29 of the user's own spreadsheets that sat in the farm list (layout, vim_cheatSheet, RoI, INBP Guest List — not
  the user's —, BOMs, Untitled spreadsheets…). Their own tabs stayed; no copies were made. From then on they carried the
  FlockIt mark, so every check called them farms — even after a reinstall.
- The upgrade, the repair and every save first ask whether the file is a FlockIt sheet (SheetSchema.isFlockItFile):
  its _Meta says FlockIt, or (older farms) it has its own flock rows. A sheet marked "upgraded from schema 0" with no flock
  and no day is the old mistake, not a farm. Nothing is written into anything else.
- The farm check: "upgraded from schema 0" and no "FlockIt" in the Drive name → not a farm (Drive name unknown: no flock
  on this phone → not a farm). They leave the phone and the farm index on the next refresh.
- No DB bump.

## v90 — 2026-12-10 · Other spreadsheets leave the farm list whatever Google answers; fewer reads
- The farm check on a refresh: any answer that is not a clear yes or no (read limit, timeout, refused, server fault, no
  network mid-check) now decides by the name, as the read limit already did in v87 — a spreadsheet without "FlockIt" in
  its Drive name and with no batch on this phone is taken off the list (Drive itself untouched). Before, those answers
  kept it listed for ever, so the 30-odd other sheets (KGF, layout, Untitled spreadsheet…) stayed.
- A Sheets read refused for the per-minute read limit (60 a minute for the account, shared with the desktop uploader) is
  no longer asked again after 1, 2 and 4 s: each try counted against the same minute and kept the limit used up (seen
  10 Dec: refused for about a minute at a time). Busy (503) and write refusals are still retried.
- A full refresh reads each farm once: the index and the Drive search each pulled every farm (two full reads of each).
- No DB bump.

## v89 — 2026-12-10 · The farm's units everywhere: feet, ft², ft/min, cfm, inches (no metres, no pounds)
- Walk to feed and to water, the walk limits and the walk drawings (scale bar 1 ft): **ft** (were m).
- Stocking density, crowding density, the flock book column, the density alert, the floor plan and the house map:
  **kg/ft²** (were kg/m²; Farm settings already took kg/ft²). The house map's heat layer: W/ft².
- Air: the controller's air and the minimum air **cfm** (were m³/h); the air inlet **ft² open** and its air speed
  **ft/min** (were m² and m/s).
- Litter depth and bedding, and the litter drawing: **in** (were cm). The nipple drawing no longer shows cm under inches.
- Feeder line height check: pan lip to the breast in **in**, raised each inch (was each 2 cm). Pan lip height in Farm
  settings typed in **in** (kept in cm for the models, converted on save).
- Sensor height in the batch settings and the heat-map table: **ft** (was m).
- The explanations (ⓘ) in feet, inches, ft/min and kg/ft².
- The models still work in SI inside; only what is shown and typed changed. The sheet keeps its columns as they are.

## v88 — 2026-12-10 · Feed trim as − / + / Save on the Feed card; probes set in their own small section
- **Feed trim** (Feed card, under Bags to use): − and + move it 1 % at a time (−30 … +30), Save keeps it until it is
  changed again; the bags, the plan and the pans follow it. It left Farm settings (which keeps Growth trim and goals).
- **Probes**: the heat map is only a view now — touching the drawing or the chips changes nothing. "▸ Probes" under it
  opens a small section: each probe's on / off, its length along the house on a slider (5 ft steps; always at
  mid-width), its height typed in metres; nothing changes until Save.

## v88 — 2026-12-10 · Sensors set in the batch settings; feed trim as − / + / Save on the Feed card
- **Batch settings** (Batches → a batch's ⋮ → Batch settings): how many temperature sensors and how many humidity sensors
  (− / +), and each one on / off, its length along the house (ft) and its height (m), typed in; nothing changes until
  Save. T1–T8 are the controller's T1–T8 columns; H1 is its Humidity column (H2 and on have no column yet: "—").
  More adds the lowest number not listed; fewer drops the ones switched off first. Kept in the farm's sensorSetup (the
  v86 list reads as temperature sensors): no sheet layout change, no database change.
- **The heat map is a view only:** no tapping, no sliders, no settings on it. It draws the temperature sensors listed
  (with none listed, every probe that reads); the table under it adds the humidity sensors.
- **Feed trim** (Feed card, under Bags to use): − and + move it 1 % at a time (−30 … +30), Save keeps it until changed;
  the bags, the plan and the pans follow it. It left Farm settings (which keeps Growth trim and goals).
- Fixed: an empty sensor list no longer stops the heat map.

## v87 — 2026-12-10 · The stray spreadsheets leave even with Google's read limit used up
- **Why v85 didn't clear them:** Google's per-minute read limit for the account was still used up (checked 10 Dec: the
  farm sheet answered, two of the strays answered 429). v85 then answered "not known" and kept every stray.
- **Now:** when a sheet can't be read, its Drive name decides (Drive has its own, larger limit): FlockIt names every farm
  sheet "FlockIt - <farm>", so a spreadsheet without "FlockIt" in its name and with no flock on this phone is no farm —
  dropped from the phone and the farm index on the next refresh. Nothing on Drive is touched. A farm renamed by hand keeps
  its flocks here, so it stays. Fewer strays → fewer reads → the limit recovers.

## v86 — 2026-12-10 · Today's checks (after the entry, at midday, by age), the house's temperature probes with a heat map, feed and growth trims, goals by day · **DB bump (29, migrated in place: nothing cleared)** · _Farm gains four keys
- **Today's checks** (Birds, under Needs attention): what is due by the birds' age — nipple line height (each whole inch
  of the age's height), nipple line pressure (each inch of water column), the feeder line (pan lip to the birds' breast,
  each 2 cm once past the lip), the brooding length (the birds need 5 ft or more than they have: "open to N ft"),
  flushing the nipple lines (every day the first week, then every third day), raking (every third day from day 8, every
  day when the litter is wetter than 30 %) — each its sign, what to do, its number and Done (kept on the phone). The
  rules by age are farm practice: ⚠.
- **Sent to the phone:** after the day's entry is saved — weight (under the company by 10 %, under the goal by 5 %),
  mortality, deaths today, FCR, CV, density, feed, and the checks due today; once at midday (12:00–14:00) — air, litter,
  gas, and the checks not yet done. Only the important ones (level 2 and over).
- **Temperature probes T1–T8** (the controller sends each; today only T3 reads): a chip each — tap turns it on or off; the
  probe on is placed by a tap on the house's side (length, 5 ft steps; height, 0.1 m); always at mid-width. The house's
  side coloured between the probes (inverse distance weighting; height counts 30 ft a metre), one continuous scale from
  3 °C under the day's least to 3 °C over its most, at the time on the rail or played through the day (▶). Under it each
  probe: ft, m, now, low, high. A probe not set is on when it reads, spread along the house at 0.5 m.
- **Feed trim and growth trim** (Farm settings → Trims and goals, −30 to +30 %): the feed trim moves the day's feed and its
  age limits (shown on Bags to use: "trim +5 %"); the growth trim makes the weight goal (the company curve × the trim).
- **Goals by day:** rows of day, weight (g) and cFCR; between them a straight line. "goal" beside com and ideal on the
  Weight and cFCR lines; weight 5 % under the goal is an alert after the entry.

## v85 — 2026-12-10 · Every spreadsheet in Drive listed as a farm, and Google's read quota used up — fixed · no DB change · no sheet change
- **What the farm list showed:** about 40 of the account's own spreadsheets ("Linux Tutorial", "vim_cheatSheet", BOMs…)
  as farms. **How they came in:** the farm check answered "a farm" whenever the Google token was not ready at that moment,
  so one refresh let every sheet of the Drive search in; the phone then wrote them all into the account's farm index, so
  they came back on every phone. **Why v84 did not clear them:** every refresh read each of the 40 sheets several times
  (the check and a full load of each), Google's limit of read requests a minute (for the phone and the PC uploader
  together) ran out ("Quota exceeded … Read requests per minute per user"), and v84 took a refused read as "not known" —
  so the strays stayed and kept using up the quota, the real farm's loads and the uploader's sends included.
- **Fixed:** not signed in is never "a farm"; the Drive search lists only sheets named FlockIt; the check asks Drive first
  (its own, larger quota) and then reads ONE small range (the _Meta tab: none means no farm); each sheet is checked once a
  run; when Google says the quota is used up the checks stop for a minute; an index entry not yet checked is neither
  added nor loaded. The strays leave on the first refreshes (some each minute if the quota is short) and do not come back.
  Nothing on Drive is touched.

## v84 — 2026-12-10 · Only farm sheets are farms; the lows; the air inlet; feed for the heat; ⚠ on numbers not confirmed · no DB change · no sheet change
- **Other things from Drive listed as farms (fixed at the root):** a farm came in three ways — the account's index, the Drive
  search, a link — and the index took any id without a look, and every phone wrote its farm list back to the index, so a
  stray id came back on every phone and every refresh. Now one check decides for all three ways ([FarmCheck]): the id must
  open as a spreadsheet, carry the FlockIt marker (or the farm tabs of older builds) and not be a backup or a pre-repair
  copy. A folder, a file, another spreadsheet or a copy is dropped from the phone and marked gone in the index; nothing on
  Drive is touched. Offline or without access nothing changes. The Drive search reads every page (it stopped at 100).
- **The lows:** the air readout shows low · avg · high for the house and the outside (sensor and GPS); the flock book has
  House lo °C, House lo %, Out lo °C and Out lo % beside the highs (red under the day's least).
- **Air inlet:** the inlets' open area for the fans running at the house's pressure (entered, else 22.5 Pa), with the
  area for the minimum air: speed through an opening = 0.6 × √(2 × pressure ÷ 1.2), area = air ÷ speed (22.5 Pa → 3.7 m/s).
- **Feed for the heat:** a line under Feed per bird — the plan's grams × the day's feed effect of the house air (the
  forecast, else the season's typical day), with com and ideal, the change in % and the house at the hottest hour.
- **⚠ before a number not confirmed** (its rule or reference not published or measured on the farm): walk to feed, pans,
  feed for the heat, air inlet, feeder trays, feed paper, foot temperature, breast height — one list for every card.

## v83 — 2026-12-05 · The farm picks the feedings — auto or by hand, 2, 3 or 4 times a day — and spread or even pans · no DB change · no sheet change
- **Why 4 × with "3 of 7 on" on day 5:** v82 took as many feedings as the age wanted (4 in days 4–7, a rule of thumb, not
  published), and the same bags over 4 feedings fill a quarter of the pans each time. On the fixture flock, day 5, floor
  0–200 ft: 2 × fills 68 pans a line (7 on · 1 off, 57 birds a pan, walk 1.67 m), 3 × 45 (4 of 7 on), 4 × 34 (3 of 7 on,
  114 a pan). The bags never change with the feedings or the barricades: pans × feedings stays the same.
- **The farm picks, the plan follows:** three rows on the feed card — Auto / By hand (with their signs), 2 × / 3 × / 4 ×
  (each with the pans it opens, or why the auto feeder can't), Spread / Even. The pick is kept on the phone for the flock,
  day after day, and the drawings, pans, walk, day clock and the house view all follow it. By hand is offered 2, 3 and 4
  times too (it was as often as the age wanted).
- **★ the plan's own pick** (used until the farm picks): the safe auto option with the most pans on; with no safe auto
  option (the first days, the lines too far apart), by hand.
- **Even pans:** only All on, "N on · 1 off" and "1 on · N off", easy to set along a line. Day 5, 0–200 ft: 2 × 7 on · 1 off
  (68), 3 × 1 on · 1 off (39), 4 × 1 on · 2 off (26). Spread keeps every share up to 8 pans a repeat ("3 of 7 on" = 3 pans
  on in every 7, spread). Grown birds' floor plan keeps to even series too when Even is picked.

## v82 — 2026-12-04 · The feed plan from first principles: shut pans spread, the walk by age, auto and by hand side by side, the plan chart, hand and auto signs · no DB change · no sheet change
- **Why "3 on · 2 off" and 2 feedings on day 4:** only nine series were tried (the shares jumped 67 % → 60 % → 50 %), the
  shut pans of a series sat together (two shut in a row) and the pick went by how well the pour matched one of the nine,
  which favoured 2 feedings by chance. Fixed at the root:
  - **Shut pans spread** through the repeat (3 of 5 is on · off · on · off · on): the walk is the shortest the share allows.
    Every series up to 8 pans a repeat is tried (24 shares, not 9).
  - **The walk by the bird's age:** 1.5 m to day 3, 2.5 m to day 10, 3 m after (it was 2 m for every age). Half the gap
    between feeder lines (9.75 ft → 1.49 m) is already past a chick's 1.5 m, so in days 0–3 the lines cannot reach every
    chick: by hand, with trays and paper.
  - **The pick:** a safe option with as many feedings as the age wants (never past them), then the most pans. The day's
    bags stay the bags the birds need — never cut to fit the pans.
  - Fixture flock, day 4: auto feeder 4 ×, 3 of 7 pans on (28 a line), walk 1.87 m, 138 birds a pan; days 2–3 by hand.
- **Auto and by hand both offered:** 2 ×, 3 ×, 4 × by the auto feeder and by hand as often as the age wants, each chip
  with its sign (a scoop over a pan; the hopper, tube and pans); the plan's pick is marked ★, an auto option that is not
  safe says why ("too far", "too few bags"). Under the bags line: "Manual feeding preferred" or "Auto feeder" with its sign.
- **Feedings and pans chart** (young flock): across the feedings, up the pans open a line. The bags curve (pans × feedings
  = what the day's bags fill), the floor's pans, the fewest pans for birds a pan and for the walk, the age's feedings, the
  safe area shaded, the most feedings the bags carry marked, the options as dots (tap picks). Over it: the walk limit,
  birds a pan max, the least feed that fills a line (tube + the fewest safe pans), the least a feeding, the pour.

## v81 — 2026-12-04 · The feed from the hopper to the sensor with the bags counted down, the tube in the pans' sums, one air plot, a plainer accuracy card, the days ahead · no DB change · no sheet change
- **The feeding drawn:** the feed always leaves the hopper and runs the whole tube to the sensor at the line's end (by hand
  too — it no longer starts at the first barricade). Under the drawing the day's bags count down as the lines fill, a bag
  emptying beside them ("4.9 bags of 6.7 · feeding 1/2"), feeding after feeding.
- **The sums checked — one fixed:** a line's tube (hopper to sensor) was taken as empty when the farm had not entered it,
  so each pan was taken to hold a share of the tube's feed (1.3 kg where it holds about 1.0). Now an unentered tube is
  worked out from the line's length (290 ft ≈ 1.06 bags), and a pan holds the line's fill less the tube. The tube stays
  full between feedings, so it is no longer taken off every feeding (O137): its fill is poured once. The rest checked
  and right: each feeding × feedings = the day's bags, each line × lines = a feeding, kg in a pan = what its birds eat
  in a feeding. On the farm fixture, day 3: 0.84 bags a line fill 49 pans → 4 on · 1 off, 45 a line; from day 7 the lines.
- **Barricade sliders** right under the drawing; the pour table and the pans after them. The pans drawing always shows the
  line (hopper, tube, sensor); "on" and "off" under the first of each only.
- **Air chart, one plot:** Temperature and Humidity are toggles (both on: °C left axis, % right, humidity dotted), Sensor
  and GPS too (more sensors will join as toggles). No slider: tap or drag on the plot to read, two fingers to zoom, as the
  other graphs.
- **Projected vs entered, plain:** the day read as Projected · Entered · Off (green within 5 %, amber within 10 %, red
  beyond); Hit over 7 days and the flock (100 − the average miss) with a bar; one chart, entered dots with the projection's
  line (and the own curve) through them, the gap each day in its colour. The scatter and the error table are gone.
- **Feed store:** In store, Used, Received — in that order.
- **Days ahead:** the day bar reaches the planned harvest age (it stopped at tomorrow since v56).

## v80 — 2026-12-03 · The "Needs attention" card drawn · no DB change · no sheet change
- **Alerts drawn, not plain text:** each one is its sign with a ring pulsing in the alert's colour, a short name and what to
  do (red), and its number; under it a bar from the reference (company, cap, ideal, critical, zero) to the number, the
  gap swept in again and again. Mortality, deaths today, weight, FCR, CV, density, feed eaten, feed stock, godown,
  ammonia and CO₂. An alert without a number shows its sign, name and what to do.

## v79 — 2026-12-03 · The pans drawn, the feed run to the sensor, birds walking to feed and water, Feed before Air, Lifting after Water · no DB change · no sheet change
- **Pans drawn:** under the pour a short drawing of one line — the hopper, the first pans of the floor in the pattern (on
  filled, off crossed, "on"/"off" under the first repeat), the last barricade with its foot, the tube on to the sensor
  pan at the line's end. Under it "28 on a line" and the pans in the floor (56 pans in 0–147 ft). By hand: no hopper,
  no tube, "by hand". Bigger type; Times on their own with each time in a box, well apart from the pans.
- **The feeding on the farm view:** by the line the feed now runs the whole tube from the hopper, past the shut pans and
  the barricade, to the sensor pan at the far end, which fills last (the motor stops there). By hand there is no feed in
  the tube: a marker walks the floor between the barricades and the open pans fill.
- **Walk to feed and water:** the floor drawing is alive — birds walk from their spots to the nearest open pan (tray,
  nipple, drinker) and back; green near (within the ideal), amber far (within the most), red too far.
- **Feeding buttons:** the recommended one says "★ best", by hand too.
- **Names and order:** "Feed and floor" is "Feed". The page: Birds, Feed, Air, Water, Lifting, Graphs.

## v78 — 2026-12-03 · Manual feeding when the bags are too few, one bags line with company, ideal, min and max, a pull-to-refresh that ends · no DB change · no sheet change
- **No more "All shut":** the v77 tray split (trays taking every chick, every pan shut, no feeding drawn) is gone; every
  bird is planned on the pans again.
- **Too few bags → Manual feeding preferred:** when the day's bags cannot run the lines safely as often as the age needs
  (5 a day to day 3, 4 to day 7, 3 to day 21; 4 at most), the plan says so and every choice (2×, 3×, 4×, "by hand") shows
  the most pans its pour fills by hand, as an on · off series over the floor ("3 on · 2 off · max 30 a line"). The farm
  fixture: days 0–7 by hand, from day 8 the lines.
- **Enough bags:** 2×, 3×, 4× each with its own on · off pattern, as before; the best one marked.
- **Bags to use** is back as a line like every other number: the value, company, ideal, the age's min and max, its point
  on the bar, the kilos under it. The pour table keeps Each feeding, Each line, Pans, Times; the Today and Auto feeder
  rows are gone (one number for the bags).
- **Pull-to-refresh:** the spinner stops after 8 s while a slow load goes on behind it (the strip says "syncing"); a load
  gives up after 60 s and one call to Google after 45 s (its retries included). Before, a weak network could keep it
  turning for minutes.

## v77 — 2026-12-02 · Trays in the first week, pans only for the chicks the trays don't take, the feeding drawn on the farm view · no DB change · no sheet change
- **Day 2 had too many pans open.** The plan poured the whole day's feed into the pans and ignored the trays. Now the
  trays take their chicks (1 tray to 100, the trays kept for the day: all to day 3, out by day 7) and their share of
  the feed; the pans serve the rest. Trays within 10 % of every chick: all the chicks, pans shut (day 2: 150 trays,
  15,541 chicks → all shut, 6.3 bags on the trays). Day 5: 113 trays, 4,162 chicks on the pans → 12 pans a line.
- **A short pour no longer opens every pan.** A pour too small for a series over the whole floor opened "All on"; now it
  opens the pans it fills, one in every few over the floor. Grown birds keep "too few bags" on that choice.
- **Pour table:** a Trays row in the first week; Auto feeder and Each line are the pans' share (hidden when the pans are shut).
- **The feeding on the farm view:** the separate flat drawing is gone; on the farm view a marker runs down each feeder line
  from its hopper, the feed's way shown behind it, and the open pans fill as it passes (empty ones are outlined).

## v76 — 2026-12-02 · One number for the day's feed, a pour table, the feeder drawn filling, a clearer air chart, the book's main columns · no DB change · no sheet change
- **Feed, cross-checked:** the day's bags were two numbers — "bags to use" (raw) and the plan behind the feedings, pans and
  lines (rounded up to whole bags, with its own appetite clamp). Now one: the bags needed, inside the age's range, and every
  feeding, line and pan pattern is worked from it. The correction is applied to it too (no rounding up).
- **Pour table** under the farm view: Today by hand, Auto feeder (same; first fill of the tubes once), Each feeding, Each
  line — bags and kg; then Pans (on · off · open a line) and Times.
- **The feeder filling:** under the farm view the feeder lines run from the hopper; a marker goes down each line in turn
  and fills the open pans as far as that line's pour reaches. Shut pans are gaps; the floor between barricades is shaded.
- **Feed list trimmed:** the bags, auto feeder, feedings and "hungry now" lines left the list (they are in the table);
  "Growing birds: every pan" is no longer shown for young birds (it was the floor plan's line, not the pans in force).
- **Farm window:** nothing under it now (birds' shares, controller line, feed times are in their own sections).
- **Air chart:** Temperature or Humidity, one at a time, with its readout; the house line stays white and a red strip
  under the plot marks when it was out of the ideal; a time slider under the chart. The time read no longer jumps back
  each time the live clock ticks (it did, every minute — the slider "did not move"); a diagonal drag now reads too.
- **Flock book:** Live, Weight, Gain, Bags, FCR, cFCR, Mort, Mort %, Lame, Lame in pen first and highlighted.

## v75 — 2026-12-02 · Outside rising alerts, a clearer air chart, feed held inside the age's range, vent/heater/pads on the watch card · DB v28 (migrates in place, nothing cleared) · sheet: new Sensors column "Pads"
- **Outside rising:** the farm's GPS weather with each reading. Outside up 2 °C, or humidity up 10 points, within an hour:
  a quiet alert ("Outside warming · 27.0 → 30.0 °C · 13:10–14:05"), again after 2 hours while it lasts. Own channel
  "Outside rising"; off with the farm's alarms.
- **Air chart:** one colour per line everywhere: House white (red where it is out of the ideal), Outside sky blue,
  Setting yellow dashed, Ideal a green band. The values at the cursor in a table on top (°C and %), Temperature and
  Humidity in separate panels, each line kept inside its own panel. No more red/blue shading.
- **Feed:** the day's bags are held between what birds of the age can eat: week 1 1.0–1.6 × the breed (never cut),
  to day 21 0.85–1.25 ×, after 0.85–1.20 ×, with the weather's factor. Shown as "kg · age min–max".
- **Watch card:** a second line per farm: vent 3 · heater off · pads on 1 2 · out 31.2 °C 74 %.
- **Uploader:** writes the pads' state in a new last column "Pads" (restart the uploader to start it). DB v28 keeps it.

## v74 — 2026-12-02 · Lame birds, crowding and thinning, raw feed bags, old data veiled, the flock on the watch card · no DB change · no sheet change
- **Lame birds:** counted with − / + under Mortality (no typing). A lame bird stays alive in its pen; it leaves the house
  with a **lame lifting** (Lifting → Birds / Lame) or is entered as dead. Mortality is the dead only. Lame % (of the birds
  started with, ideal ≤ 3, max 4) shows under Birds once there are any, with how many are in the pen and lifted; alerts
  above 3 % and 4 %. A lame lifting is kept in the day's laps with an "L" mark (older phones read its birds and kg).
- **Crowding (Lifting):** the density now against the day's cap, the next 14 days as a row of days (amber within 2 kg/m²,
  red over the cap) and the days before crowding; when the flock will cross it, the birds to lift today to stay 1 kg/m²
  under it for 3 and 7 days. Deaths doubled for three days while close to the cap: **Deaths up · thin now**, with the birds
  to lift to get back under the density they died at. The cap: the season's for an open house, less the forecast's heat
  and humidity, the farm's own (learned from its earlier flocks: where deaths doubled two days running), the farm setting
  — the smallest. Batch 2: deaths doubled at 34.4–36.9 kg/m² (days 38–40) and fell back after the day-40 lifting.
- **Feed:** "Bags to use, by hand" is the bags needed, not rounded up and without "feedings ×", with its kg. "Bags to
  pour, auto feeder" is the same day's feed; the tubes' fill shows as "first fill" (it was added every day: 11 against 6).
- **Old data veiled:** when the sheet has not been read for 30 minutes (or cannot be reached) the Birds, Feed and Lifting
  blocks are blurred and dimmed under "⚠ Sheet 08:10 · 2 h 5 min"; the controller's chart the same when its last reading
  is past its limit. A tap lifts the veil. The strip under the top bar says an old sheet too.
- **Watch card:** each farm's house with the controller's settings (29.8 °C set 31.0 · 64 % set 60 · 14:02) and the
  flock (d12 · 0.418 kg · 15,890 birds · 0.94 % dead).

## v73.1 — 2026-12-02 · The ideal regions stand out in the controller's chart · no DB change · no sheet change
- The ideal temperature and humidity bands are filled clearly, with solid lines at the least and the most, the ideal
  dashed, and the range written at the band's right edge (in v73 they were a faint wash).

## v73 — 2026-12-02 · Smooth sliders, the day before its entries, projected vs entered, the day's air as an interactive chart, humidity alarm, hand vs auto feeder bags, farm location from GPS · **DB v27** (adds one farm column; installs over v72, nothing cleared) · the sheet's _Farm tab gains alarmHumAbove
- **The time rail and the day slider follow the finger at once.** Only the rail (or the slider) is redrawn while
  dragging; the page follows when the finger rests (0.14 s) or lets go. Before, every step of a drag opened the day or
  the time anew (its numbers, its sensors, the whole page). What follows the time on the rail is now worked out off the
  screen's thread. The day slider shows the day under the finger.
- **Before the day's entries, the page shows the day as it stood then.** Slide the rail to before the weighing (or the
  day's save) and every number is the projection from the days before: the weight grown on from the last weighing,
  the birds and deaths expected, the FCR. After the entry, each Birds line shows the entry and, under it, what the app
  had projected for that time.
- **Projected vs entered** (Graphs): Weight, Feed, FCR, Mortality — the day picked (entered, the app's projection, the
  flock's own curve, each with its miss in %), then bias, average miss and spread (± one standard deviation) over the
  whole flock and the last 7 days, for the app and for the own curve (which corrects itself with each entry). A scatter
  of projected against entered (on the line = right, ±5 % dashed) and the miss day by day with the bias and spread.
  Tap or drag to read a day.
- **The controller's chart, redone:** temperature over humidity on one time axis — the house, the controller's setting,
  the outside at the farm (GPS), the ideal band; stretches hotter or more humid than the most shaded red, colder than the
  least blue. Tap or drag to read a moment (house, set, outside, ideal); two fingers zoom and slide along the day;
  "whole day" goes back. Above it, the day so far to the time on the rail: average and highest of the house and the
  outside, temperature and humidity.
- **Flock book:** the house's highest and average temperature and humidity each day (controller; red above the day's
  most), and the outside's highest (farm GPS with the readings, else the weather kept with the day).
- **Alarms:** cold, hot and the new **too humid** (Humidity over, 5 % steps, 100 = off; default 80 %) ring at the first
  reading over the line (v72 waited for two, about 4 minutes). **Attended** quiets an alarm for the next two readings;
  still wrong after them, it rings again with the values then (offline: after 30 minutes). The alarm shows the house's
  temperature, humidity and the reading's time. The farm watch card shows each farm's temperature, humidity and the last
  reading's time.
- **Feed:** "Bags to use, by hand" (the feed eaten) and "Bags to pour, auto feeder" (that and the feed that fills the
  lines' tubes, uneaten; per feeding and per line).
- **Farm settings → Farm location → Mark from GPS:** the phone's position is read once and kept with the farm (and in
  the sheet); the weather is fetched for that place from then on, with no GPS.
- **Less text:** the alarm settings' paragraph, the Air colour sentence, the chart instructions and other explanations
  under numbers are gone.

## v72 — 2026-12-01 · Farm alarms you can trust: no "offline" from a phone's own lost connection, the settings are the farm's, notifications open FlockIt and carry its logo · **DB v26** (adds three farm columns; installs over v71, nothing cleared) · the sheet's _Farm tab gains three keys
- **No more false "controller offline".** Replaying the farm's Sensors log showed the uploader never left a gap over 5
  minutes (about 10 s from reading to sheet); the alarms came from phones whose own connection (or sign-in) had dropped,
  so their copy of the readings went stale. Now a phone rings "offline" only right after it has read the sheet; if it
  cannot read it for 5 minutes it shows one quiet notice "FlockIt cannot check the farm … the controller may be fine".
  A sign-in token Google turns down is renewed and the read tried again.
- **Fewer repeats.** Cold and hot need two readings in a row (about 4 minutes). Attended stays answered until the alarm
  has been clear for 10 minutes, so a reading that hovers at the line does not ring again and again.
- **The alarm settings are the farm's**, kept in the sheet's _Farm tab (alarmOfflineMin, alarmColdBelow,
  alarmHotAbove), the same on every phone: change them in Output → Air → Controller and tap "Save for all phones".
  Each phone keeps only its own "Ring the alarms on this phone" switch. Other phones pick a change up within 15 minutes.
- **Tapping a notification opens FlockIt** (task reminders, farm alarms, the farm watch). All of them show the FlockIt
  rooster instead of the eye, warning and bell icons.

## v71 — 2026-12-01 · Air and ventilation refined: the controller's numbers against the plan, ideal fan timer, pads in Air, humidity as fog, the floor's temperature map · no DB change · no sheet layout change
- **Fans view, every line the controller's (green) against the app's plan (blue), with min / max bars and the flock's own
  day average ("own", orange):** ventilation level (plan min–max levels); **fan on time against the ideal on time** —
  on = the air needed ÷ the fans' capacity × the cycle (Auburn University; Cobb), the capacity taken from the
  controller's own air figure (air × cycle ÷ on); fan cycle (300 s preferred, 600 s the most); minimum air per bird
  against the need; air speed while the fans run against the age limit; chill against the plan's and the most; set
  temperature against the plan's (heat-on and comfort beside it); heaters; exhaust fans against those allowed; air
  changes. Without a reading each shows "—" and the plan.
- **Pads are in the Air view** (no separate Pads view): whether they would help now — not under 28 °C in the house (they
  wet the house and litter: Mississippi State, Arkansas), not at night, little use in humid outside air, else useful —
  and how far they could cool the outside air (75 % of dry bulb − wet bulb, 6-inch pads; wet bulb by Stull 2011). The
  outside air shows its wet bulb. Birds feel is now the controller's (or "—").
- **Litter:** a "drying power" line — 95 − the house's measured RH: litter at 22–33 % moisture gives water only to air
  drier than about 95 % RH (Dunlop et al. 2016). The litter model, the house map and the floor now start from the
  controller's measured air and air volume when there is a reading.
- **Farm window:** Humidity shows as **fog** over the birds (none at 50 % RH, thickest at 95 %), drifting; a new
  **Floor temp** layer colours the litter (blue under the floor's range — brooding 28–32 °C, Aviagen — green in it,
  orange and red over). With a controller reading the layers say "level measured, spread modelled".

## v70 — 2026-11-30 · The house's temperature and humidity are measured, never projected; the controller's numbers with ideal, min, max and their bars · no DB change · no sheet layout change
- **Air → Temperature and Humidity show the controller's reading** at the time on the rail (green, "controller 22:18 ·
  set 33.4"), with the ideal, the min, the max and the range bar. With no reading they show **"—"** and "no sensor
  reading" — the ranges stay, nothing is projected. Before, these two lines showed the model's projection from the
  weather (amber), which a house's air cannot really be known from.
- **The Controller card's house temperature, humidity and birds feel** are now lines like every other number on the
  page: the value, ideal, min and max (birds feel: against the comfort temperature) with the bar, and the controller's
  own setting under it. The rest of the card (ventilation, heaters, fans …) is unchanged.
- The model still works out the house air from the weather inside (the birds' behaviour, the feed and water effects,
  the house map); it is no longer shown as the house's temperature or humidity.

## v69 — 2026-11-30 · Farm alarms (controller offline, house too cold / too hot), one clear air chip in the top bar · no DB change · no sheet layout change (the Sensors tab gains GpsSpread and GpsModels from the uploader)
- **Farm alarms, on every phone with FlockIt.** Once a farm has controller readings, a farm watch runs (also with the
  app closed, and again after the phone restarts): every minute it reads the newest rows of the Sensors tab and rings
  when there has been no reading for more than 5 minutes (or the uploader marked the board offline), when the house is
  more than 3 °C under the controller's set temperature, or more than 6 °C over it. The alarm sounds on the alarm
  channel and keeps sounding until **Attended** (quiet until it clears; rings again if it comes back) or **Snooze
  10 / 30 min** (rings again after, if still true). A quiet notification says the watch is on ("all well", or how many
  alarms ring). Settings in Output → Air → Controller, "Alarms on this phone": on/off, the minutes, the two °C margins.
- **One air chip in the top bar** in place of the weather chip and the small v68 marker: outside at the farm on the
  first line, the house as the controller last read it on the second, with the dot (green live, red not) and its age.
- Uploader (desktop, same day): only one collector may run (a second `farm_client.py` / `flockit_sheets.py run` now
  refuses to start — two at once were the cause of the connection dropping every few minutes); a state file held by
  another program no longer drops the connection; the outside weather is the median of six global models with their
  spread stored.

## v68 — 2026-11-30 · Faster after a refresh, the controller on the farm window and in the top bar, a cleaner Controller card, backup holds the whole backend, no radar · no DB change · no sheet layout change
- **Back up & repair now cover the whole backend.** The backup is a full copy of the repaired sheet — the Sensors
  (controller) and Events tabs too — read back and checked, instead of rewriting the old backup with the farm tabs only.
  Afterwards the phone reads the Sensors and Events tabs again from the top. (If Drive cannot copy, the old way is used
  and the message says "farm tabs only".)
- **Faster load and less lag.** A sync now writes everything into the phone in one go and only the rows that changed
  (each row written used to make the whole Output page work itself out again — 50+ times after a refresh); working the
  flock out again writes nothing when nothing changed; the same rows twice are ignored; a burst of changes is waited out
  (60 ms) and worked out once. The farm window's birds stop moving (nothing worked out or drawn) while the window is
  scrolled off the screen — before, up to 1,800 birds were moved and drawn every frame wherever the page was.
- **The farm window shows the controller.** At the time on the rail: the house temperature and humidity, ventilation
  level and heaters (top right, green = measured), and under the window the controller's settings, what the birds feel
  and the fans running. With a reading near that time the birds behave in the house as the controller measures it.
- **The Controller card, redone.** House temperature (the mean of the controller's sensors), humidity and what the
  birds feel large on top, each with its setting under it; then ventilation, fan cycle, heaters, exhaust fans, air,
  running, age, birds and placed, outside at the farm and the app's day in two quiet columns; the chart. The single
  sensors (T1–T8) are no longer shown (they stay in the sheet).
- **A controller marker in the top bar**, beside the weather: a green dot and how long ago the last reading came
  ("2m"), red once nothing has come for 6 minutes or the board is offline.
- **Removed:** the birds radar; the "Fans for the air outside" card with the temperature and humidity dials; the
  minor alerts. "Needs attention" keeps only the important ones (at most 4), in short words.

## v67 — 2026-11-30 · Sensor readings go to the farm and batch you pick, not one guessed from dates · no DB change · no sheet layout change (the Sensors tab gains a Node column)
- **The desktop uploader is pinned to one farm → one batch → one sensor node.** `flockit_sheets.py select` asks for the
  farm (from the FlockIt sheets the signed-in account can edit), then that farm's batch, then a name for the node, and
  remembers them; `run` then sends every reading to that batch. Before, each row's batch was guessed (the newest batch
  started on or before the reading's date). Each row is stamped with the batch and node the moment it is read, so
  picking a new batch later never moves rows already made. FlockDay is the day of the picked batch (negative before
  the birds were placed). All past cycles kept on the PC and all history the board still holds go up at start.
- **The uploader says when its batch is closed or deleted in the app** (hourly) and keeps sending to it until the next
  batch is picked — it never switches by itself.
- **Output → Air → Controller shows only the open batch's readings.** Rows sent to another batch are not shown as
  this batch's; a red line says how many there were and to pick this batch in the uploader.

## v66 — 2026-11-30 · The farm controller's readings (Sensors tab), a closed batch stops counting days, no freeze when changing day, safe limits on every projection · **DB 24 → 25 (adds a table, nothing cleared)** · no sheet layout change (the Sensors tab is written by the desktop uploader)
- **The controller's readings.** A board on the controller's RS485 wire listens; the desktop uploader
  (`poultry-rs485/tools/flockit_sheets.py`) writes one row per controller cycle (about every 2 minutes) into the farm
  sheet's new **Sensors** tab: avg temp, target temp, felt temp, chill, humidity, target humidity, heater on/off and which,
  ventilation level, on time, cycle period, air volume, running age, birds, placed, running/stopped, fans, light,
  temperature alarm, T1–T8, pressure — each in its own column — and beside them the outside temperature and humidity at
  the farm's GPS position at that moment (GpsTemp, GpsRh, GpsAt, GpsSource). The app never talks to the board: it reads
  the tab (on every load, and new rows every 2 minutes while open), keeps it in a new table, and shows it.
- **Nothing missed, nothing written twice.** The board keeps numbered history; the uploader keeps rows on the PC until
  Google confirms them, and sends them in order when the internet is back; a cycle that lost one of its three messages is
  sent with the last good values and Status "partial". When nothing comes, rows say so: "offline" (board unreachable),
  "silent" (controller quiet), "gap" (history the board no longer had), "resumed". Weather the service had not published
  yet is filled in later.
- **Output → Air: the Controller section** (above the modelled house): the link ("live · 14:02, 1 min ago" in green;
  "connection lost …" / "offline since …" in red), the reading at the time on the rail (house temp against the
  controller's setting and the app's ideal, birds feel and chill, humidity against its setting, outside at the farm,
  ventilation level with on time / cycle and air volume, heaters, exhaust fans, controller running or stopped with its age
  and birds against the app's day and count, each sensor), and the day's chart (house, setting, outside; red ticks where
  the link was down).
- **A closed batch stops counting days.** It opens on its last day with an entry, has no days after it, and shows it as
  a day gone by (no "now"). Before, its days kept growing with the calendar and new empty rows were added.
- **No freeze when moving through the days.** The day's numbers are worked out off the screen's thread (the day before
  stays on screen with a thin bar until the new one is ready), and the whole-flock sums (the meat balance, the
  projections) are kept for the flock instead of being worked out again for every day — they were even worked out twice
  a day. Measured: 45 ms → 15 ms a day change on a desktop JVM, and off the screen's thread.
- **The time slider no longer redraws the whole page at every step**: the handle follows the finger, the page follows
  when the finger rests (90 ms).
- **Safe limits on projections** (`domain/Safety`), never on entries: a projected weight stays within 0.40–1.50 × the
  breed's weight for the day, feed a bird a day within 0.50–1.60 × the standard, FCR within 0.50–2.00 × the breed's FCR,
  deaths carried forward at most 1 % of the flock a day (or 6 × the standard rate if higher), live birds never below none;
  anything not a number is dropped. The flock's own curve keeps its ratio inside the same ranges. A held projection says
  "projection held at the safe limit" on its line.

## v65 — 2026-11-13 · Flock book: more running totals, headers and numbers centred · no DB or sheet change
- New columns: **Tot lifted** and **Tot lift kg** (the liftings to that row), **Tot g/bird** (feed per bird till date),
  **Made kg** (the birds in the house and the kilos lifted, on a day with a weight) and **Livab %**.
- Every header and number is centred in its column, the Day column too.

## v64 — 2026-11-13 · Flock book: entered numbers only, start and end of day, running totals; sync and sheet code read through with three fixes · no DB or sheet layout change
- **Flock book**
  - No projected values and no Company column. Weight, FCR, cFCR and kg/m² show only on a day with a weighing or a
    lifting, in green, and are blank otherwise. On a lifting day without a weighing the weight is the trucks' own average
    (kilos ÷ birds) — the lifted kilos are a weighing too.
  - **SoD** and **EoD**: the birds at the start of the day and at its end (after the day's deaths, culls and liftings).
  - **Mort** (the day's dead and culled) and **Tot mort** (the total to that row); **Bags** (eaten that day) with
    **Tot bags** and **Tot feed kg** (the totals to that row).
- **Sync and sheet code read through** (`SheetsSyncManager` save / load / upgrade paths, `SheetSchema` parse, merge and
  clash rules, `FlockRepository` load and resend). Every entry field goes to the sheet and comes back (checked field by
  field against the day row); a load never lands on a row with an unsent edit; unsent rows are sent before a load.
  Three faults fixed:
  - A day row written twice in the sheet: a save updated the FIRST copy while a load reads the LAST, so the save could
    seem lost. A save now updates the one a load reads.
  - A value with no column in an older sheet got a column only if it was on a short list written by hand, which left out
    the lifting laps and the side barricades; on such a sheet they would not be written and the next load would clear
    them on the phone. Now any column of the layout that has a value gets its place.
  - Bringing a sheet's layout up to date rewrote it from the copy read at the start of the load; an entry another phone
    sent in between could be written over. The sheet is read again right before the rewrite.

## v63 — 2026-11-13 · Every calculation file read line by line; the projections, KPIs, EPEF, heat and weather brought to one definition each; unused old screens removed · no DB or sheet layout change
Read in full: `FlockCalc`, `OutputData`, `PhysiologicalEngine`, `CompanyStandard`, `IbController`, `Projection`,
`IntakeForecast`, `GrowthForecast`, `FlockKpis`, `Suggest`, `FeedCorrection`, `BirdEnvironment`, `SpacePlan`, `Litter`,
`Travel`, `Radar`, `FlockNeeds`, `DaySchedule`, `HouseMap` (the bird counts and heat in it), `SheetReports`.
- **Projections** (the amber line on the graphs, the sheet's Projections tab, the model log) now use the same facts as the
  day rows:
  - culls count as deaths (they were left out, so projected mortality and live birds disagreed with the page since v60);
  - projected FCR is feed over the birds in the house AND the kilos already sold (it left the sold kilos out, so it
    shot up after every lifting);
  - after a lifting the weight is carried on from the average of the birds left, not from the weighing before it;
  - feed per bird is over the birds that ate; feed per bird till date is added up day by day (as the page since v62).
- **The flock's appetite** (the bags advised) is learned against the plan for the birds that ate each day. On a lifting
  day the plan was for the birds left while the feed entered was eaten by the lifted ones too, which read as a jump in
  appetite.
- **First-week and last-7-days mortality** count the culls.
- **EPEF**: one function for the page and the sheet's Computed tab. The sheet used the day's weight; the page the average
  of every bird produced (live and lifted). Now both the latter — they differ only after a lifting.
- **Coolest / middle / hottest hour** (the cooling grid, the fan finder's start, the heat warnings) come from the weather
  at the farm when the day has it. They were always the season's typical day, even with a forecast on the phone (O16).
- **The heat a bird gives off** (10.62 × kg^0.75 W and its sensible share): one function; the controller model, the
  house map and the page each had a copy. The walk distance likewise (`Travel.furthest`).
- **Bag weight**: the day rows had no fallback when the farm's bag weight was 0 (a division by zero); 50 kg, as elsewhere.
- **Removed**: six screens and three components no page opened any more (Targets, Feed, Water, Insights, Vent/Climate,
  Graphs; climate envelope, fan visualizer, house floor plan) and the old targets table in the engine. They held older
  versions of the formulas above.

## v62 — 2026-11-13 · One definition for every bird count and feed-per-bird figure; no number bent out of sight · no DB or sheet layout change (existing entries untouched; worked-out columns are recalculated on the next load)
The rule this version applies: **entries are facts and are never changed; a worked-out number has one definition, used by
the page, the graphs, the phone and the sheet; a limit is applied only where a sum needs it, and is said when it acts.**
- **Live birds is kept with its sign everywhere** (phone and the sheet's LiveBirds column, not only the page): received −
  died on the way − dead − culled − lifted. v61 showed −19 on the page while the sheet still said 0. The sums that need
  real birds (feed, floor, air, water, projections) take `inHouse` — the count, never fewer than none.
- **Feed per bird till date** is each day's feed over the birds that ate it, added up (`FlockCalc.cumFeedPerBirdG`). It
  was all the feed so far over the birds in the house today, which gave the birds left after a lifting the feed of every
  bird sold (and the living the feed of the dead). Page, feed graph and the sheet's report tabs use the one function.
  Before a lifting it reads about 1–2 % lower than before; after a lifting it no longer jumps.
- **The birds that ate on a day** (`FlockCalc.eaters`) is the one definition for the page, graphs and sheet reports.
- **The projected cFCR** uses the same company formula function as the entered one (it had its own copy of the numbers).
- **Said, not hidden**: when the truck's kilos would leave the remaining birds more than 20 % under or 10 % over the
  flock's average, the weight is still held at that limit, and Lifting now shows "Birds left, weight … held at the
  limit: truck kilos and weighing disagree".
- **No stand-in values**: "Eaten yesterday" is — when no bird was on the count that day (it was divided by 1 bird); an
  empty house needs 0 water tanks (it said 1).
- Reviewed and left as they are (limits of real things, or model choices already listed in ISSUES): barricade and pan
  bounds, the ±25 % cap on the advised bags (O25), the own curve's limits (O82), default lifting time 20:00 (O48).

## v61 — 2026-11-13 · The bird count shown as it is (signed, red) when it does not add up, lifted and received birds, the flock book lights the cell touched, past days at their last time, the time rail in colours · no DB or sheet change
- **The count is never bent to fit.** Live birds are received − died on the way − dead − culled − lifted, with the sign.
  621 birds in the count and 640 lifted shows **−19** in red ("19 more lifted than the count held") on that day and the
  days after — before, the page showed 1 that evening and 0 the next day. A closed batch with birds in the count that
  were never lifted shows **+N** in red. Nothing entered is changed. In Birds (Live birds), Lifting (Left by the count),
  the flock book's Live column and the reminder after a lifting ("Check the count").
- **Lifting** shows Birds received (with the birds that died on the way), Birds lifted, and Left by the count with the
  dead and the culled beside it. **Birds** shows Birds lifted (birds and kilos, as far as the time shown) once a lifting
  is in.
- **Flock book**: a touch lights the cell, its day and its column; touched again it goes out. The book no longer closes
  or jumps to another day on a touch (days are opened from the top bar).
- **Time**: a day gone by opens at its last time (23:55 — everything that happened in it is in) instead of midday; a day
  to come still opens at midday. The rail is green for the time gone by, amber for the time to come, the white dot is now.
- **Output ends at the graphs and the flock book**: the Map and the event list are no longer on the page (events are
  still logged and sent to the sheet).
- **Checked from first principles, and corrected**:
  - Feed per bird on a lifting day was the day's feed over the birds LEFT; it is now over the birds that ate it — those
    left, and the lifted for the part of the day before their truck (`OutputData.eatersOn`). This moves "eaten yesterday",
    the feed graph, the company/ideal feed to date, the flock book's g/bird and the own curve's feed entries on the day
    after a lifting.
  - Livability is what was not lost (received − dead − culled) over the birds received; it was (birds left + lifted),
    which a count that does not add up could move. Same number when the count adds up.
  - The stored day alert for high mortality counted the dead only, over the birds left after a lifting; now the dead and
    the culled over the birds the day began with (as on the page since v59).
  - FCR by the clock no longer counts a bird that is not there once the house is empty (the count was held at 1).

## v60 — 2026-11-12 · The flock's own curve, the present first with the projection under it, barricades along the house, culls counted as mortality · **DB 23 → 24 (adds two columns, nothing cleared)** · **sheet schema 12** (DailyData gains PenSideStartFt, PenSideEndFt)
- **The flock's own curve** (`domain/DynamicCurve`, orange everywhere): the company's curve bent to this flock by every
  value entered so far. It learns the flock's ratio to the standard, so one entry already moves the whole curve and each
  further day makes it better; ahead of the last entry the recent drift is carried on a few days, damped. Entries from a
  flock's first days count for less (day 0 an eighth, in full from day 7) and one entry never moves the curve by more than
  a fifth — a bad weighing bends it, it does not take it away. For weight, feed a bird a day, mortality %, FCR and (from
  those) cFCR and live birds. Shown as "own" beside com and ideal, as an orange diamond on every comparison bar, and as an
  orange line on the weight, birds, FCR, cFCR, mortality and feed graphs. On Output the reference is learned from the
  days BEFORE the one shown, so today's entry is held against what the flock's own curve expected of it.
- **Backtest on the real flock** (each entry forecast from the entries before it): weight 4.7 % out against the company
  curve's 5.4 %; feed a bird a day 20.7 % against 26.5 %; mortality 13.7 % against 29.0 %. On a flock 10 % under the standard: 11.1 % out with no entry,
  3.2 % after one day, 1.8 % after two, 1.3 % after three, 0.7 % after seven.
- **Kept for training later**: each day's log line now holds what the own curve forecast for the next day (weight, feed,
  mortality, FCR) and how many entries it had learned from, beside the day's entries.
- **The present leads, the projection sits under it** (Birds): live birds, weight, FCR, cFCR, mortality, deaths today and
  stocking density show the last value entered in green (with "day N" when it is not today's) and "projected …" in amber
  under it for the time on the slider. No more projected number standing where an entered one should be.
- **Barricades along the house**: a second slider under the first — near wall to far wall — sets the floor's width; the
  drawing shows the fences along the house; the floor, density and ft² per bird follow the narrowed floor.
- **Culls are mortality**: birds taken out by hand count in the mortality % (and in today's losses), shown as
  "N dead · M culled". The Entry field is named "Culls (birds taken out by hand)".

## v59 — 2026-11-11 · Liftings truck by truck, the map in 3D one step at a time, everything following the time slider, sums checked from first principles · **DB 22 → 23 (adds two columns, nothing cleared)** · **sheet schema 11** (DailyData gains LiftLaps, _Farm gains malesIn10)
- **Liftings truck by truck**: Entry → Lifting lists every lifting of the day (time, birds, kg, kg a bird) and their sum;
  type the next one and hold "Hold to add lifting N" — each has its own time; × takes one out. The day's birds and kilos
  lifted are the sums, the lifting's time the last one's. On Output the house empties truck by truck along the time slider.
- **The Map, rebuilt**: three dimensions and one thing at a time. The flock with its groups on a ring; a group with its
  points on rings; a number with its wiring — what it comes from on the left, what it moves on the right (stronger links
  nearer and thicker, green raises, red lowers, dashed acts later, an arrow the way the effect runs), the events that set it
  above, the parts it hangs with below. Every point is a real button (a tap always lands) and becomes the middle; a finger
  sideways turns the scene; the trail above (Flock › Birds › Weight now) steps back. It stays this simple however many
  points and links are added.
- **The time slider moves what can move**: live birds (deaths expected so far, culls, each truck off), weight (grown on
  from the weighing, "weighed 08:15 · +12 g since"), stocking density and ft² per bird, "Eaten so far", "Drunk so far",
  hungry / thirsty, the feed drawing's hour, "Lifted today", and the map's values. FCR, cFCR and mortality stay the day's
  figures (they are reckoned on the day's entries).
- **Deaths today** in Birds: the count, its share of the birds the day began with, against the company's.
- **Ideal barricades**: blue marks under the barricade slider and "ideal 0–180" beside it and on the Barricades line — the
  brooding plan's floor while the chicks are small, then the floor that holds the birds at the comfortable density.
- **Where to catch the birds is back** in the weight box, plain: the birds' floor, the numbered spots and the feet (no
  feeder or drinker lines, no text under it).
- **Males : females placed** in the farm settings (3 : 7 unless changed); the weight box's ideal ♀/♂ split follows it.
- **A closed batch takes no entry**: only Output and Stock show; nothing on Output can be set.
- **Same colours on every phone**: the app's window is dark whatever the phone's mode, the system bars black, and phones
  that recolour apps on their own ("force dark") are told to leave it.
- **No "Screen edges" setting and no side margin** of the app's own.
- **Flock book**: room after the last column and under the last day, columns wide enough for the long numbers and growing
  with the phone's text size.
- **A shared farm shows up on its own**: the app could only see the sheets it had made itself, so a farm someone shared
  never appeared on a refresh — it had to be opened by its code. Sign-in now also asks to "see information about your
  Google Drive files" (names and owners only, never contents); with it, farms shared with the account are found on a
  refresh. Accounts signed in before v59 must sign out and in once to grant it (until then the code still works).
- **Viewers work**: a farm shared to look only opens as Viewer — Output and Stock, no entry — instead of failing on the
  first save; the role follows what the owner sets in Drive.
- **Sharing says why it failed** (sign-in run out, not the owner, no Google account at that address …) and shares without
  the invitation mail when Google refuses the mail.
- **Feed types** in the farm settings are named plainly (no "_FeedTypes").
- **Checked from first principles** (a test on the real flock, every day): birds conserved (placed − reception − deaths −
  culls − lifted), meat conserved (in the house + lifted = produced), FCR, cFCR, mortality, livability, density, ft² per
  bird, water against feed, the weighing's average. Three things corrected: today's deaths were a share of the birds left
  after a lifting (now of the birds the day began with); the FCR and live birds "by the clock" left out the kilos and birds
  lifted; the company's deaths for the day were reckoned on the birds left.

## v58 — 2026-11-08 · Events and properties: an event log with two times, the flock as a property graph, the Map · **DB 21 → 22 (adds a table, nothing cleared)** · a new Events tab in the sheet
- **The event log**: every save is kept as events — weighing, deaths, culls, feed used, feed received, a lifting, a feeding,
  the barricades moved, the weather kept (one event per run, not one a day), house readings, notes, diesel, chicks placed,
  farm settings — each with when it
  happened (the weighing's time, the lifting's, the feeding's …) and when it was entered, who entered it, and the values
  before and after. Written once, never changed. Kept on the phone (new table) and sent to a new **Events** tab in the
  sheet (added the first time; one row per event, readable time first); the other phones read it back on load. The
  background sender sends unsent events too.
- **The flock as a property graph** (`graph/FlockGraph`): 91 points — every number, part of the house and kind of event —
  in seven groups, with 167 links: what each number is worked out from (raises / lowers / shapes, how strongly, and the
  feedbacks that act later), how the parts hang together (relations that carry their own figures: lines, pans a line, ft
  apart …) and which events change what. It checks itself (no unknown key, no number worked out from itself).
- **Map** (Output, after Graphs): the whole graph as one dense mind map round the flock — dots coloured by the value's kind,
  links green (raises), red (lowers), white (shapes), violet (events), dashed when they act later. Two fingers or a double
  tap zoom; a tap on a point shows its value, what it comes from, what it moves, the parts it hangs with, the events that set
  it, and — when it is worked out — which of its inputs are not entered. The event log under it, newest first, with both times.
- **Barricade slider under the house drawing**: the house front to back as a line, the birds' floor bright between two
  barricade uprights with round grips and their feet above them; "front" and "back" at the ends.
- **Ideal ♀/♂ split in the weight box**: from the counts typed — half and half for an as-hatched flock (e.g. 25 ♀ 25 ♂ a spot).
- **No outline round the top bar** (it was cut by round screen corners).

## v57 — 2026-11-08 · The lifting saved on its own with its own time, a reminder after it, no house drawing in the weight box · no DB or sheet-layout change
- **The lifting has its own Save and its own time** (Entry → Lifting: birds lifted, lift weight, "Hold to save the lifting",
  then the time the trucks were loaded — as saved, now, or 20:00 on a past day). It stays open on a locked day, like the
  notes. The day's own Save no longer touches the lifting, and its time never becomes the lifting's: the morning weighing
  keeps its time and its weights, so updating a day with a lifting no longer changes the morning average.
- **The flock changes at the lifting's time**: on Output, before that time the house holds the birds as weighed that
  morning (live birds, weight, stocking density and ft² per bird); from it, the birds left and their average.
- **After the lifting, a reminder**: spread the flock (birds left), lower the feed (bags a day now and before), move the
  barricades (ft² per bird now and before).
- **The weight box**: the "Where to catch the birds" house drawing (whole house, feeder and drinker lines) is gone; a
  small ♂♀ mark sits by the title.

## v56 — 2026-11-05 · Right colours, one FCR and one cFCR, no targets, the walk drawn again, thin sliders, turning fans · no DB or sheet-layout change
- **Fixed: yesterday's gain** showed today's gain (projected, amber, until today's weighing) under yesterday's name. It is
  yesterday's own now: yesterday's weighing against the one before, entered (green) when yesterday was weighed.
- **Colours**: the notes under a number take the colour of what they are (2 × 9.5 per line amber, 0.76 ft² per bird
  like the weight, the reception count green …) instead of grey; the outside weather is green for the hours gone by and
  amber for the hours forecast (it was uncoloured).
- **One FCR and one cFCR**, both in Birds: cFCR is the company's formula only — FCR + (2 − the average weight of every
  bird produced) × 0.25, written out under it with the numbers. The "cFCR, breed" and "FCR, dead counted" lines are gone
  (also from the sheet's Computed tab and its Formulas).
- **No weight or age target**: no target weight, harvest day, "reaches target" or "at harvest" in Lifting, and no harvest
  age asked for a new flock (the app follows the flock, its curves and its record). The day bar runs to tomorrow (and the
  days entered), its periods by age only; the graphs run a week ahead; the flock list shows "Day N". With no harvest age
  the lights stay at 18 h after the first week.
- **The walk to feed and to water is drawn again** (it went in v53): the floor from above to scale, the pans or nipples,
  the furthest bird and its walk, the walk now, the ideal and the most — under each walk line, with no box.
- **Where the meat is** reads at a glance: one line each — in the house, lifted, dead and culled — with its kilos and
  share above a thin bar filled to that share.
- **Thin barricade slider** (two small handles on a thin line, drag or tap); **the graphs have no sliders**: a finger along
  the chart reads a day, Zoom opens it in landscape where two fingers spread or close the days shown.
- **The fans turn**: the fans running spin (on their timer they turn for the on part of each cycle); the others stand still.
- **"Fans by outside air" grid removed** (the fans for the air outside, with its dials, stays).
- **Lower camera** on the house drawings and the farm window (less from straight above).
- **Plain names**: per bird, per nipple, per pan, per line, per hour.

## v55 — 2026-11-05 · Safer sync for two phones: asked again when Google is busy, sent in the background, no silent overwrite · **DB 20 → 21**, no sheet change
- **When Google is busy or has a passing fault** (too many requests, unavailable, a server error, a timeout) the request is
  asked again after 1, 2 and 4 seconds (or as long as Google asks) instead of failing to the next load. Only requests that
  do the same thing however often they run are repeated after a fault or a timeout (reads, cell writes); adding rows,
  creating or copying a file and changing tabs are not, so nothing is ever done twice. With no network at all nothing
  waits.
- **Entries saved without a network are sent by themselves** as soon as the phone is online again — also with FlockIt
  closed (Android's WorkManager; tried again later while something is unsent, nothing ever pops up). The note says
  "saved on the phone — it will be sent when the network is back".
- **Two phones changing the same entry**: each phone remembers what the sheet held when it changed a value. If the other
  phone changed that value in the meantime, it is no longer overwritten: a window shows both ("This phone 14 · The sheet
  12" for Day 12 · Deaths) and a tap keeps one. Until then that value waits on the phone; everything else on the day is
  sent. Different values on the same day still merge by themselves, as before. Numbers written another way (9.5 and
  9.500000001) count as the same; values worked out from others (feed by type, times stamped at saving) are not compared.
- The app's reads and writes of the sheet and the background sender take turns (one lock for the whole app).
- **DB 20 → 21** (`MIGRATION_20_21`): two columns on the phone only (what the sheet held, clashes waiting); the sheet is
  unchanged.

## v54 — 2026-11-05 · No boxes, the v46 line for every number, barricades set on the feed plan, a straight house, lighter type · no DB or sheet change
- **No boundaries in the page**: no outlined cards or tiles on Output, Entry and Stock — every section and number sits
  straight on the black, set apart by space; the top bar keeps its look. The page uses more of the width.
- **The v46 line for every number**: name, arrow and value on one line, `com` and `ideal` (or the limits) on the next, then
  the slim bar — the company's ±5 % band and tick under the line, the ideal's above, the flock's dot — or the range bar
  (min · ideal band · max) for numbers with a safe range. One number a line, no tiles.
- **Far fewer signs**: none on the numbers, the tabs or the choices; one small sign by each section's name only.
- **Lighter, smaller type** across the app: Material's sizes, regular weight (medium only for section names); the
  charts and drawings use the regular faces too.
- **Feed and floor: set the first and last barricade there** — drag the two along the house (5 ft steps); the pans, the
  bags and the feedings follow at once (shown dashed until set); **Set from day N** keeps them from that day on. No Auto /
  Barricades / Pans modes, and the app never suggests a barricade of its own. Until a barricade is set the brooding plan
  stands; once one is set (or "none"), the floor is exactly what was set.
- **Farm settings**: the barricade count and the floor modes are gone. Pans are entered as **all the pans on a line
  (sensor pans included)** and **the sensor pans of them**; the feed pans are shown worked out ("114 feed pans").
- **Order**: Birds · Feed · **Lifting** · Air · Water · Graphs (lifting above the air).
- **Water** has no house drawing.
- **The house drawing is straight**: seen from the front and above, not turned.
- **Trends** keep only what rests on counts and weighings: placed and started, removed (dead and culls), average daily
  gain, first-week deaths, deaths in the last 7 days. Gone: the 7-day FCR, days ahead / behind, the 3- and 7-day advice
  and the projection check.
- **Fixed: scrolling over the graphs.** The chart took any sideways wobble of a finger as moving its cursor, so the page
  would not scroll there; now only a sideways drag moves the cursor (a tap places it), up and down scroll the page.

## v53 — 2026-11-05 · The Output page in the farm's order with whole-house farm views and game-style signs, barricades the farm has, the weather kept, safe screen edges · **DB 19 → 20**, sheet schema 9 → 10
- **The page in the farm's order**, six sections with tabs that carry their sign: **Birds · Feed · Air · Lifting · Water · Graphs**.
  Every number is a tile: its sign, its name, the value (entered green, projected amber) with its arrow, `co` and `id`
  under it and the line between them. No number is shown twice; the long cards (Floor, Walk, Litter, FCR, the glance) are
  folded into the sections.
- **Birds**: the farm window, then Live birds · Weight · FCR · cFCR · Mortality · Stocking density (kg/m², ft² a bird) ·
  CV with how the weights spread (light / even / heavy) — then the one-score radar. The small numbers under the window
  are gone (they are the tiles now); what the birds are doing and the feeding times stay.
- **Feed and floor**: the whole house from above and the side (no turning): every pan of every line as the plan opens
  it (amber on, white off, crossed outside the barricades), the hoppers, the drinker lines and the barricades where they
  go (dashed while they are the plan's, not yet put up), a ruler in ft with the barricades' places. Pinch to zoom, slide
  sideways, double tap fits it again. Tiles: bags to use (feedings × bags, bags a line), feed a bird (g), yesterday's
  gain, gain today from the curve, the pans (series, open a line, birds a pan), the barricades, the walk to feed, hungry
  now, eaten yesterday, the feeding times; trays and paper in the first week.
- **Air and ventilation**: the same house, small and still, in four views — **Air** (heat on the floor, the air moving
  from the pads to the fans), **Fans** (those running lit and turning, on their timer), **Pads** (wet or dry), **Litter**
  (moisture) — each with its tiles: temperature, humidity, what the birds feel, air speed, static pressure, CO₂, outside,
  body temperature, panting, light; minimum ventilation with the fan timer and cycle, fans now, air changes, the
  controller; pads now and at the hottest hour, the layout; litter moisture, temperature, under the drinkers, ammonia,
  depth, caking. **No sensors yet**: each tile keeps a place for a sensor's reading ("sensor —") and the house shows where
  sensors would stand. The fan dials (another outside temperature) sit under Fans.
- **Lifting**: one bar of where the meat is (in the house, lifted, dead), the birds lifted, livability, EPEF, produced,
  FCR with the dead counted, the breed's cFCR, the target and the harvest forecast (set from here).
- **Water**: the house with its drinker lines and the tank (pinch to zoom), refills ×, the day's water, a bird's, an
  hour's, the walk to water, birds a nipple, height, pressure, flow, water temperature and pH, thirsty now.
- **Graphs**: the graph card, the trends as tiles (placed, removed, daily gain, last week's FCR, days ahead, first-week
  and last-week deaths), the last 3 and 7 days, the projection check, the flock book.
- **Game-style signs**: about 60 small symbols drawn in the app (the same on every phone) — a chick, a weight, a feed pan,
  a tombstone, a bell curve, a sack, pans, a fence, a fan, a thermometer, a drop, a honeycomb pad, a litter heap, a tank,
  a truck, a trophy … — one for each section and number. All in `GameIcons.kt`, to change together.
- **Barricades the farm has** (Farm settings, 0–4) and **how a floor too big for the birds is set**: Auto (barricade on a
  cool day, pans on a warm one) · Barricades (pen them whenever roomy) · Pans (never a barricade). Also on the Feed
  section. The plan uses only the barricades there are; two leave the same empty floor at both ends; with none (or Pans)
  the chicks have the whole house from the start.
- **Barricades shown everywhere**: in the farm window a barricade out of view is named at its edge with its place in ft;
  the map under the window draws fences with posts, the floor past them dark and their place in ft; the feed view draws
  them on the whole house.
- **Pad layout** in Farm settings: side by side (both side walls) or C-type (the end wall too); drawn on the air views.
- **The weather is kept with each day**: once a day is over, its lowest, average and highest temperature and humidity are
  saved in the day row and on the sheet (6 new DailyData columns). The house and bird models use them for days whose
  hours have gone from the phone (it keeps about 80 days), instead of the season's typical day.
- **Fixed: the Save button in Farm settings had no words** (black on black) — and the same on Open farm, Add new batch,
  Create farm, Share and the other plain buttons: their words are white now.
- **Screen edges**: room is kept clear at the sides of the screen (the phone's curved-edge and cut-out insets, and 8 dp
  more) so outlines are not cut on a curved or rounded screen; the account menu sets it (0–24 dp).

## v52 — 2026-11-05 · The time at Save, plain entry headings, a Now button, one score on the radar, arrows green or red · no DB or sheet change
- **The time of the entries is picked at Save**: no separate "Time of these entries" box. Hold Save (or Update), and a
  small window shows the time — for a day updated again the time its data was first entered (its weighing, else its
  lifting, else its first save that day), for a new entry now (a past day 08:00) — change it there if needed, then
  Save / Update, or Cancel. A locked day's notes and feed received save straight away, their time unchanged.
- **Entry headings without numbers**: Weight samples · Mortality and feed used · Feed received · Lifting, culls and
  barricades · Notes and diesel; the sentences under them are gone.
- **Back to the present in one tap**: while another time is picked, a **Now** button sits at the bottom right of the
  page wherever it is scrolled; letting go of a drag on the rail within a quarter of an hour of now also goes back to
  the clock. The rail stops above the button.
- **The radar is minimal**: no sentence over it and no pair of scores under each name — the six names, the outlines and
  one score in the middle (the six averaged, each as entered else as projected; green at or above the company, red
  below). What the scores are is behind the glance's ⓘ.
- **Arrows are only markers, colours say good or bad**: up / down / = against the company; green good, red bad, nothing
  in between (no orange "a little off"), and no key with "good · a little off · far off". Good or bad follows the number,
  not the direction: FCR, cFCR and mortality up is red, weight, gain, EPEF or live birds down is red; on par is green.
  Ranges (CV, the air): inside green, outside red. The same two colours on the KPI lines and the projection check.

## v51 — 2026-11-05 · Two barricades, the tube counted in a line's fill, the model suite and the house map, one see-through radar, graphs like a market chart, lighter type · **DB 18 → 19**, sheet schema 8 → 9
- **Fixed: Unlock day.** A day with only a lifting saved was locked with no banner and no Unlock button; now every locked
  day shows both. Unlocking holds through a reload, and what is typed after it is kept.
- **Fixed: "sheet not loaded" over other apps.** The 3-minute auto-load runs only while FlockIt is on screen; a load
  the app starts by itself fails quietly (the sync chip says offline); no message ever pops up from the background.
- **Fixed: decimals in Entry.** "3,5" (a keyboard's comma decimal), spaces, "1,234.5", and "12.0" for a count are read.
- **Front and back barricades** (Entry: ft from the front wall, ft from the back wall; the floor in between is shown).
  The birds' floor, density, the pans inside it and the pan series all follow both barricades; pans outside are shut;
  the pan map, the farm window and its strip draw both fences (white).
- **The tube counts in a line's fill**: Farm settings has "Bags to fill 1 line, pans open" (required) and "…, pans shut"
  (optional: the tube alone; the box shows about what a line that long holds, 0.72 kg a metre). Filling a line takes
  tube + (whole line − tube) × open ÷ all pans, so shutting half the pans does not halve the bags; the plan's "bags to
  fill" and the pans each feeding reaches follow it. Left empty, the tube is not counted (the plan as before).
- **The model suite** (`models/`): one place for every prediction model, its version, its weights
  (`assets/models/params.json`, overridable by a newer file without a new app) and its inputs (entries, weather, sensor
  readings — none yet, the place is there). Every day's inputs and outputs are kept as a log (one line a day and model);
  "Export the model log" in the flock book hands it to another app.
- **The house map** (first model in the suite): litter moisture, air humidity, stocking density and heat, place by place,
  from the birds' heat and moisture carried along by the air, the lines, the barricades, the weather and the litter
  model. **Views on the farm window**: Floor · Litter · Humidity · Density · Heat, coloured on the window's floor and the
  strip, with a key (green ideal · orange past it · red past the most).
- **The farm window**: no named birds; under it in small type what the birds in view are doing (% eating, drinking,
  resting, walking…), the model's feeding times, and the day's numbers (avg wt, CV, ft²/bird, kg/m², mortality, FCR,
  cFCR, feels, ideal temp / RH / air / air changes / pressure, light), names in white, each name kept with its number
  when the line wraps. The view chips are as wide as their words (scroll sideways with large text). The strip shows
  the hoppers, the sensor pans and both barricades.
- **No "Log a feeding"**: the feedings are the model's (after lights-on, before lights-off, clear of the hot hours); the
  farm window feeds the birds at them and the feed card shows the same times.
- **One radar**, the birds against the company, see-through: entered (green), projected at the time shown (amber),
  the company's ring (100, the only dashed line) and the ideal (blue) all as thin outlines; an outline needs three
  scores (fewer show as dots); under each name entered · projected; one colour key above it. The sensory radars are
  gone.
- **Graphs**: a slider moves the cursor (no tapping), a range slider picks the days shown, values sit beside the dots in
  the zoom, lifting badges are numbered (L1, L2 …), the ends are no longer cut, and Zoom lays the chart out in
  landscape.
- **Walk to feed and water**: no coloured floor; round the nearest open pan or nipple three circles — the furthest
  bird's walk now (green), the ideal (blue), the most (red).
- **Order of the page**: Glance · Air · Water · Feed · Birds · Floor · Walk · Litter · FCR · Graphs · Book (air can kill
  in minutes, water in hours, feed over the day).
- **Lighter and clearer**: bold and black type made medium everywhere (the wordmark kept as it was); names and headings
  larger and white; a colour key's words in their colour; marks that mean nothing (the selected tab's bar, the time on
  the glance and the rail's handle, plain headings, fences) white. No nipple-line drawing. Chips sit fewer to a row
  when their names are long, so a name ("Reception deaths") is never cut.

## v50 — 2026-11-04 · Four radars, company and ideal on every number, the walk to feed and water, tabs that stay on top, fewer cards · no DB or sheet change
- **The walk to feed and water** (new card): the furthest bird's walk to an open pan and to a nipple against the safe walk
  and the most for the age (chicks 1.0 / 1.5 m, days 4–10 1.5 / 2.5 m, then 2.0 / 3.0 m — Aviagen: chicks within 1 m of
  water; the guides: no bird more than 3 m from feed or water). Each as a line (green safe · orange up to the most · red
  too far) and as the floor from above, to scale: the reach of every open pan or nipple drawn round it, the floor no bird
  reaches in time red, the furthest bird marked ✕ with its walk. Trays and chick drinkers count while they are down. It
  follows the feedings picked in the feed card (1 on · 2 off makes the walk longer).
- **Four radars in the glance**, alike things together: Birds (livability, FCR, EPEF, growth, evenness, gain — 100 = the
  company, the breed's ideal drawn thin), Feed and water (eaten, birds a pan, walk to feed, walk to water, birds a
  nipple), Air (temperature, humidity, what the birds feel, air speed, ammonia), Floor and litter (kg/m², room, litter
  depth, moisture, caking) — 100 = inside the ideal band. Each with its average by the title.
- **Company and ideal on every number** (the v46 line is back): the glance's twelve numbers each show `co` and `id` under
  the value and the line under that (violet tick = company, blue tick = ideal, dot = the flock); "NA" where there is no
  standard. In the cards: feed a bird today, eaten, water a bird, livability, FCR and cFCR as lines with company and
  ideal; litter, floor a bird and birds a pan as range lines with ideal, min and max. The Birds graph has the ideal line,
  and the company's and the ideal's birds have the lifted birds taken off (as in the house).
- **What the colours mean**, where they are used: number colours (entered · projected · company · ideal), arrows and
  scores (good · a little off · far off), the radar's shapes, the range lines (min · max), the walk's zones, and the day
  slider now names its periods (Brooding · Growing · Finishing) under its own track.
- **Tabs that stay at the top of Output**: Farm · Glance · Feed · Water · Walk · Air · Birds · Floor · Litter · FCR ·
  Graphs · Book — the one being read is lit; a tap goes there. The page is in the order a day is worked: feed, water,
  walk and air first.
- **Fewer cards** (26 → 15): Feed holds the plan, the pans, the feeding log, how the bags were worked out, what was
  eaten and the first week; Birds holds the start and removals, the trends and the last 3 and 7 days; Growth and evenness
  holds the target, uniformity and the projection check; Air holds outside, what the birds feel, hungry / thirsty /
  panting, the weather switch, the house air, the birds' comfort and what the weather does; Fan settings holds the
  minimum ventilation, the fans by outside air and the controller.

## v49 — 2026-11-04 · The day at a glance with the radar, a time rail, one graph card, less text, no swipe · no DB or sheet change
- **The day at a glance** (top of Output, under the farm window): the performance radar — growth, FCR, livability,
  evenness, appetite, EPEF, each 100 = the company, the breed's ideal drawn thin beside it — and the twelve numbers that
  matter in three columns (weight, gain, FCR, cFCR, mortality, live, lifted, feed, water, kg/m², CV, EPEF), entered green
  and projected amber with the company's under each and an up/down mark; under them the air and hungry / thirsty /
  panting at the time shown. These numbers are only here; the cards below show how they come about.
- **Jump buttons** under it: Feed · Floor and FCR · Birds · House · Graphs · Book — one tap scrolls there.
- **The time rail**: the time slider is now a thin rail down the right edge (00:00 at the top). Touch it and it opens out
  — hours, dark hours shaded, the entries' time (green), now (white dot: tap it to go back to the clock) — and the time
  follows the finger; it folds away again on its own. The time card is gone.
- **Graphs in one card**: pick Weight · Birds · FCR · cFCR · Mortality · Feed a day · Feed total; one larger chart; drag
  along it to read any day (every line's value in a box); lifting days are rose bands with an L badge; Zoom opens it full
  screen (one finger reads, two fingers zoom).
- **Less text**: the floor plan is three short lines (Floor · Pans · Feed), the entry page's banners are one line, the
  long notes under cards are gone (the ⓘ keeps the explanations).
- **No swipe between pages** (by request): the bottom bar changes the page.
- **No bird in the litter and nipple-line drawings.**

## v48 — 2026-11-04 · One page with every number once, a saved day locks again, the plan for a half-empty house, swipe between pages, the litter and the nipple line drawn, a flock book, charts to zoom · no DB or sheet change
- **No folds, no "choose what shows".** The Output page shows everything, grouped under Feed · Floor and FCR · Birds ·
  House · Records, and each number has one place: the "At a glance" grid and the grid under the farm window (which
  repeated each other) are gone; one table, "Flock at HH:MM", holds weight, gain, live birds, deaths, mortality, feed
  eaten and water drunk — entered (with the time they were entered) against projected (at the time shown) and the
  company, the ideal under the name. FCR, cFCR (both) and EPEF are only on the FCR card, density only on the floor card,
  CV only on the uniformity card, litter and ammonia only on the litter card. No drop-downs inside cards either.
- **A time slider for the day**, like the day slider: the page (the farm window's lights and feeders, the weather row,
  hungry / thirsty / panting, the flock table, the litter, the house air) at any time of the day; the green mark is when
  the day's entries were made, the dark hours are shaded; Now goes back to the clock.
- **A saved day locks again** (by request after v47): weights, deaths, feed used, lifting, culls, the barricade and
  diesel lock once saved, so a second hold does not save the morning's entry again; notes and feed received stay open.
  "Unlock day N" (asked once) opens it; it locks again once saved. **The saved time is kept**: saving again (notes, or
  after unlocking) keeps 08:15 unless another time is picked — v47 put "now" on it.
- **The hold button shows the hold**: a fill sweeps across, a ring round the icon closes and the text counts up; let go
  early and it runs back. Before, the fill had no height inside the scrolling Entry page, so nothing showed. It also
  always runs the latest values (it had kept the first ones it was drawn with).
- **One function at a time, with a card that says so**: saving a day, clearing it, repairing / backing up the sheet,
  closing a batch, logging a feeding, settings, sharing, deleting … show "Saving day 45… · 3 s" over the page, and every
  other button waits until it is done (a second press is turned away with a note).
- **Swipe between Entry · Output · Stock · Tasks** (the bar still works).
- **Floor, pans and feedings — a plan for a half-empty house** (or few bags), from first principles, in three steps:
  1) floor — the whole house on a warm day (space sheds heat), the barricade on a cool day with room to spare;
  2) pans — shut pans in a series so each open one has about 45 birds (under 25 the feed goes stale and the pans never
  empty), never more than 2 m to walk, and every pan past a barricade shut; 3) feedings — each pour must fill the open
  pans to the last one (bags to fill = open pans ÷ the pans one bag fills), keeping the feedings for the age while it
  does. Feed today follows the same plan, so the two never disagree. Day 44 of the farm's flock (7,222 birds left,
  20 bags): a warm day — the whole house, pans 1 on · 2 off (38 open a line, 47.5 birds a pan, the furthest walk
  1.87 m), 2 feedings of 10 bags (2.5 a line; 4 bags fill the open pans); a cool day — the barricade at 185 ft and the
  42 pans a line past it shut.
- **Livability and EPEF count lifted birds as sold, not lost.** Livability = (live + lifted) ÷ started; it read 46 %
  on day 44 and pulled EPEF to 220 — now 96.7 % and EPEF about 438 (company 468), on the average of every bird produced.
- **The feeder plan view shows the barricade**: a fence with posts, the floor past it dark ("no birds · pans shut"),
  the pans past it crossed out — always visible in Feed today (no longer folded away), with the pans on and off.
- **Litter, drawn from the side** (new card): the bed's depth over the concrete against the ideal 5–10 cm, coloured by
  how wet it is (wetter and caked under the drinker line), a bird and a pan for scale, a drop from the nipple and
  ammonia rising off the top; with depth, moisture (house and under drinkers), temperature, ammonia and the caked share
  — projected against ideal. A model (no sensors).
- **The nipple line, drawn** (water card): the regulator's sight tube with the water column at the line pressure, a dial
  reading the same, the line at its height over the litter and a bird of today's size drinking.
- **Charts**: lifting days marked (dashed, L); every chart opens full screen ("⤢ Zoom") to pinch into the days, drag
  along them and tap a day; a new "Birds in the house" chart (live present and projected, lifted till date, company);
  FCR and cFCR present lines count the lifting (as the FCR card).
- **Flock book** (new): one line a day like a small sheet — date, live, dead, mortality %, lifted, lift kg, bags, g a
  bird, weight, company weight, CV, FCR, cFCR, kg/m²; entered green, projected yellow, lifting days marked; Day stays
  put while the rest scrolls; tap a day to open it; full screen too.
- **The farm window**: full or quarter width (half removed); the house map layers removed; the words over the window
  are only what is about the window (its size, the birds in view, the time).

## v47 — 2026-11-03 · Lifting counted in FCR, nothing locks, safe loading, one view with a choice of what shows, map layers · **DB 17 → 18 (kept, no clearing)**, sheet schema 7 → 8 (one upgrade, snapshot first)
Made with the farm's live sheet (read only, nothing written by hand): 45 days, 15,664 placed, 7,876 birds lifted on
days 34, 40, 42 and 43 (22,646 kg). A copy of the sheet as it stood is kept beside the APK.
- **FCR counts the lifted birds.** FCR = feed ÷ (live birds × weight + kg lifted till date). On the sheet it went
  1.54 → 1.78 → 2.29 → 3.08 over the lifting days because the lifted meat was left out; now 1.34 (day 34) … 1.50 (day 43).
  Also shown: FCR with the dead counted (deaths and culls × the weight of their day), the kg in the house, lifted and
  dead, and the average of every bird produced ("cumulative body weight").
- **Both cFCRs**, worked out in front of the reader: the company's FCR + (2 − cumulative body weight) × 0.25, and the
  breed curve's (FCR − Ross table FCR at that weight + Ross table FCR at 2.0 kg). What the company's rule means is
  written under it.
- **The birds left after a lifting get their own average**: the morning's weighing grown on to the lifting time, the
  lifted kg taken out, ÷ the birds left (day 34: 2,297 g weighed → 2,345 g at the lifting → lifted 2,390 g → 2,345 g left);
  the days after are carried on from it, and density is on the birds left.
- **Nothing locks.** No 11:00 / 20:00 cut-off, no "saved & locked", no Unlock day: any day up to today can be changed
  and saved again by holding Update (a day to come still cannot be entered). The entry page shows what is saved, when
  and by whom.
- **Time of the entries.** The entry page has "Time of these entries": now (today) or an earlier time picked; on a
  past day the day's own time. It is saved as the weighing time (starts the weight projection) and the new lifting
  time (decides whether the weighing is grown on before the lifted kg come out).
- **Safe loading and saving.** One load or save at a time; a save writes only the cells it changed and merges with what
  another phone entered meanwhile (both phones' entries stay); a draft keeps only what was typed, so a stale draft can
  no longer put back an old value; an unsent edit is never overwritten by a load.
- **Loads by itself** when the app is opened or comes back, when a farm or a flock is opened, and every 3 minutes
  while a flock is open — with a loading bar and a line saying so. **Why it only worked on the farm page:** the sign-in
  token (it lasts an hour) was renewed only by the farm list's refresh; now it is renewed before it runs out and once
  more when Google refuses a read.
- **One view.** Basic / Advanced is gone. The Output page: At a glance (numbers you pick), the farm window, the weather,
  hungry/thirsty/panting, log a feeding, alerts, then sections that fold to one line that says what is in them — Today,
  Feed today, Birds and growth, Lifting and FCR, Space and density, Last 3 and 7 days, Water, Ventilation, What the
  weather does. "Choose what shows" ticks numbers and sections on or off (kept on the phone).
- **Feed today**: one conclusion — "N bags today; F feedings of B bags, X bags on each of the 4 lines" — the number of
  feedings picked right there (best one marked), what a line takes to fill and how much of the open pans each feeding
  fills; how the bags were worked out folds away. "Chart" is now "company" everywhere.
- **Space and density** (new): kg/m² on the floor the birds have (the brooding area while penned, not the whole house —
  the old figure was too low while brooding), the floor a bird has against what it needs today (30 kg/m² hot, 34 warm,
  the cap otherwise), tight · right · roomy, the walk to feed and water, and after lifting the ways to set the floor:
  the whole house, a barricade at N ft, or the whole house with pans shut — with the one to use and why (warm: keep the
  floor and shut pans; cool and roomy: pen the birds) — from day 21 or once birds are lifted (a young flock grows into
  its floor). A barricade field is on the entry page (it holds until changed). The birds in the farm window roam more on a
  roomy floor and less on a tight one.
- **Last 3 and 7 days** (new): eaten and gained against the company, CV first → last, and what to do (e.g. day 33:
  eating 5.6 % under the company but growing 16.8 % over it — keep the ration).
- **Map layers on the farm window** (like a map app): Plain, Body temp, Density, Litter temp, Litter moisture, Ammonia,
  Air temp, Humidity — Projected (today's model) or Ideal — seen from the Top or the Side (the floor to the roof). The
  3D window colours its floor, and shows the air as see-through sheets at floor, middle and roof height. A model, said so.
- **Reception deaths shown properly**: placed, reception deaths and their %, the birds started, mortality with and
  without reception deaths.
- **Weather emojis**: the sky now in the top bar, by the weather row, and on each day of the 14-day forecast.
- **Colours used for what they mean**: weather readings are white (not "Present"), likelihoods and weather effects are
  Projected (not "Max"), the window's density reads kg/m² and ft² a bird.
- **Buttons**: the hold buttons are taller, their words wrap instead of being cut, and a risky one has a red edge.
- **Feedings on the sheet**: a feeding logged under the farm window is kept in the day's new Feedings column, so every
  phone sees it (older ones on the phone still count).
- Sheet schema 8: DailyData gains LiftedAt and Feedings; Computed gains the lifting columns (lifted birds and kg,
  average after lifting, live / dead / produced kg, cumulative body weight, FCR with the dead, cFCR company and breed);
  Formulas explains each. DB 18: liftedAt, feedings and the unsent-columns list (phone only).
- Tests: the real flock to day 44 (FCR through the lifting days, the birds left, density on the floor in use, the
  barricade carried on), the space plan, the 3/7-day reading, a schema 7 sheet upgraded to 8 keeping everything, two
  phones on one day keeping each other's entries, DB 17 → 18, the map layers' directions; every screen re-rendered at
  360 dp and 130 % text. 117 tests, all passing.

## v46 — 2026-10-09 · The original look is back: complete black · installs over a live flock (no database or sheet change)
- **The v45 look is taken back** — it was too colourful. The app is as it was in v44: a pure black screen,
  thin white outlines, the calmer value colours (soft green, amber, blue, violet, cyan, rose), no blue
  accent, outlined tabs and Basic / Advanced switch.
- **Kept from v45**: the day slider with its periods in the track itself (no separate band, no legend),
  in the calmer colours — orange brooding, green growing, blue finishing, red past the planned harvest —
  with the white bar at the chosen day, the white dot at today, and the dot beside "Day N".

## v45 — 2026-10-09 · A new look after Expo's design system; the day slider and its periods as one piece · installs over a live flock (no database or sheet change)
- **The look.** The reference picked by the farm is Expo's own website, built with their open-source design
  system (`@expo/styleguide`, MIT), which stands on Radix Colors. The app now follows its dark theme:
  - the screen is near-black (`#0C0D0E`), not pure black; panels are see-through — a few percent of white
    over the screen — with one hairline and rounder corners, instead of white outlines;
  - values sit on a faint fill, with no outline round each one; far fewer lines and boxes on a page;
  - tabs and the Basic / Advanced switch are one soft bar with the chosen part lighter;
  - one accent, blue (links, the chosen choice, the weather switch, the cursor in a field);
  - the value colours are the same six kinds in the Radix shades: present green, projected amber, ideal
    blue, commercial purple, min cyan, max red.
  The type stays Rubik and JetBrains Mono (the farm's own choice; Expo's site uses Inter).
- **Day slider**: the separate colour band and its legend are gone. The slider's own track is coloured by
  period — brooding orange (days 0–10), growing green (11–27), finishing blue (28 to the planned harvest),
  red for days past it — bright up to the chosen day and dim after it, with a white bar at the chosen day
  and a small white dot at today. The dot beside "Day N" has the colour of that day's period.
- Tests: the slider chooses a day by tap and by an accessibility action; every screen re-rendered at 360 dp.

## v44 — 2026-10-09 · Hungry / thirsty / panting likelihoods instead of the feeder's "empty" time, day clock under the tasks, periods on the day slider · installs over a live flock (no database or sheet change)
- **Why the feeder looked empty too early.** Day 20, 13 bags poured at 08:30 for 1,141 g birds: the app
  showed the feeder empty from 14:26; the farm expected about 16:00. The farm was right, for three reasons
  on the app's side:
  1. it spread the day's feed evenly over the 18 lit hours — but birds with a dark period eat most in the
     hours after the lights come on and before they go off, and least around midday (08:30–16:00 runs
     about 16 % under the day's average);
  2. it used the full chart ration (155 g a bird) although this flock eats about 94 % of it;
  3. it ignored the warm afternoon (31–32 °C outside), worth a few % while it lasts.
  131.6 kg an hour becomes about 100, and 14:26 becomes about 16:10 — between 15:00 and 17:50 if the flock
  eats a good deal faster or slower than expected.
- **The feeder's level, "hours left" and "empty since" are removed.** In their place, under the farm window
  and on it: how likely the birds are **hungry, thirsty or panting** — now, and in 3 hours if nothing more
  is poured. Likelihoods, not readings (there are no sensors): from the feedings logged (the plan's feedings
  while none is logged today), the day's likely intake and when in the day birds eat it, the lights, and the
  heat load from the weather at the farm. The pace is run slower and faster (±18 %) and the cases weighed,
  so a morning feeding shows a rising chance of hunger through the afternoon instead of a minute.
  The birds in the window pant in the same share.
- **"Eaten today"** in the Today card follows the same rhythm of the day (it used the even spread).
- **This flock's response to the weather cannot be read from its records yet**: every day since day 9 had
  an outside high of 31–32.6 °C — too steady to tell hot days from cool ones. What the flock does in this
  weather is already inside its appetite (94 % of the chart).
- **Day clock** moved from the Output page to the **Tasks** page, under the tasks.
- **Day slider**: a colour band under it marks the flock's periods to scale — brooding (days 0–10),
  growing (11–27), finishing (28 to the planned harvest), and any days run past it — with a white mark at today.
- Tests: `FlockNeedsTest` (the rhythm of the day, the farm's morning feeding, waking hungry and thirsty,
  heat), the clock on the Tasks page, the slider's periods.

## v43 — 2026-10-09 · Basic and advanced view, weather acting on the house and birds, entered and projected kept apart, projection lines, three more sheet tabs · **DB v17 (non-destructive)** · sheet schema 7
Checked against the farm's own flock (KGF, September 2026, entries to day 19) — the flock is now a test
fixture, and the projection methods were chosen by replaying it.
- **Basic / Advanced switch** above the day slider (remembered on the phone). Basic: the farm window, the
  weather, the day clock, today's entered and projected figures, alerts, and three short cards — birds, feed
  and water, house. Advanced: everything, as before. In Entry, Basic shows what is entered every day
  (weights, deaths, feed, deliveries, notes); the sampling map, birds weighed one by one, lifting and diesel
  show in Advanced or once they hold a value.
- **Entered and projected never share a box.** "Today" has two columns: Entered (as typed, it does not
  move) and Projected. For today the projected column moves with the clock — weight grown since the last
  weighing, feed and water gone so far, deaths so far, live birds, FCR; for an earlier day it is what the
  app had projected for that day before its entry. Comparison lines show "—" and the projection on the
  line under it until the value is entered. **DB v17**: the time the weights are saved is recorded
  (`weighedAt`), so the weight projection starts from the real weighing time.
- **Weather at the farm** (switch under the farm window, on by default; off = the ideal house as before).
  The weather service's hourly temperature and humidity at the farm's location (kept on the phone for the
  flock's days, also offline) → the house the fans, pads and heaters would give → what the birds feel →
  feed (−1.5 % per °C above comfort, steeper in strong heat), water (+6 % per °C), growth (falls more than
  feed), body temperature, breathing and the risk of losing birds. Sources: Baziz 1996 and Teyssier 2022
  (feed), NRC 1994 (water), Tao & Xin 2003 (body temperature and danger steps). The air comes through one
  interface (sensor → set by hand → weather → ideal), so house sensors can be added without changing the model.
- **Birds in the farm window behave for their size**: mostly lying — about 12 % of the time on the move
  under 0.5 kg, 5 % by 0.9 kg, 4 % above 2 kg; walking at 0.13 m/s as chicks and 0.10 m/s from 0.8 kg
  (Tickle and others 2018; before, they walked about five times too fast and far too often); busiest at the
  feeders after the lights come on and before they go off. In heat they move and eat less, drink more, lie
  apart, hold the wings out and pant; cold chicks crowd together.
- **Farm window labels**: "Body temp" is the body temperature (it is measured at the vent — the two names
  were one number); with the weather on it is worked out for the house's air now. Density shows birds per
  ft² (it only changes with deaths and the barricade) and kg per ft² (grows every day). The birds' sizes use
  the CV — and there is now a CV: estimated from the group weighings when no birds are weighed one by one.
- **Feeding plan, shorter**: bags to pour → times a day → each time → pans; then "how the bags were worked
  out" in four boxes (chart ration → what the flock eats of it → likely eaten, with its range → feed in the
  lines) and one line of proof (plan against entries over the last 3 and 7 days). The rest is under "Each
  feeding in detail". **New method**: the bags entered are bags poured, not exactly eaten (in the farm's
  records one day swings ±19 % around the forecast, three days together ±5 %), so the filter now follows the
  flock's appetite and the feed sitting in the lines together instead of chasing each entry.
- **Ventilation, shorter**: house air (hold, and the house now), fans for the air outside, minimum
  ventilation, the grid, the controller; limits, measurements, litter and the air figures are folded away.
  The two dials stand at the weather at the farm; a dial turned by hand holds for 30 seconds, then goes back.
- **Projected line in every chart** (weight, FCR, cFCR, mortality, feed per day, feed till date): for each
  day what the app projected for it from the days before; after the last entry, the forecast. The Present
  line now holds entries only.
- **Sheet (schema 7)** — upgrades itself as before (snapshot kept, backups upgraded, nothing dropped):
  `Computed` (every value the app works out for a day beside the entries it comes from), `Projections`
  (projected, entered and the miss in %, for weight, feed, FCR, deaths, mortality and live birds — and the
  forecast for the days ahead), `Formulas` (how each value is worked out and from which columns), and a
  `WeighedAt` column in DailyData. The phone and the sheet use the same calculation code.
- **Ideal curve confirmed**: all 50 rows match Aviagen's Ross 308 AP 2022 as-hatched table; days 50–56,
  which the booklet also gives, are now the published rows instead of the model (day 56: 4,446 g).
- Entry: a new day's feed row starts with the variety entered last; the feed-type box shows the code only
  (a long name used to break mid-word).
- Stock: a symbol on received, used and in store. Farms header: the mark is the F of the name ("lockIt"
  follows it) instead of an F beside "FlockIt".
- Tests: `RealFlockTest` (the farm's flock: calculation, projections scored against the entries, the three
  new tabs), `EnvModelTest` (heat, cold, behaviour by size, clock projections, CV from groups), the feed
  forecast, schema 6 → 7, migration v12 → v17, the dials' 30 seconds, the basic view at 360 dp and at 130 % text.

## v42 — 2026-10-04 · The app's own type and theme · installs over a live flock
- **Font** (option A from the sheet): **Rubik** for all text — soft square corners, like the bars of the
  mark — and **JetBrains Mono** for every number, also on the charts, the clock and the farm window, so
  digits line up in columns. Both are bundled in the app (no download at run time) under the SIL Open Font
  License; the licence texts are in `design/fonts`.
- **Theme from the mark**: the comb's red and the beak's orange are the app's accent colours (errors and
  the marker under the chosen tab in the bottom bar); black, white outlines and the value colours stay.
- **Wordmark**: the mark and the name on the sign-in screen and above "Your Farms".
- Value chips: labels a touch lighter so the longer ones fit with the new type.

## v41 — 2026-10-04 · Feed by variety in the sheet, report tabs, any number of weighing spots, forecasts, projection check · **DB v16 (non-destructive)** · sheet schema 6
- **Sheet (schema 6)** — upgrades itself the first time the app opens the farm (a snapshot of the old sheet
  is kept in Drive; backups are upgraded too; nothing is dropped):
  - **DailyData**: each feed variety's bags sit in their own column right beside the total
    (`FeedBagsUsed · Used B1 · Used B2 …`) instead of at the far right; sample locations beyond the fifth
    get their own columns (`W6 · N6 …`) beside the first five, with a `Locations` count.
  - **FeedLedger** (new tab, kept up to date by the app): for every flock day, each variety's bags
    received, used, received and used till date and in store, then all varieties together, and kg.
  - **DailySummary** (new tab): live birds, deaths, culls and lifting with running totals, mortality %,
    locations and birds weighed, average weight, CV, feed bags and kg with running totals, feed per bird,
    FCR, diesel.
  - The two report tabs are rebuilt from the input rows on every save and every repair, and are never read
    back, so an edit made in them cannot corrupt anything.
- **Company chart checked.** All 55 rows match the chart. The chart starts at day 1 (the first day in the
  house: 13 g eaten, 50 g at the end of it); the app starts at day 0 (placement). The weights were aligned
  correctly, but feed and deaths were one day behind: what happens during flock day N is the chart's row
  N + 1. Fixed — today's ration, "eaten yesterday", feed till date, the commercial mortality and the feed
  curves now use the right row. Example, day 11 at 370.5 g: 64.6 g a bird (was 59.5 g).
- **No fixed last day.** A flock has a row for every day up to its planned harvest day, and gets one more
  each day it runs past it, up to day 70. The Ross / Cobb table (to day 49) and the company chart (to day
  55) are carried on to day 70 with a growth model: weight on a Gompertz curve fitted to the table, daily
  feed = maintenance + growth, FCR from those; the company curve grows in step with the breed curve and
  keeps its 180 g a day.
- **Target weight and harvest day** are set on the Output page (Birds → Target and forecast). The card shows
  the day the flock's own weighings say the target will be reached (likely, earliest, latest), the forecast
  weight at the harvest day with its range, and the chance the target is met by then.
- **Flock trends** (new card, from the flock's own records): average daily gain, FCR of the last 7 days, days
  ahead of or behind the standard, first-week mortality, mortality of the last 7 days, and FCR with the
  birds lost counted in. Nothing was removed.
- **Feeding suggestion** in the feeding plan: what the flock is likely to eat today, learned from what it has
  eaten so far (a Kalman filter on its appetite against the plan), the range it will most likely fall in,
  the chance each whole-bag amount is enough, the safe range to load, and whether to keep the plan, give
  more or give less.
- **Projection check** (new card): for weight, feed and FCR, what the app projected against what was then
  entered — the latest check and the average miss over all checks.
- **Colours follow what has been entered.** Weight, and everything worked out from it, is yellow
  (projected) until the day is weighed — also in the animation box and the named birds; live birds,
  mortality and livability are yellow until today's deaths are in; FCR, cFCR and EPEF need both today's
  weight and yesterday's feed; "deaths today" shows — until entered.
- **Weight samples**: + and − add or remove a location (1 to 12); the entry opens with as many as the last
  weighing had. A map of the birds' floor under it shows where to catch them: spread evenly along the
  house, switching sides, with the walk and each spot's distance from the front.
- **Feeding the birds in the animation**: the bags-fed box sits right under the animation, with the time
  of the feeding (now, or pick the time it was given).
- **Day clock**: every hour numbered on the dial; under it the day's totals (how often, how much each time),
  and the whole day in order — time, job, which of how many, bags or litres.
- **Opening and loading**: the app opens on its mark alone in the middle of a black screen, put together
  once; the loading animation is in the middle of the screen and a little bigger, on a soft dark glow.
- **Logo in the repository**: `design/logo.png` / `logo.svg`, shown at the top of the README.
- **Font**: six options with the logo in `design/font-options.png`; the app keeps its current type until
  one is chosen.
- Tests: `DataBackendTest` (layout, upgrade from schema 5, report tabs), `ForecastTest` (curves to day 70,
  chart-day alignment, feed and growth forecasts, trend measures), `MigrationTest` (v12 → v16).

## v40 — 2026-10-03 · New app icon and loading animation (the leaning F rooster) · installs over a live flock
- **App icon**: option 45 from the icon sheets — the letter F built from three white bars, leaning
  forward, its stem a rooster with a red comb, an orange beak and an eye, on pure black. Adaptive icon
  (foreground, black background, a one-colour version for themed icons) and the bitmaps for older phones,
  all generated from one description in `design/make_app_icon.py`.
- **Loading animation**: the mark is put together from its six separate parts, each moved into place
  whole — the stem rises, the top arm and the middle arm slide in from the right, the comb is set down on
  top, the beak comes in from the left, the eye last — held for a moment, then cleared and built again.
  Nothing is cut up, stretched or redrawn. Used for pull-to-refresh (pulling down puts the mark together
  as far as the pull has gone; while refreshing it builds over and over) and for the weather forecast.
- **Start-up screen** is black with the mark (it used the phone's default background).
- Tests: `ScreensRenderTest.loaderFrames` renders the animation frame by frame.

## v39 — 2026-10-03 · No broken words, Stock and Tasks as their own tabs, clock with pictures · installs over a live flock
- **Broken words fixed**: names such as Temperature, Humidity, Moisture and Static pressure were split
  across lines although there was room. The name now has the whole first line beside its value; the
  references (com, ideal, min, max) sit on the line under it and wrap as whole items at large text sizes.
  Labels in front of chip rows are one short word and never break; four chips make 2 + 2 instead of 3 + 1;
  the house / line / pan table has one-word row names; the Ventilation tab has its full name back.
- **Bottom bar: Entry · Output · Stock · Tasks.** Stock and Tasks are their own pages again, no longer
  inside Output. Output tabs are Birds · Ventilation · Feed & water.
- **Stock keeps stock only**: for each feed type Received, Used and In store, the same for all types, the
  godown and diesel. "Needed", "To order" and "Days" are gone, and so are the "order now" and "no B1 in
  store" alerts; the store's own alerts (negative stock, godown over capacity, no deliveries entered)
  show on the Stock page.
- **Day clock**: the outer ring is the day in sections (sleep, light, hot hours) cut apart at their
  edges, with a picture in each; inside it every job has its own lane with its picture at each time —
  walks, feed, water. A bar on the ring marks the time now. Under the dial: what is next (not in the
  middle any more), then one line per job with all its times (next one bright, past ones dim), and the
  sleep and hot hours with how long they last.
- **Animation box order**: the window, then the width buttons and the house map, then the numbers, then
  the named birds.
- **Add task** button was drawn black on black; it is white now.
- **Loading animation** is a plain thin ring until the app's mark is chosen. Twelve icon options are in
  `design/icon-options.png` (source `design/make_icon_options.py`, one SVG each in `design/icons/`).
- Tests: `ScreensRenderTest` renders the Stock page and the whole Output page at 130 % text.

## v38 — 2026-10-03 · Output reordered, day clock, uniformity histogram, ⓘ explanations, new icon · installs over a live flock
- **Output page order**: the animation, then the day clock, then **Today** (weight, FCR, mortality, feed with
  commercial and ideal; live birds, bags to load, water, feeder %), alerts, then the tabs for detail:
  **Birds · Vent · Feed & water · Stock & tasks**. Tasks moved into the Output page (Stock & tasks tab); the
  bottom bar is Entry and Output only.
- **Animation box**: three widths: full, half or quarter of the house × 10 ft. The half and quarter views
  start on the middle feeder line and can be moved on the map. Under the window there is a grid of the day's
  numbers: weight, ideal temperature, minimum ventilation per bird and for the house, NH₃ and CO₂ limits, vent
  (cloacal) temperature range, feet, resting breaths a minute and the panting threshold (air, humidity and
  feels-like stay on the window itself).
- **Day clock** (to look at, not to move): a 24-hour dial with the dark block, the hottest hours, feed loads,
  tank refills, walks and the time now; the middle shows what is next. The times are worked out, not dragged:
  dark is one block ending at 05:00; the first load comes at lights on and the last ends 2 h before the dark,
  so birds never go into the dark hungry; extra loads go to the coolest light hours and never into the hottest
  4 hours or the 2 h before them; the tank is refilled before the birds wake and before the heat; walks come
  after lights on, an hour after each load, at peak heat and before the dark. The times-a-day choice in the
  feeding plan moves the clock with it.
- **Feeding plan in order**: Bags today → Times a day → Each time (bags and per line) → Pans on/off, with
  the times-a-day chips under it. "Max walk" is now **Travel to pan** (and the limit "Max travel to pan").
  No clock inside the plan.
- **Feed correction** (advice only, capped): when weight is more than 3 % under commercial, load up to 5 %
  more (half the gap); when FCR is more than 3 % over commercial and weight is on target, up to 3 % less;
  none in the first week. Shown next to the plan with the bags it would make.
- **Eaten**: feed per bird yesterday and till date (commercial and ideal), bags and kg till date for each
  feed type and in total.
- **Water**: a small tank picture filled to the share of the day's water, "× n" refills, the tank size, fills
  needed and litres each refill; nipple line pressure in inches, height and flow per line.
- **Uniformity**: CV and even birds, then a weight histogram: share of birds in 5 % steps around the
  average with the weights under them, light / even / heavy shares, and lightest / average / heaviest. With
  10 or more birds weighed one by one it shows those birds; otherwise the expected spread at that CV, drawn
  paler and labelled.
- **Bars**: ideal band and tick above the centre line, commercial below, so they no longer overlap; a ring
  dot marks the ideal when there is no reading; units sit next to the value; "=" replaces the orange dash for
  on par; every reading shows "com" and "ideal", with NA where there is no curve.
- **ⓘ explanations** on each card (one per card, not on every line): what it is, the exact formula, what it
  needs, what changes it, and how to keep it right.
- **Loading animation**: a chick pecking beside a filling pan, with no box behind it (pull-to-refresh,
  weather). **New app icon**: the same chick and pan in a white ring on black.
- **Code structure**: new `domain` package for pure rules (`DaySchedule`, `FeedCorrection`) with unit
  tests; ARCHITECTURE.md now documents the layers, patterns, rules for future changes and security notes.
- Tests: `DayScheduleTest`, `FeedCorrectionTest`; `ScreensRenderTest` renders the Stock & tasks tab, the
  quarter view and the ⓘ dialog.

## v37 — 2026-10-03 · Output in three tabs, trend markers, true CV, real numbers in the sheet · **DB v15 (non-destructive)**
- **Output tabs** below the animation, feed log and alerts: **Birds** (flock and deaths, start and
  removals, growth, uniformity, comfort, curves), **Ventilation** (house air, air quality, litter, minimum
  ventilation, fan finder, fans by outside air, controller), **Feed · water · stock** (feeding plan, first
  week, eaten, feed curves, water, store). Related numbers sit together; the overview tiles are gone.
- **Trend markers** on every KPI and every reading with a range: ▲ / ▼ for above / below the commercial
  standard (or ideal / safe range), coloured by whether that is good — green good, orange a little off,
  red well off — and an orange dash when on par (±3 %). Ranges: green dash inside, orange / red outside.
- **Compact KPI lines**: name (and the whole-flock figure), trend marker and value, then commercial and
  ideal in small type, with the slim comparison bar. Commercial and ideal now show for every KPI; ranges
  show min · ideal · max. About a third of the old height.
- **Feeding plan, macro and micro**: feed needed and per bird (vs commercial / ideal), full bags, times a
  day, the pan pattern (filled %, hopper), then one table — House | Line | Pan — for bags and kg per
  feeding, pans on, birds, floor and walk, with the limits; top view, pan drawing and feeding clock.
- **CV checked and corrected**: the old "CV" was the spread between the 5 bucket averages, which hides
  most of the bird-to-bird spread (a 9 % flock read about 2–3 %). Now: an optional field for birds weighed
  one by one (10 or more) gives the true CV and uniformity (birds within ±10 % of the mean); bulk weighing
  shows "spread between locations" under its own name. CV alerts use the true CV only.
- **Entry**: saved values stay on screen and readable (no more grey on black). "Unlock day" (was Revert)
  opens the day with every value kept, so only the wrong ones need changing; **Clear all entries** is a
  separate hold button.
- **Feed varieties kept apart**: the daily recalculation now uses the per-type split you enter (it used to
  put all of a day's bags on the first type) and each type's own bag weight (FCR and stock).
- **Sheet (schema 5)**: numbers and true/false are written as real cell values (no text with a leading '),
  one "Used B1 / Used B2 / …" bags column per feed variety (a hand edit there changes the split and the
  total), and an IndividualWeights column. Older sheets and their backups upgrade automatically once.
- **Animation views**: full width × 10 ft and half width × 10 ft (the half view can be moved across the
  house on the map). Seen from higher, long side left to right; big crowds drawn more simply to stay smooth.
- Tests: `SheetSchemaTest` (per-variety columns, typed cells, true CV), `MigrationTest` (v12 → v15),
  `ScreensRenderTest` (tab renders; scroll position kept in the Feed tab).

## v36 — 2026-09-30 · Backup & repair handles every older sheet, and updates the backup too
- **Sheets are read by column name, not position** (`SheetSchema`): Flocks, DailyData, Tasks and
  _FeedTypes are matched by header, ignoring case, spaces and underscores, and older names are accepted
  (e.g. Deaths → Mortality, Feed Used → FeedBagsUsed). Columns moved, renamed, missing, or a tab with no
  header row all read correctly. Farm and threshold keys match in any case.
- **Missing tabs don't break anything**: the pull reads only the tabs a file has (before, one missing tab
  made the whole farm fail to load).
- **Older sheets are upgraded automatically**, once, the first time the farm is opened or written: the
  sheet is rewritten in the current layout (schema 4) from its own data. Columns the app doesn't know are
  kept at the right under their own names. A snapshot copy of the old sheet is kept in Drive, and this
  farm's backups are upgraded too. It only runs for people who can edit the sheet.
- **Back up & repair rebuilt**:
  1. reads the live sheet, every backup of the farm and the phone's copy (any layout) and merges them, the
     newest row winning (rows only a backup or the phone has are brought back; a task deleted from the
     sheet is not brought back);
  2. copies the live sheet as a safety snapshot;
  3. rewrites the live sheet: missing tabs added, grids grown, all tabs written in one go, then any old
     rows and columns beyond the new data cleared (no tab is ever left empty), and reads it back to check
     every flock, day row and task is there;
  4. rewrites the newest backup the same way and checks it (or makes a new one) — the backup is in the
     current layout, named with the repair time;
  5. only then moves the other backups and the snapshot to the Drive trash.
  If a check fails, nothing is deleted. Feed types and thresholds are read from the sheet and never wiped
  when the phone doesn't have them. The phone then reloads and recomputes from the repaired sheet.
- New farm sheets: schema 4, Flocks and Tasks tabs wide enough for their headers (the Tasks header used
  not to fit and was never written), flocks keep deletedAt.
- Test: `SheetSchemaTest` (older layouts, headerless tab, old keys, merge rules, write-and-read-back).

## v35 — 2026-09-30 · Feed and water clocks, farm window, steady scrolling, clearer plan
- **Feeding clock** (plan step 6) and **water clock** (Water card): 24-hour dials, midnight at the top,
  with the day's feeding or refill times on a ring. Drag the ring round and every time moves together
  (the gaps stay the same, 15-minute steps; kept on the phone per farm). A green pointer on the rim is the
  time now, a grey band is the lights-off period, the middle shows the next time and hours to it.
- **Water refills × (1–4)**: refills = tanks the day's water needs × the multiplier, spread evenly; set it
  with the chips under the water clock (saved to the farm, synced).
- **Farm window** (the animation): a 3, 5 or 10 ft square of the real house with the real feeder lines,
  pans on and off by the day's pattern, sensor pans, drinker lines with nipples every 0.82 ft, the
  barricade and house walls where the window reaches them. Birds at the flock's real density (131 in
  10 × 10 ft at 1.31 birds/ft²); sizes that would hold more than 320 birds aren't offered. Four birds are
  named and followed in a table (weight, fullness, what they're doing); the rest are drawn simply. Pans
  fill along the line from the hopper after a feeding; each pan takes only as many birds as fit its rim.
  The map under it is the whole house at its real shape: drag or tap it to move the window. The view
  size and bird count are written in the corner. Turn, tilt, zoom and taps as before.
- **Scrolling through days keeps your place**: the card at the top of the screen stays there when the
  day changes, even when cards above it change height (and after days with no data).
- **Hold buttons show progress**: a white fill sweeps across with a bright edge and a %, the button
  presses in, the phone ticks at the start and buzzes when done, and it flashes "Done". The task check
  circle fills round in white.
- **Feeding plan, plainer**: no feed-change note in the title; steps are Feed needed today → Bags to give
  (full bags, above need, times a day 2 / 3 with Best / Also OK / Not safe) → Each feeding (bags, bags per
  line, kg per line) → Pans on and off (pattern, on / in area / feed pans, pans filled %, left in hopper)
  → One pan covers (birds vs max, floor ft², walk vs max) → Feeding clock.
- **One pan covers drawing** redone: one highlighted cell with its birds as dots, its length marked on top,
  the line gap on the right, the pan spacing under two pans (labels on dark backing), the furthest walk
  and the 2 m ring.
- Text one step larger throughout (Material sizes + 1 sp, value chips 15 sp).
- Tests: `ScreensRenderTest.dayChangeKeepsSection` (the plan title stays put across day changes),
  `CoopFeedTest` (window over a feeder line: pans fill to their rims), `CoopInteractionTest` (density,
  map drag).

## v34 — 2026-09-30 · Pan series from the farm's own layout, per-pan coverage, interactive coop · **DB v14 (non-destructive)**
- **Feeder layout settings** (Farm settings → Drinkers & Feeders): bags to fill 1 line now takes decimals
  (e.g. 3.3), feed pans per line (sensor pans not counted), sensor pans per line, pan spacing (ft),
  feeder line gap (ft, 0 = width ÷ lines). Line length = (feed pans + sensor pans) × spacing. Synced to the
  sheet's _Farm tab. Migration keeps every farm, flock and day (the old whole-number bags value is copied).
- **Pan on/off series for any farm**: the day is fed in whole bags, never more (15.27 → 16). Each feeding
  pours the same on every line; the plan picks the most open safe series of consecutive pans (all on,
  4·1, 3·1, 2·1, 3·2, 1·1, 2·3, 1·2, 1·3) whose open pans that pour fills all the way to the last one
  (3 % slack for the 3–3.3 bag spread), repeated from the hopper to the barricade. Safe = furthest walk
  to an open pan ≤ 2 m (half the line gap across, half the gap between open pans along) and birds per
  pan ≤ the size-scaled limit. Both 2 and 3 feedings are worked out; the best is marked and the other is
  a tap away. Example shed (unit-tested): 112 + 2 pans, 3.3 bags a line, 16 bags → 2 × 8.00, 2.00 bags a
  line, **3 on · 2 off, 68 of 112 pans**, 56.3 birds a pan, 1.87 m walk; 3 feedings → 1 on · 2 off, 38 pans.
- **One pan covers**: the floor each open pan serves in the repeat (line gap × repeat ÷ pans on) with its
  birds at today's density, the load (all birds ÷ open pans) against the max, and the walk against 2 m —
  with a true-scale drawing of the series, each pan's cell with its ft² and birds, pan spacing, line gap,
  the furthest walk and the 2 m ring. The top view shows the sensor pans at the far end.
- Plan steps: 1 Required → 2 Day in whole bags + feedings (2 / 3) → 3 Each feeding (bags, per line, kg
  per line) → 4 Pan series (series, on / in area / feed pans, filled %, hopper bags, top view) → 5 One pan
  covers → 6 Times.
- **Coop is interactive**: drag sideways to turn it (it keeps spinning a little), two fingers to tilt and
  zoom, double-tap to square it up; the far walls follow the angle. Tap a bird (it flaps and calls; its
  weight, % from the flock mean and fullness show), tap the floor (grains land; nearby birds come to peck,
  the curious one from furthest), tap the feeder (it rattles, birds come), tap the drinker (ripples, the
  nearest bird drinks). Feed runs down the tube after a feeding and the pan fills smoothly; crumbs fly
  when birds eat, dust when they scratch; resting birds breathe; birds keep apart; names never overlap.
- Tests: `CoopInteractionTest` (projection round-trip, grains, swipe/tap/double-tap renders), `FeedPlanTest`
  (example shed, never more than the day's whole bags), `MigrationTest` (v12 → v13 → v14).

## v33 — 2026-09-30 · Whole-bag feeding plan, birds eat when fed, rows aligned
- **Feeding plan in whole bags, in order**: 1 Required today (projected / commercial / ideal bags and
  g/bird) → 2 Plan (bags rounded up, feedings, extra) → 3 Each feeding (bags, bags per line, pans per
  bag) → 4 Pans on each line (pattern, on / in area / on line, top view) → 5 Check (walk and birds per pan
  against their max) → 6 Times. Bags are poured per line in whole or half bags; the plan takes the
  fewest bags that cover the day (2 feedings minimum, up to the age's number), then the most open safe
  pattern those bags fill. Example (unit-tested): day 11, 15.27 bags needed → 16.00 bags = 2 × 8.00,
  2.00 bags a line, 2 on · 1 off, 40 of 60 pans. All values still shown with decimals.
- Overview "Feed bags" tile and "Given today … of …" show the planned (rounded) bags.
- **Coop birds eat when feed is logged**: every awake bird heads to the feeder and fills up there;
  fullness only rises while eating and drops as they digest.
- **Aligned rows**: every value row keeps the label column, so chips line up down each card; the
  comparison bar is one track (commercial ±5 % band, commercial and ideal ticks, the flock's dot) under
  the chips.
- Test: `CoopFeedTest` (birds go to the feeder and eat after a feeding).

## v32 — 2026-09-30 · Black and white UI, pan plan rebuilt, no weather inside
- **Pan on/off plan rebuilt** (numbers and the top view only, no instructions):
  one bag fills (pans per line ÷ bags per line) pans — 20 on a 60-pan line that takes 3 bags. Each
  feeding = day's bags ÷ feedings for the age (5 / 4 / 3 / 2). The plan picks the most open pattern
  (all on, 3·1, 2·1, 3·2, 1·1, 2·3, 1·2, 1·3) that one feeding fills completely, keeps every bird within
  2 m of an open pan, and stays under the birds-per-pan limit (Ross 45–80 for grown birds, scaled up
  for small birds by weight^⅓). If nothing fits, it tries one feeding fewer. Example (unit-tested):
  day 11, 16 bags → 2 feedings × 8.00 bags, 2 on · 1 off, 40 of 60 pans a line. The old "charge the
  lines" step is gone.
- **No weather for anything inside the house**: no "birds feel now", no house humidity from weather,
  fan finder and cooling grid start from the season's typical day, feedings follow age only.
- **Coop**: Wake / Sleep button while the lights are off; box size and text follow the screen width;
  grey labels, coloured numbers; feeder and drinker drawn as white outlines.
- **Pure black UI with white outlines**: every card, button, chip, tab and the top bar; colour only on
  numbers and on the Present / Projected / Ideal / Commercial / Min / Max markers. Emoji-free.
- **Fits small phones and large text**: value chips wrap to fit (3 per row at 360 dp), tiles drop to 2
  per row on narrow screens or ≥ 110 % text, legend in two rows, chart and coop text sized for the screen.
- **Less text, fewer parameters**: explanatory notes removed from Output; sections trimmed.
- Render tests for every screen at 360 dp and 412 dp and at 130 % text (`ScreensRenderTest`);
  feeding-plan unit tests (`FeedPlanTest`).

## v31 — 2026-09-30 · One-page Output, coop animation, pan patterns
- **One page, no topic tabs**: Overview (coop animation, feed entry, alerts, key numbers, growth),
  then Feed, Ventilation, Mortality and Environment as you scroll. Close batch at the bottom.
- **Coop animation** (small 3-plane box on black, only the floor and birds move): 3–4 birds with their
  own character (curious, big eater, lazy, chatty). Their weights are spread by the flock's CV around the
  live average weight; age changes size, colour, comb and behaviour (chicks busy, big broilers rest).
  Lights follow the lighting programme by the clock (dark 23:00–05:00 at 18 h), and the birds sleep in the
  dark. Floor shows a 0.5 m grid and the 2 m reach ring. In-box text: birds, weight, CV, air, RH, feels-like,
  wind chill, static pressure, litter temperature and moisture, body temperature, water temperature and pH
  (ideal values where there is no sensor), feeder level.
- **Feeding log**: type the bags poured and press Enter. The one feeder in the animation fills and empties
  at the flock's real intake rate (company curve at the flock's weight, eaten during the light hours);
  when it runs dry the birds get hungry step by step — crowding the feeder, calling, then slumping.
- **Farm top view**: every feeder line (hopper → pans → motor) and drinker line at the farm's aspect ratio,
  the brooding barricade, and which pans are on or off today. Scrolls sideways for long houses.
- **Feeder line length = pans × 0.76 m (2.5 ft)**, not the house length; lines spread evenly across the
  width with drinkers between feeders.
- **Pan on/off patterns**: all open, 2 on · 1 off, 1 on · 1 off, 1 on · 2 off — the app picks the most open
  pattern that keeps every bird within 2 m of feed and ≤ 80 birds per pan (45 above 3.5 kg), then checks the
  feed needed to reach the last open pan (auger tube + pans) against one feeding, else the day's ration;
  if nothing fits it says to pour the far pans by hand.
- **Reception deaths fixed**: they only reduce the entry flock. Mortality % and livability now use the
  entry flock (placed − reception), and the Output no longer adds reception deaths to mortality.
- **Close batch**: saves every unsent day to the sheet, then marks the batch closed and read-only locally
  and in the sheet. Lock / unlock now also reach the sheet (before, a refresh could undo them).
- **Flock list**: running batches first, newest on top (batch numbers stay in creation order).
- **Day bar**: < and > buttons at the ends of the day slider.
- **Matte black glass UI**: black background, transparent panels with thin white outlines, light value
  colours; emojis removed throughout.

## v30 — 2026-09-29 · Clearer topics, feeding plan, sheet-first refresh — **DB v13 (no wipe)**
- **Sheet edits are never skipped**: on every refresh the Google Sheet's day rows replace the phone's
  copy (except a day saved on the phone that hasn't reached the sheet yet — it is kept and re-sent).
  Cells are read as real values, so numbers typed or formatted in the sheet ("1,200", "12.5 kg")
  read correctly. A hand-edited FeedBagsUsed rescales the per-type breakdown to match.
- **Database v13 upgrades in place** (new columns only) — the flock is kept, nothing is re-pulled.
  A unit test builds a v12 database with data, upgrades it and checks the rows survive.
- **Six colour-coded value kinds everywhere**: Present (green), Projected (amber), Ideal (blue),
  Commercial (violet), Min (cyan), Max (rose). Every number sits in a chip that names its kind.
- **Macro + micro in one place**: per bird and whole flock/farm/house on the same row; no parameter is
  shown twice across a topic. Hero tiles removed (the topic tile carries the headline).
- **Comparison bars show both bands**: commercial ±5 % (violet) and ideal ±5 % (blue).
- **Range bars** for min / ideal / max parameters (temperatures, humidity, air quality, water, space).
- New emojis: 🌀 Ventilation, 🥣 Feed & Water.
- **Ventilation**: minimum-ventilation card (needed vs delivered air per bird and whole house, timer,
  air changes, draught limit); **fan finder** with two rotary dials (outside temperature and humidity)
  showing fans to run, air per bird / house, air speed, house air vs min/ideal/max, felt temperature,
  heaters and pads; **3 × 3 cooling grid** (3 temperatures × 3 humidities, tap a cell to load it into
  the dials); controller & fan capacity card. The messy three-scenario block is gone.
- **Environment**: inside targets only — the house is no longer estimated from the weather (outside
  air is shown labelled "outside"). New: litter/floor temperature and moisture, body (vent)
  temperature and foot temperature ranges by age, light intensity, air-quality range bars.
- **Birds**: KPIs with per-bird and whole-flock rows (weight, gain, FCR, cFCR, EPEF, mortality);
  birds-today card without repeats; growth detail; space as range bars.
- **Feed & Water — feeding plan**: feed today (to give vs commercial vs ideal, per bird / farm kg /
  bags), feedings by age and heat with times, bags per feeding and per line, bags to charge the open
  part of the lines, how far a feeding reaches into empty pans (pans fill in order from the hopper),
  pans open, birds per pan vs Ross 45–80, daily clean-out advice from day 10.
- **First week card**: feeder trays (Ross 1 per 100 chicks) and manual drinkers (12 per 1,000) to keep
  each day with a removal schedule, feed paper area (≥ 70 % of the brooding area, out by day 4), and
  when the birds' breast reaches the pan lip.
- **Water**: per bird / farm / tank fills for today, hot and cool days; birds per nipple; Ross nipple
  flow by age; water temperature 18–21 °C (Ross).
- **Stock**: each feed type separately (received, used, in store, kg, needed to lifting by phase,
  to order, days left) plus all types; godown capacity bar with free space.
- **Farm settings**: godown capacity (bags), manual feeders (trays), manual drinkers, nipples per
  drinker line, pan lip height (cm).

## v29 — 2026-09-28 · Output by topic
- **Output rebuilt as five topic tiles** — 🌬️ Ventilation, 🌡️ Environment, 🐔 Birds,
  🌾 Feed & Water, 📦 Stock. Each tile shows an emoji, one headline value and an alert badge
  (✓ / count, amber = watch, red = act). Tap a tile to see that whole topic.
- **Every topic shows macro and micro**: per bird, whole farm/house, today, till date and %,
  wherever it applies. Every parameter from the old tables is kept, and nothing is hidden in
  a folded pane (the "Detailed tables" section is gone).
- **Value tags with colour codes** on every number: Present (green), Projected (amber),
  Ideal · Ross (blue), Commercial · company (violet). Legend at the top.
- **Both curves kept everywhere**: Ideal (Ross 308) and Commercial (company chart) side by side
  in KPI bars, tables and charts. New chart: cumulative feed per bird.
- **Exact decimals everywhere**: values always show fixed decimals (e.g. 24.0, 1,298.8, 0.63),
  never rounded to whole numbers. Only head counts of birds stay whole.
- **Ventilation animations**: top view of the house with spinning fans, a blinking timer fan
  (sped-up ON/OFF) and air streaks that move at the air speed at bird height. Shown for right
  now, minimum ventilation, and the coolest / middle / hottest hour of the day (forecast, or a
  typical day for the farm's season), each with fans to run, air speed, house temperature and
  humidity, what birds feel, heaters and pads.
- **Stock drawn as sacks** (filled = in store, faded = used) per feed type, with days left for
  the current phase, totals, still to order, and diesel.
- **Alerts per topic**: mortality vs commercial, weight/FCR vs commercial, uniformity, space,
  feed eaten vs commercial, missing feed entry, water pH/temperature, negative stock, days of
  feed left, felt temperature, heater capacity, air speed, NH₃, CO₂, O₂, static pressure, humidity.
- Larger text for labels and values (no more 9–10 sp text on Output).
- Mortality benchmark: the industry curve sits *below* the company standard, so it is shown as
  the Ideal, and alerts now compare against the company standard.
- Render test `OutputVisualsScreenshotTest` shoots every topic.

## v28 — 2026-09-28 · Company standard, corrected curves
- `CompanyStandard`: the company's all-branches chart, days 1–55 (BW, gain, FCR, cFCR,
  feed/day, cumulative feed, mortality, feed phase, ±5 % tolerance from day 28).
- **Feed to give** now follows the company feed curve at the flock's weight (Ross intake ran
  ~20 % below what commercial flocks eat).
- Brooding temperature curve corrected: 33.0 °C for a 42 g chick; lighter chicks brooded warmer.
- Controller engine: 20-level ladder, floor air-speed factor 0.80 (sensors ~1 ft above litter),
  SAFE = MIN, MAX = age cap + 2 fans.
- Output: KPI scorecard (Actual vs Company vs Ross), tap-to-inspect charts, simple ventilation
  card; level-programming cards removed.
- Miscellaneous notes are bullet points: duplicates blocked, reuse chips from the last 14 days.

## v27 — 2026-09-27 · Level controller, per-field locks — **DB bump (v12)**
- IB-style level controller model (`IbController`): ladder, per-day SET/HEAT/MIN/MAX/SAFE,
  felt temperature, heat + moisture balance of the house.
- Per-field entry locks (weights / mortality / feed lock separately; SavedFields column 50).
- Unsaved entry text survives leaving the app (drafts); counts carry forward.
- Output ledgers (Today / Till date / Plan), exact decimals (`Fmt`), feed stock colours,
  ventilation-now card with hourly forecast, humidity next to temperature in the top bar.
- Duplicate farms fixed (backup copies were imported as farms).
- Back up & repair: merges newer rows from backups, grows the sheet grid, verifies, trashes old
  backups.
- Fix: wet-bulb formula used degrees instead of radians.

## v26 — 2026-09-25
- EPEF, water temperature and litter moisture.

## v25 — 2026-09-25 · Minimum ventilation fixed
- Min-vent keyed on body weight (Ross cfm/bird × 1.3 × calibration); was age-keyed and ~35–40 % low.
- The day's min-vent timer is always stored (warm days no longer replace it with "Continuous").
- ON-time floor 50 s; OFF stretched instead (cycle cap 600/500/450 s).
- First controller-ladder model; fan switch-on order 5,3,7,1,9,2,4,6,8,10.
- Air-quality ideals (CO₂, NH₃, CO, dust), feed phase, 7-day weight multiple.

## v24 — 2026-09-22
- Day slider cleanup, "Today" pill.
- Ventilation used hard-coded defaults instead of the sheet's _Config — fixed.
- Tunable water-refill and min-vent calibration factors (**DB bump v11**).
- Back up & repair sheet (Farms ⋮ menu).

## v23 — 2026-09-22 · Task planner — **DB bump (v10)**
- Task planner with day ranges, recurrence and OS notifications (snooze / complete).

## v22 — v20 — 2026-09-22
- v22 smoother performance graphs, no early FCR spikes.
- v21 fixed metric layout collisions; FCR / mortality "settling" before day 7.
- v20 smaller word values in metrics.

## v19 — 2026-09-22
- Topic-wise dashboard, thermodynamic parameters, entry hold-buttons (disable cut-off lock,
  revert day), 14-day weather forecast.

## v18 — 2026-09-22
- Lock-out fix, hold-to-save, kg/ft² density, moving brooding barricade.

## v17 — 2026-09-21
- Present / Predicted / Ideal colours for values.

## v16 — 2026-09-21 — **DB bump (v9)**
- Pull-to-refresh, entry lock after save, multiple feed types used per day, 3 task blocks,
  bird-size chart, cleaner dark theme.

## v15 — v14 — 2026-09-20/21
- Google Sheets is the authoritative workspace: verified writes, every write checked.
- Cross-device farm index in Drive appDataFolder.

## Before v14 — 2026-09-19/20
- Sign-in, Farms → Flocks → Flock navigation, dark theme, placement time and transit
  mortality, farm hardware settings, measured daily inputs, Output gist card, feed plan,
  delete / recycle bin, date & time pickers, committed debug keystore.
