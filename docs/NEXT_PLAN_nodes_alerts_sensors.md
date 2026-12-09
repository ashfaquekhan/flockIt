# FlockIt: next plan (nodes, alerts, sensors). Proposal only, no code changed

Date: 2026-12-10. Based on v83 (`58e6925`).

## 1. Bug: the app lists other files from Drive

**Where:** `sync/SheetsSyncManager.kt` → `syncUserFarmsFromDrive()`, around line 1297.

**Why it happens:** once the account has granted `drive.metadata.readonly` (v59, so shared farms show up), the listing becomes *every spreadsheet in the whole Drive whose name contains "FlockIt"*.

Each listed file is then accepted as a farm if it passes `validateCompatibility()`. A file passes if either of these is true:
- its `_Meta` tab says app = FlockIt
- it has `_Meta`, `DailyData` and `Flocks` tabs

So the following all get imported as farms:
- **Copies** of a farm sheet ("Copy of FlockIt - KGF", or copies in other folders).
- **Safety snapshots** tagged `flockitKind=snapshot`. `isBackupFile()` only checks the `flockitBackupOf` key and the two name prefixes. It does not check `flockitKind`, so a renamed snapshot slips through.
- **Any old test sheet** with those tabs.

A second problem: there is no paging (`pageSize`/`nextPageToken`), so past about 100 files some real farms can go missing.

**Proposed fix (small, safe):**
1. Make **the appDataFolder index plus `appProperties {app: FlockIt, kind: farm}`** the only way a farm is discovered.
   - Query: `appProperties has { key='flockitKind' and value='farm' }`.
   - Tag every existing farm the first time its owner opens it.
   - Untagged "FlockIt" sheets go to a *"Found on Drive, add?"* list. They are never added on their own.
2. `isBackupFile()` also returns true for anything tagged `flockitKind` = `backup` or `snapshot`.
3. Page through `files.list`.
4. Add a one-time clean-up action that unregisters the stray farms, locally only. Nothing is deleted from Drive.

## 2. Feature requests: where each one goes

| # | Request | Where it fits now | Notes |
|---|---|---|---|
| 1 | **Air inlet hole size**, worked out like the pressure details | `domain/Ventilation.kt` | Inlet area = fan airflow ÷ inlet speed. Speed v = Cd·√(2·ΔP/ρ), with Cd ≈ 0.6 and ρ ≈ 1.2. Example: 20 Pa gives about 3.5 m/s. Show the total inlet area, then the area per inlet and the opening in cm for the flap size the farm enters. |
| 2 | **Feed trim %** (genetics, growth speed). **Growth-rate and cFCR goals per day** | `FeedCorrection`, `CompanyStandard` | Two farm settings: `geneticsTrim%` and `growthTrim%`. They multiply the standard curve and are shown as a trim on the standard, never hidden. Add a goal table per day (ADG or weight, cFCR) that the user can edit. It defaults to the standard, and any day can be overridden. |
| 3 | **House low** (only high is shown now). **Min and max for sensor and GPS** (only avg is shown) | `Daos.kt:245` already works out `minT`. Weather days have `outTempMin` and `outTempMax` | Mostly a display gap. `minT` and the GPS min and max already exist in the query or the entity. Quick win. |
| 4 | **Alert checks**: nipple line cleaning, raking, brooding area change, nipple and feeder line height, nipple pressure height, mortality too high, weight too low, and others | `notify/FarmWatch.kt`, `TaskNotify.kt` | Should become the first use of the rule layer in §3. Each alert fires at one of three times: **after today's entry** (weight, mortality, feed, water), **at the midday check** (air, sensors) or **by age** (line heights, brooding area, raking). Each alert has a priority, a cool-down and a "done" state, so only what matters at that moment shows. |
| 5 | **Multiple temperature sensors.** Show each one that is turned on. Each sensor's place (height from the floor, distance along the house; always mid-width). **Heat-map animation** | `SheetSchema.parseSensors`, `sensor_readings` has one `avgTemp` | Needs a sensors table (id, enabled, height m, length m) and a per-sensor reading column or tab. Heat map: interpolate across a length × height grid using inverse-distance weighting, and animate over the day's readings. The node already sends each sensor separately, so this is wiring work. |
| 6 | **Caution mark on values that aren't confirmed** | the kit in `OutputUi` | Every value gets a *confidence* (entered, measured, from the standard, assumed or not confirmed). The kit draws a ⚠ for "not confirmed" in one place. That way every card gets it without separate edits. |
| 7 | **Feed suggestion adjusted for temperature**, shown the same way as the others | `BirdEnvironment` (air → heat load → feed) already has the maths | Show it as its own suggestion line, for example: "Feed: standard X, temp-adjusted Y (−n % at 31 °C)". Use the same kit and ⓘ style as the current feed advice. |

## 3. The modular "node" idea: what has been proven to work

What you described: every parameter, time, measurement or event is a node with properties. Properties can be shared and the list of them can grow. A core links the nodes and makes decisions. Adding a feature then means adding a node or a relation, not new code paths.

Four proven patterns cover this between them. None of them alone is the whole idea.

| Pattern | Where it is proven | What we take from it |
|---|---|---|
| **Thing → features → properties** (digital twin) | Eclipse Ditto, W3C Web of Things, Brick Schema / Project Haystack for buildings | A node is a generic handle. Its *features* (its property groups) are what give it meaning, and they can be added at any time. A `definition` points to a shared type, which is how nodes share properties. |
| **Entity-Component-System (ECS)** | Game engines; proposed for IoT brokers and digital twins | *Composition over inheritance.* A node is only an id plus components (Measurement, Range, Unit, Position, Schedule, Confidence, Priority). **Systems** are the logic that runs on every node with a given set of components. Shared properties are the same component on many nodes. |
| **Trigger → condition → action rules, stored as data** | Home Assistant automations, ThingsBoard rule chains, Node-RED | The decision-making ("the core") is a list of small rules kept as data, not code. Adding an alert means adding a rule row. |
| **Reactive dataflow graph** (recompute what changed, spreadsheet-style) | Spreadsheets, and FlockIt's own `FlockCalc` and sheet report tabs | Derived nodes (FCR, heat load, temp-adjusted feed) are edges from inputs, worked out incrementally and in a fixed order. |

**What not to use:** a general Rete or Drools rule engine on the phone. Rete is heavy on memory, and a 2023 IoT study found that rule engines built on it handle constantly changing sensor data poorly. A free-form "everything links to everything" graph is also a bad fit: it is hard to test and you can't explain a decision from it.

### Proposed shape (fits the app's rule that domain code is pure Kotlin with tests)

```
Node      { id, type, label, components: Map<ComponentKey, Any> }
          types: Measurement · Setting · Event · Task · Derived · Alert
          components: Unit, Range(min,max,ideal), Source(sensor/entry/weather/standard),
                      Confidence(confirmed?), Position(height,length), Schedule(age/time),
                      Priority, Trim(%), Goal(per day) … (the list can grow; unknown keys are kept)
Edge      { from, to, relation }   relation: feeds · limits · compensates · triggers · groups
Rule      { id, trigger: AfterEntry | Midday | AgeDay(n) | Threshold(node) | Event(node),
            condition: expression over node values, action: Alert | Task | Suggestion,
            priority, cooldown, enabled }
Core      1) read the input nodes → 2) work out the derived nodes in graph order (pure functions,
          the existing domain objects become the "systems") → 3) run the rules due now
          → 4) rank and merge the results into one "Needs attention" list.
```

- **The existing code is not thrown away.** `BirdEnvironment`, `FeedCorrection` and the rest become *systems* registered against node types. The graph only says what feeds what.
- **Storage:** the node, edge and rule definitions live in one JSON registry, with a `_Nodes`/`_Rules` tab on the sheet. They are versioned like `SheetSchema`, so a farm can add a rule or sensor without an app update.

### How to get there without breaking a live flock (strangler pattern)
1. **Phase 0:** the Drive discovery fix (§1), plus the quick display wins: house low, sensor and GPS min/max, the ⚠ for unconfirmed values, and the temp-adjusted feed line.
2. **Phase 1:** a **rule layer only.** Add `domain/rules/` (Rule, triggers, evaluator plus tests) and move the alerts from §2 #4 into it. Nothing else changes.
3. **Phase 2:** **node registry** for sensors: several sensors, positions, enable/disable, then the heat map.
4. **Phase 3:** wrap the existing derived values as nodes one by one: feed trims and goals, inlet sizing. Each step is its own release with tests, and the old path is removed only once the new one matches it.

## Sources
- Eclipse Ditto, Thing and Feature model: https://eclipse.dev/ditto/basic-feature.html
- ECS for digital twins: https://software-analytics-visualisation-team.github.io/savant/knowledge-hub/ECS/paper.html
- ECS in an IoT broker (DFKI): https://www.dfki.de/fileadmin/user_upload/import/13494_IoT_Broker_Architecture_ECS_Final.pdf
- Adaptable IoT rule engine (Rete's limits, ThingsBoard rule chains): https://arxiv.org/pdf/2310.05493
- Rete algorithm: https://en.wikipedia.org/wiki/Rete_algorithm
