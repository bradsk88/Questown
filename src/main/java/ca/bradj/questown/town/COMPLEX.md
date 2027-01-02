# town — the flag's tick, its wake, and the town state it keeps

## Flag tick — throttles and profiling

Every town flag ticks on **every** game tick. Two independent throttles decide how
much of the tick actually runs, and `TickProfile` measures what it cost. The
motivating measurement: a flag tick averages ~430us but has a 4.5ms p99 and a
23ms max — a **stutter** problem, not a TPS problem, so the tail is what gets
recorded.

### Happy path

```mermaid
flowchart TD
    MC["TownFlagBlockEntity tick<br/>(every game tick)"] --> Wrap["AbstractTownFlagTicker.tick<br/>nanoTime start / finally profileTick"]
    Wrap --> Inner["tickInner(data)"]

    Inner --> Stored["phase updateStoredData<br/>→ TownFlagTicker.updateStoredData<br/>→ TownFlagState.tick"]
    Stored -->|"changed"| New["phase handleNewStoredData<br/>(invalidate possibleWork, item/job quests)"]
    Inner --> PerTick["phases: workHandle, quests, biomes,<br/>healing (bed-boost decay), possibleWork, roomsHandle<br/>(every game tick)"]

    PerTick --> Gate{"isFlagTick?<br/>gameTime % FlagTickInterval == 0"}
    Gate -- no --> Exit["return (still profiled)"]
    Gate -- yes --> Heavy["phases: updateWorkStatuses,<br/>asapRewards, pois"]
    Heavy --> Vil["tickVillagers(signals)<br/>→ moods, learning,<br/>SimpleVillagerHandle: hunger + injury healing"]
    Vil --> Econ["applyNewEconomicsData"]

    Wrap -.finally.-> Prof["TickProfile.INSTANCE.record(nanos)<br/>+ TICK_SAMPLING_RATE average (now us)"]
```

- **Profiling wraps every exit path, not just the full-tick one.** The heavy
  phases are gated behind `FlagTickInterval`, but `updateStoredData` runs on all
  ticks — measuring only full ticks would hide the per-tick cost entirely.
- `TickProfile` is a **disabled-by-default, process-wide singleton**; `enable()`
  is called only by the `perf/*` autotest scenarios, so the production path pays
  one boolean check per phase. Process-wide is deliberate: it is a dev
  measurement tool, and the arena runs one town at a time. If several flags tick
  while it is enabled, their samples fold into the same buckets — which is how
  the cross-run arena residue described in the perf notes shows up as a phase
  sample count that is a multiple of the tick count.
- **A whole-server-tick stall is invisible in the flag-tick buckets.** A flag tick is only one phase of the server tick, so a 2s "Can't keep up" can happen while the flag tick stays fast and the flag-tick buckets never show it. `TickProfile` carries a second sample set (`serverMicros`) fed by `ServerTickProfiler` on the `ServerTickEvent` START/END boundary; `describeStallAttribution` splits the worst server-tick against the flag-tick to localize the rest. Same dev-only enable guard; read by the `perf/*` autotest and the `qt tickprofile` command.
- Timings moved from `System.currentTimeMillis()` to `nanoTime`/microseconds — at
  ms resolution a 400us tick rounds to 0 and a rare spike averages away.
- **Two unrelated things are called "healing" on this map.** The per-game-tick
  `healing` phase decays temporary healing-*bed boost* factors
  (`tickHealingHandle` → `HealingStore.tick`). Villager *injury* healing is
  `SimpleVillagerHandle.tickDamage`, inside `tickVillagers`, below the gate — that
  is the one the interval table further down applies to.

### Sleep gate and the held-run keep-awake

`tickInner` runs the flag's full tick only while the flag is awake. The awake
decision is `allPlayersLeftArea` in `TownFlagTicker`: it returns true, the flag
sleeps, when no player is within `TOWN_TICK_RADIUS`, and false, the flag stays
awake, when one is. The POI scan (`tickPOIs`) is a full-tick phase, so a
sleeping flag does not scan for POIs.

Held autotest runs keep the flag awake. When `-Dquestown.autotest.hold=true`,
`allPlayersLeftArea` short-circuits to false before the player-distance check,
so the flag ticks from server start, before any player joins. That is what lets
the headless `village/self_sufficiency` watchtower's seeded lit campfire be
detected by `tickPOIs` and the campfire quest self-complete without a client
(see the watchtower seed in `commands/test/COMPLEX.md`). The branch is gated on
the test property, so real game behavior is untouched.

What a stopped (sleeping) flag does with its villagers, and how it catches up when a player
comes back, is "Flag wake" below.

**The campfire scan runs while the Campfire quest is open (2026-10-22 r6).** `TownPois.tick`
used to look for a lit campfire only while the town had no villagers. With mat-gated arrival
the first villager does not need a campfire, so a player who skipped it on day one could never
complete the quest, and the flag's incomplete-quests bubble stayed up for good. The gate is now
`TownQuests.isCampfireQuestOpen()` (posted and incomplete), which keeps the one-shot intent
(no scan once it completes); the *lit* check still keeps an unlit worldgen campfire from
counting. Unit: `TownQuestsCampfireOpenTest`; the wiring was verified live.

### Container-scan throttle (inside `updateStoredData`)

```mermaid
flowchart LR
    T["TownFlagState.tick"] --> Warp{"game-time jump<br/>> 10 ticks?"}
    Warp -- no --> Ref["update warp reference tick"]
    Warp -- yes --> Awake{"ticked moments ago<br/>in wall time?"}
    Awake -- "yes (sleep / time set)" --> Ref
    Awake -- "no (genuine absence)" --> Day["warp only the daytime<br/>portion of the gap"]
    Day --> Due
    Ref --> Due{"isDueForContainerScan?<br/>ticksSinceContainerScan >= ContainerScanInterval"}
    Due -- no --> Skip["return false (no changes reported)"]
    Due -- yes --> Scan["TownContainers.findAllContainersMatching<br/>→ checkForContainerChanges vs listenedBlocks"]
    Scan --> Res["true if any container hash changed"]
```

- **A time jump while the town is awake produces nothing.** The flag ticks
  every game tick while a player is in radius, so a jump detected on a tick
  that follows the previous one by moments of wall time is a sleep or a
  `/time set`, not a player absence; the reference tick advances without a
  warp. Genuine absence (the flag was not ticking) warps only the
  time-of-day portion in `[0, 12000)` of the gap — villagers sleep at night.
  Regression guard: `gatherer/axe [sleep_jump]` asserts a non-positive
  product delta.

- The scan walks every recipe-matched room's blocks (chests **and** block
  entities) and hashes contents — ~187us in a 16-room town, ~44% of all tick
  time, and it **grows as the player builds**. It was previously paid above the
  flag-tick throttle, i.e. on every game tick.
- Skipping is safe because detection is a **diff against `listenedBlocks`**, not
  an edge trigger: a chest change during a skipped tick is caught by the next
  scan. Nothing in the town reacts to container contents within the same tick —
  item quests and economics are driven off `handleNewStoredData` — so the only
  visible effect is those reacting up to `ContainerScanInterval` ticks later.
- `ContainerScanInterval` is **independent of `FlagTickInterval`** and expressed
  in game ticks. Both default to 10; that is a coincidence of what each costs,
  not a coupling, and either can be tuned without the other.
- The counter is per-`TownFlagState` (per town), and warp bookkeeping stays above
  the early return so leaving/returning is unaffected by the throttle.

### Contained-blocks map is a snapshot (not refreshed on block-type change)

The `RoomRecipeMatch` contained-blocks map is read live once per detection and
cached in `ActiveRecipes`. It is re-read only when a room's **enclosed spaces**
change — `ActiveRooms.update` diffs `MCRoom`, which holds `doorPos`/`spaces`/
`yCoord` but no block data — not when a contained block's *type* changes. So a
block inside an already-enclosed room (a chest becoming a wall, placing or
adjusting furniture, building an inset corner) can leave the map stale until the
enclosed region changes. A mismatch between the map and the live block at a
recorded position is therefore not a detection error: the value was correct at
detection, the map just was not refreshed. The job path
(`Containers.asChest`) guards on the live blockstate, so a stale entry is
skipped, not logged — which is why the 2026-09-04 log-flood was a logging bug
(`TownContainers.fromChestBlockMaybe` logging `ERROR` per call), not a wrong
room.

### Exceptional case: where `FlagTickInterval` actually comes from

The gate above reads a **per-world server toml**, not the code default, and for
every world created before 2026-07-28 those two disagree.

```mermaid
flowchart TD
    Reg["Config static init<br/>FLAG_TICK_INTERVAL define('FlagTickInterval', 10)"] --> Path{"same config path?"}
    Collide["ECONOMIC_RECORDS_DEPTH define('FlagTickInterval', 100)<br/>— the bug, now 'EconomicRecordsDepth'"] --> Path
    Path -- "yes (pre-fix)" --> Won["later define wins<br/>→ spec default 100"]
    Won --> Toml["100 written into every world's<br/>serverconfig/questown-server.toml"]

    Toml --> Stuck["a same-key fix would leave it stuck at 100<br/>(valid value — Forge never rewrites one)"]
    Stuck --> V2["so the key is renamed: FlagTickIntervalV2"]
    V2 --> Fresh["absent from every toml → written fresh at 10<br/>old key dropped as unknown"]
    Fresh --> Gate["isFlagTick? gameTime % interval"]
```

- **The rename is the migration.** Forge only writes a key that is missing or
  fails validation, so fixing the collision alone would have left every existing
  world pinned at `100` forever — a value no one chose. Renaming to
  `FlagTickIntervalV2` makes the key absent everywhere, so each world writes it
  at the current default and the stale entry is dropped as unknown. This is the
  project's convention for "the value in the wild is wrong and should be
  re-defaulted": rename with a version suffix rather than write a migration.
- The player-facing comment says only what the setting does. The reason for the
  suffix lives here, not in everyone's toml.
- `EconomicRecordsDepth` is absent from those tomls entirely and will be written
  on next load at its intended default of 100 — the same number the collision
  happened to supply, so no economics behaviour changes.
- The interval does **not** rescale work-status timers, despite being passed as
  `ticksSinceLast`: the store is ticked only on flag ticks, so a timer loses
  `interval` every `interval` game ticks — one tick per game tick at any setting.
  What the interval changes is *granularity*: a timer can overshoot by up to one
  interval, so at 100 a finished job sits idle for up to 5 seconds before the
  town notices.
- The practical effect of the rename is that every existing world moves 100 → 10,
  i.e. work statuses update 10x more often than they have been. That is the
  setting doing what it was always meant to do, and the stutter work above is what
  makes it affordable.

#### What the interval does and does not change (audited 2026-07-28)

Villager **labour throughput does not depend on this setting at all**: job progress
is driven by the entity's own tick (`VisitorMobEntity.tick` → `DeclarativeJob.tick`
→ the ticker), which never reads the config. Everything below the `isFlagTick`
guard, though, runs once per flag tick, and whether that changes pace depends
entirely on whether the work per call is interval-scaled or fixed:

| per-flag-tick work | interval-scaled? | effect of a smaller interval |
|---|---|---|
| work-status timers (`ticksSinceLast`) | yes | none, beyond less overshoot at expiry |
| hunger (`tickHunger`) | yes | none |
| injury healing (`tickDamage`) | **yes, as of this change** | none (was 10x slower at large intervals) |
| injury healing on waking (sleep listener) | n/a — not on this path | none |
| ASAP rewards (`MCAsapRewards.tick`) | no — pops **one** per call | queued rewards drain faster |
| knowledge requests | no — serves **one** per call | job awareness resolves faster |
| mood recompute (`moodTick--`) | no — fixed decrement | stale mood corrects sooner |
| room scan rotation, POIs, beds, economics | n/a — idempotent | noticed sooner, same outcome |

- The rule to follow when adding work here: **subtract or advance by the interval,
  not by a constant.** `tickHunger` does; `tickDamage` did not, and was the
  constant `100` — which is `TICK_FACTOR x 10`, i.e. this expression with the
  interval frozen at its default. `DamageTicks` promises "the number of ticks it
  will take for one point of damage to heal", and that promise was only true at
  interval 10.
- The "one item per call" cases (rewards, knowledge) are deliberate drip-feeds, not
  bugs — but they are denominated in flag ticks, so their real-world rate moves
  with this setting. Worth knowing before tuning either of them.
- **Injury heals by two separate routes, in two different units.** `tickDamage`
  above subtracts `TICK_FACTOR x interval` per flag tick; the sleep listener in
  `SimpleVillagerHandle.add` subtracts `duration x healFactor` on waking, in raw
  game ticks with no `TICK_FACTOR` — so a night's sleep grants a tenth of what the
  same duration of continuous healing would. Whether that ratio is tuning or an
  omitted factor is unresolved; do not "fix" one route without pricing the other.
- `BlockClaimsTickLimit` is **real (2026-08-23)**: `decayClaims` subtracts
  `ticksSinceLast` — the same game-tick delta the timers use — from
  `Claim.ticksLeft`, and a claim whose TTL reaches 0 is dropped and logged. It is the
  catch-all that releases a claim orphaned by an owner that died, unloaded, changed jobs,
  or got stuck: nothing clears a claim on those paths (only the work-cycle reset and the
  morning plate reset do), and these servers rarely restart, so a TTL is the robust
  release. Active townies re-claim on every item insert, so only abandoned claims expire.
  (Was dead config in the 2026-07-28 audit: `Claim.ticked()` decremented `ticksLeft` but
  nothing read it.)

### Measuring it (`perf/*` autotest scenarios)

```mermaid
flowchart LR
    S["perf/town_small (1 townie, 0 extra rooms)"] --> Setup
    L["perf/town_large (20 townies, 15 extra rooms)"] --> Setup
    Setup["setupHook: build+register enclosed 5x5 shells w/ chest"] --> Spawn["postSpawn: TickProfile.enable()"]
    Spawn --> Run["2000 realtime ticks (skipWarp)"]
    Run --> Report["customAssertion: snapshot().describe()<br/>+ describePhases(), then disable()"]
```

- These are **measurements, not gates**: the expectation is empty (no products, 0
  cycles), so they always pass and a regression surfaces as a number in the log.
  There is deliberately no p99 threshold — timings on a dev machine under a
  shared arena are too noisy to fail a build on, and a wrong gate would be worse
  than no gate. The signal is the *pair*: small vs large in one run gives the
  scaling shape.
- Each extra room is a self-enclosing shell **with a chest**: a bare shell matches
  no room recipe, and the container scan iterates recipe matches, so without the
  chest the room would not contribute to the cost being measured.
- The report prints the room/townie counts the town *actually* ended up with, so a
  shell that failed to resolve shows up in the measurement instead of silently
  inflating it.

### What the profile found: the `updateWorkStatuses` spike

That phase was the tail — **5314us average**, and the whole flag tick p99 was
14668us. It is now **138us / p99 2704us**. Three separate causes, one of which was
a correctness bug that the profiling exposed rather than a pure cost.

#### `AbstractWorkStatusStore.tick` — timers decayed once, rooms scanned in rotation

```mermaid
flowchart TD
    Ticker["TownFlagTicker.updateWorkStatuses<br/>(flag ticks only)"] --> Tick["jobHandle(s).tick(level, allRooms, FlagTickInterval)"]
    Tick --> Reg["registerNewRooms<br/>→ rooms set + roomRotation list"]
    Reg --> Decay["decayTimersAndCollectExpired(ticksSinceLast)<br/>ONCE per tick: claims.ticked() + timeJobStatuses -= n"]
    Decay --> Adv["advanceBlocksWithExpiredTimers<br/>→ modifyJobBlockState(incrProcessing)"]
    Adv --> ScanNew["scanRoom for each NEW room"]
    ScanNew --> Rot["nextRoomInRotation()<br/>curIdx = (curIdx+1) % roomRotation.size()"]
    Rot -->|"already scanned as new"| Done["return"]
    Rot -->|"otherwise"| ScanOne["scanRoom (one room per tick)"]

    ScanOne --> Pos["scannablePositionsOf(room)<br/>cached: enclosed positions x 3 y-levels"]
    Pos --> Per["per position: airCheck / defaultStateFactory<br/>→ ServerJobsRegistry.shouldInitializeWithState"]
```

- **This was a real bug, not just a cost.** The old `doTick` both decayed the
  store-global timers *and* scanned one room, and it was called once per
  newly-seen room — so N rooms appearing in one tick decayed **every** timer in
  the town by `N x ticksSinceLast`. Gatherer day-waits and the leaver `NEED_ROAM`
  tail expired early. `WorkStatusStoreTest.Test_TimerShouldDecayOncePerTick...`
  pins the split: five new rooms in one tick, timer still loses exactly one tick.
- `ticksSinceLast` is the **configured** `FlagTickInterval`, not a measured
  elapsed time. Timers are therefore denominated in "what the config says a flag
  tick is worth"; changing that config mid-world rescales every in-flight timer.
  That predates this change — the fix only makes it the *sole* clock instead of a
  clock multiplied by however many rooms appeared.
- The rotation is a `List` (was `rooms.toArray()[curIdx]`, i.e. a full array
  allocation over a `HashSet` per tick, in an order that was never guaranteed
  stable). The index still advances when the drawn room was already scanned as
  new, so no room is scanned twice and the rotation never stalls.
- A room's enclosed positions never change, so `scannablePositions` computes them
  once per room. The dedupe is a `LinkedHashSet` frozen to an `ImmutableList` —
  order is kept deterministic because scan order decides which cascading block
  wins when two positions map to the same block.
- **Rooms are never removed** from `rooms`, `roomRotation`, or
  `scannablePositions`. That leak predates this change (`rooms` already grew
  forever); the new structures inherit its lifetime rather than adding a new one.
  A demolished room keeps a slot in the rotation, so it costs one wasted scan per
  full rotation — bounded, but it is the thing to look at first if per-tick cost
  creeps back up in a town that has been remodelled a lot.

#### Why the per-position job lookup is now cheap

```mermaid
flowchart LR
    Scan["scanRoom → defaultStateFactory<br/>(every position, every store, every flag tick)"] --> Ask["ServerJobsRegistry.shouldInitializeWithState"]
    Ask --> Cache{"jobInterestByBlock<br/>key = (BlockState, air above?)"}
    Cache -- hit --> Ans["cached boolean"]
    Cache -- miss --> Walk["computeShouldInitializeWithState<br/>walks EVERY registered job"]
    Walk --> Works["Works.values() → Supplier of Work"]
    Works --> Memo["builtOnce (Guava memoize)<br/>hardcoded jobs built once, not per get()"]
    Walk --> Store["put into cache"]

    Load["Works.staticInitialize<br/>(datapack load / reload)"] --> Clear["forgetWhichBlocksJobsCareAbout()"]
    Clear --> Cache
```

- **The cache key is only valid because of what the predicates read.** Every
  registered `shouldInitializeWorkState` looks at the block state at the position
  and — for `REQUIRE_AIR_ABOVE` — the block above. A predicate that inspects any
  other neighbour silently breaks this and the key must be widened; the javadoc
  on `shouldInitializeWithState` states that contract.
- The answers depend on the *registered jobs*, so the only invalidation is
  `Works.staticInitialize` calling `forgetWhichBlocksJobsCareAbout()` — the one
  place the registry is (re)built, including `/reload`.
- The hardcoded jobs (explorer + 4 gatherer variants) were **method references**,
  so each `values().get()` rebuilt a whole `Work`. A `Work` is an immutable
  description of a job, so it is now built once, like datapack jobs always were.
- The walk it avoids is not small: there is **one cook job per cookable item**, so
  "check every registered job" scales with the item registry — per block
  position, per work-status store, per flag tick.

#### `TownPossibleWork` — a recompute pass spread across ticks

```mermaid
flowchart TD
    Inv["invalidate()<br/>(new stored data, villager job change, ...)"] --> Flag["shouldRecompute = true"]
    Flag --> Tick["tick() — every game tick"]
    Tick --> InProg{"pass in progress?"}
    InProg -- yes --> Budget["spendTickBudgetOnRecompute<br/>scoreOneJob until 500us deadline"]
    InProg -- no --> Buf{"buffer % WORK_PRECOMPUTE_FREQUENCY == 0?"}
    Buf -- no --> Wait["return"]
    Buf -- yes --> Begin["beginRecomputePass<br/>queue every villager job ROOT"]
    Begin --> Budget

    Budget --> One["scoreOneJob:<br/>pop root → RootScoring(root, jobsOfRoot)<br/>pop job → score it<br/>root drained → applyScores"]
    One --> Apply["applyScores: PREFERRED then MIN filter<br/>→ preselectedJobs.put(root) / refreshUnmetNeeds (union diff)"]

    Warp["recomputeNow() (warp path)"] --> Drain["beginRecomputePass + drain whole pass in place"]
```

- Scoring one job scans the town's containers per job state, and one root can own
  **dozens** of jobs (again: one cook job per cookable item) — a whole pass in one
  tick was the visible hitch. The budget is a hard `500_000` ns and deliberately
  **not** a config value, unlike every other throttle on this map: it is a
  fraction of the fixed 50ms server tick, not a taste knob.
- The budget is checked **between jobs**, so it cannot bound a job that costs more
  than the budget on its own — and one does (~4.6ms max remains). Making a single
  job cheaper means hoisting the town-container scan out of its per-state loop;
  that is the open follow-up, not something this map describes as solved.
- **Warp still drains the pass in one call.** `recomputeNow()` shares
  `beginRecomputePass`/`scoreOneJob` with the incremental path, so both produce
  identical results; warp simply has no ticks to spread across. This is the one
  place the two paths must not diverge — a villager waking up offline picks work
  from the same scores.
- `applyScores` runs **per root as that root finishes**, so mid-pass the
  `preselectedJobs` map is a mix of this pass and the last one. That is safe
  because every read (`getFor`, `nextForVillager`) is keyed by one villager's own
  job root: entries are written whole, per root, and no reader compares two roots
  against each other. An `invalidate()` arriving mid-pass does not restart the
  pass — it re-arms the gate, so the next pass starts after the current one ends.
- `nextForVillager` filters the preselected works by the **per-villager**
  `isUnlocked` (the townie's own unlocked set), not the town-wide "some townie
  knows it" gate. A townie only picks work it has personally unlocked, so a
  newly-minted hunter lands on base `hunter/sword` and does not climb the
  `sword_half_day` / `sword_full_day` tiers. The town-wide `isUnlocked` remains
  for the board/knowledge gate; the per-villager overload gates work selection.
- The old `FallbackSelector` (the 2024 "preferred work" stopgap — after 100
  cycler misses, shuffle the root's **whole** preferred list and hand the
  townie any variant that fits the day) is **retired** (2026-10-12). It predated
  the per-villager unlock system and escaped its filter: when nothing was
  preselected (fresh day-one town), the fallback could seat a townie on a locked
  tool variant (`gatherer:axe`), which then churning `NO_SUPPLIES` and seeded
  the econ tab with unfillable needs (the 2026-10-11 playtest "economics tab
  shows axes/fishing rods" bug; the 2024 in-code TODO predicted exactly this).
  Both call sites — the board path (`TownFlagBlockEntity.changeJobForVisitorFromBoard`)
  and the warp path (`TownFlagState.createWork.getRandomFinishableWork`) — now
  stop at the cycler/preselected set: if it finds nothing, the board's idle-
  downtime escape hook (or the warper's dynamic resolution, in warp) handles the
  townie. The cycler already carries the fairness role the fallback's shuffle
  was a stopgap for.

#### Unmet-need registration: typed reason, idempotent enter/exit, union of live keys

When a root's candidate jobs cannot run, the town records *why* as a type
(`town/needs/GateReason`), not a label:

- `NO_ROOM(room)` — no state of the job has its job site built; the fix is
  self-contained (unlock this producer, place its room).
- `BLOCKED(state, missingIngredients, missingTools)` — first failing state;
  the supply key is the first missing ingredient, else the first missing tool.
- `NO_REQUEST` — inputs fine, product not on the board; **not** a supply need,
  so it is registered (diagnostic) but never actionable.
- `Ok` — nothing missing.

Whether a reason reaches the **econ item store** is a separate gate from
registration: `GateReason.supplyItem()` is true only for a `Blocked` with a
nameable missing ingredient/tool, and only those write the item store and the
villager's `UNMET_ITEM` bubble. `NO_ROOM` still carries an `itemKey()` — the
job's *product* (`initial_request`) — as the tracker's producer handle, but
it must not arrive at the store as a supply (the run-14 `oak_wood` mislabel:
the town's top need read "wood" because a gatherer's product leaked in by
this path). `NO_REQUEST`/`Ok` name no item at all.
The bubble half of that rule was not enforced until 2026-10-29: `UnmetNeedTracker.primaryKey` took
the oldest live key of any reason, so a crafter with no smithy read "They need Wooden Shovel to
work" (the NO_ROOM row's product key; dev playtest). It now skips rows whose reason is not
`supplyItem()` (`UnmetNeedTrackerTest.primaryKeySkipsAMissingRoomsProduct`; the 10-14 ordering
test now uses a supply block for its coal key).

The decision — which class a gate produces, which key it names — is pure
(`GateReason.classify`), and the bookkeeping behind it is a small state machine
(`UnmetNeedTracker`): enter/exit is idempotent per **(townie, item key)**,
`since` is first-enter, attempts grow per recompute pass, and `rank()` groups
the actionable rows by key, ordered **townies-desc then since-asc**. A townie
blocked on two keys counts in both groups.

**Union semantics (2026-10-15 ruling)**: a townie's live needs for a root are
the **union of the named keys across every unlocked candidate job**, not the
best-scoring job's single key. `enter` joins the key to the townie's live set
instead of replacing it; `applyPass` runs every recompute pass — it enters the
root's live keys and **exits the keys that dropped out of the pass** (per-key
liveness, not only the whole-root clear) — and returns the pass's first-enters
so the caller fires the econ record / bubble exactly once; `exitKey` clears
one root+key; `primaryKey` picks the bubble's single item as the townie's
**oldest live key** (min `since`, ties key-ascending — deterministic given the
world state, and why a coal and a raw-food block that enters the same pass
surfaces as the alphabetically-earlier key). All of it is unit-tested without
a Forge world (`GateReasonTest`, `UnmetNeedTrackerTest`, incl. four tests
red-verified against the pre-fix replace-on-new-key `enter`).

Why this shape (design lock: `.scratch/gannet-top-need/unmet-need-design.md`):
the old `registerUnmetNed` re-added a **random** work's first ingredient to the
econ queue on every recompute pass, so a single idle hunter produced
`swords=61` and non-sword failures got labelled as swords. Now the townie's
needs are the root's **live named keys** (deterministic given the world
state), each registered exactly once per (townie, key), and bounded by the
roster — the run-2 failure mode cannot recur by construction. The 2026-10-15
union ruling replaced the "bound to the root's **best-scoring** job" binding:
the cook root is blocked on coal AND raw food at once, and the hint flapped
between the two with the pass's argmax (playtest ticket
`.scratch/playtest-2026-10-14/cook-status-blocker-surfacing-10-14.md`). The
townie bubble and the econ queue both receive the record on first-enter only,
**and only when it is a supply-item need** (`supplyItem()`); `applyPass` exits
a key the moment it drops out of the pass's live set (stale keys leave
per-key — no more whole-root `clearUnmetItemNeeds`), so refuelling the
furnace drops just the coal key while the raw-food need keeps showing.

Every candidate key is also gated on the **town-wide** `isUnlocked(JobID)` —
at least one villager must personally be able to run that variant (2026-10-12).
Without it, a root whose only viable path is a locked tool variant registered
the variant's tool need for *every* townie of the root, even though nobody may
take that job — the day-one econ tab showing `#questown:axes` / `#questown:
fishing_rods` for a town whose gatherers only know tool-less `gather`.

The **townie's own hint** is narrower still (2026-10-23 dev ruling): the
bubble / "They need %s to work." line names a key only when *that* townie has
unlocked one of the jobs that need it (`isUnlocked(UUID, JobID)`, via
`canHoldAnyOf` and `UnmetNeedTracker.primaryKey(root, townie, canHold)`). The
town-wide gate keeps the key live for the econ ranking; the per-townie gate
keeps a gatherer whose rod job is locked from asking for a fishing rod because
another gatherer unlocked it (2026-10-11 playtest). With no holdable key left,
the townie drops UNMET_ITEM. Pin: `UnmetNeedTrackerTest.primaryKeySkipsKeysTheTownieCannotHold`;
the key→jobs wiring is registry-bound (held-run covered).

The pure classifier only receives labels and booleans: the town side supplies
them from the registry-bound job data and container scans (`evaluateJob` /
`gateFacts` in `TownPossibleWork`), and the NO_REQUEST / supply key come from
the work's product (`Work.initialRequest`). That registry-bound half is covered
by compile plus the held `village/self_sufficiency` run, per the
registry-bound-untestable doctrine.

### Wander-target search: deferred retry + reasoned failure log

`TownPois.getWanderTarget` picks a random room and a random interior position
in it that passes the caller's filter. It returns `null` for two distinct
reasons — the town has **no rooms**, or rooms exist but **every enclosed
position was filtered out**. Callers that treat `null` as "try again next tick"
turn an empty search into a per-tick full room-interior scan, which is what
produced the 2026-09-03 "waiting for server" stall (see
`docs/bugs/room-scan-server-stall.md`).

```mermaid
flowchart TD
    BT["RandomShortLivedWorkSpot.beforeTick"] --> Ovr{"work-spot override set?"}
    Ovr -- yes --> Use["use override"]
    Ovr -- no --> Wait{"retry-after tick reached?<br/>(work_spot_retry_after)"}
    Wait -- no --> Skip["return (idle)"]
    Wait -- yes --> Scan["town.getRandomWanderTarget"]
    Scan --> Rooms{"TownPois: any rooms?"}
    Rooms -- no --> NR["diagnostics.noRooms()<br/>log once / 200 ticks"]
    Rooms -- yes --> Cand{"any enclosed position<br/>passes filter?"}
    Cand -- no --> NC["diagnostics.noCandidateInRoom<br/>(roomCount, enclosedCount)<br/>log once / 200 ticks"]
    Cand -- yes --> Pick["return random position"]
    NR --> Store["write retry-after = now + 100 ticks"]
    NC --> Store
```

- The retry state lives on the villager (`questown:work_spot_retry_after`),
  not on the town, so one stuck villager's cooldown does not delay another's
  search. `RETRY_AFTER_FAILURE_TICKS` (100) is hardcoded: it is a backoff for a
  failed search, not a taste knob.
- The flag-side failure log is **rate-limited per stuck position** (one warn
  per 200 ticks) and carries the reason plus day/night and room/position
  counts — replacing the old per-tick `Could not find wander target avoiding
  {}` that gave no reason and no context.
- `beforeFindJobSite` no longer `logBug`s on a missing override: that is the
  normal "no spot assigned yet / no valid room" case, not a bug, and it fired
  every tick in a room-less town.

## Flag wake — what a flag tick does about time that passed

Every flag tick compares the current day time with a reference tick kept in the
flag's NBT. `FlagWake.onTick` decides what the gap means; `TownFlagState.tick`
acts on the answer before its throttled container scan. The catch-up warp itself
(`TownFlagState.warp` → `advanceTime`) is in "Post-downtime warp work-block assignment" and
"Warp cycle budget" below.

### Happy path

```mermaid
flowchart TD
    BE["flag block entity tick<br/>(player in radius)"] --> Upd["TownFlagTicker.updateStoredData<br/>→ TownFlagState.tick"]
    Upd --> Wake{"FlagWake.onTick<br/>(game ticks since reference,<br/>wall clock, rooms scanned)"}
    Wake -- "KEEP_TIME<br/>(normal tick)" --> Ref["reference tick = now"]
    Wake -- "ABSENCE<br/>(rooms ready)" --> Warp["warp the daytime part of the gap,<br/>then runMissedMorning"]
    Warp --> Ref
    Ref --> Scan["throttled container scan"]
```

- **An absence is a game-time gap of more than 10 ticks with no flag tick in the
  last 5 s of wall time**: the flag was stopped (no player near), its chunk
  unloaded, or the world was closed. Only the daytime portion of the gap is
  warped, because villagers sleep at night. `runMissedMorning` then runs the one
  morning the flag slept through, if it missed one.
- **Only the reference tick is saved.** `FlagWake` keeps its state in memory
  (initialized, last tick's wall clock), so a new flag object after a world or
  chunk load always reads as waking, even with no game time gone.
- A flag with no reference tick yet (just placed) seeds it on its first tick and
  never warps.

### The missed morning (2026-10-17 playtest round 5)

The morning pass (`TownFlagBlockEntity.morningTick`: pending BOP job-root changes, morning
rewards, the arrival gate) is only triggered by `AbstractTownFlagTicker.detectMorning` seeing the
MORNING window (`Signals.fromDayTime` < 6000) after a non-morning tick. A flag outside every
player's tick radius does not tick, so an absence that spans dawn and resumes after 6000 skipped
the morning entirely ("my BOP job change never applied").

`TownFlagState`'s wake path for a genuine absence now calls `runMissedMorning` **after** the
catch-up warp (so the morning acts on the recovered villagers, and its `putStateOnTile` does not
race the warp's stored state). The decision is the pure `town/MissedMorning.missedDuringAbsence`:
a dawn crossed AND (resumed past the morning window OR stopped inside one — the ticker's
`isMorning` latch is still set, so it would not fire). One morning per absence. Test:
`MissedMorningTest`.

The same summary path's day count is now `town/AwayDuration.describe` ("half a day" below one
day; the summary only fires from 12000 ticks, so integer division printed "0 days").
Test: `AwayDurationTest`.

### A stopped flag hides its villagers

```mermaid
flowchart LR
    Stop["no living player in TOWN_TICK_RADIUS"] --> Hide["hideVillagers: save the state,<br/>discard every body with a record,<br/>set villagers_hidden"]
    Hide --> Asleep["stopped ticks return at once;<br/>no state saves; a body whose<br/>chunk loads is discarded"]
    Asleep --> Back["first ticking tick, before anything else:<br/>recoverMobs from the saved state"]
    Back --> Wake["FlagWake.onTick as usual"]
```

- **The flag stops at 100 blocks, but villager bodies tick as far as the
  simulation distance.** A body left in the world would keep working while the
  town saves nothing, and the warp on return would do that work again from the
  stop-time state (the same beef cooked twice, the coal it carried lost).
- **The marker is in the flag's NBT**, so a restart while stopped still respawns
  them. `putStateOnTile` refuses to save while it is set: the capture reads
  loaded bodies, so it would drop every hidden villager.
- **They come back before the morning pass**, which would count a missing
  villager as gone and give its quests away. The warp, if the absence earns one,
  then replaces them from the warped state as before.
- **A body with no saved record stays in the world** (a villager spawned before
  the town's first save). `recoverMobs` on return discards it, as any warp does.
- The stop tick returns after hiding; before, it ran one more full tick.

### After a load: the absence waits for the rooms

```mermaid
flowchart LR
    Load["world / chunk load<br/>doors restored, no rooms"] --> T["tick: FlagWake.onTick"]
    T -- "rooms not scanned" --> Wait["WAIT_FOR_ROOMS<br/>record nothing, skip the rest"]
    Wait --> Rooms["same flag tick, roomsHandle phase:<br/>TownRoomsMap.tick steps the scan"]
    Rooms -- "still scanning" --> T
    Rooms -- "full pass done:<br/>hasScannedSinceLoad" --> Abs["next tick: ABSENCE → warp"]
```

- **Only doors are saved.** The rooms are rebuilt over the first ticks by the
  resumable room scan, about one tick per level, and a town with no doors finishes
  on its first pass. A warp before that sees no rooms, so jobs find no work blocks.
  The wait has no timeout because the scan always finishes.
- **Waiting records nothing**: no reference tick and no wall clock. Stamping the
  wall clock would make the next tick read as "ticked moments ago", a time jump,
  and the absence would never warp.
- **The wait has small side effects.** The container-change scan is skipped (it is
  a diff, so it catches up afterwards), and villagers keep working in real time
  while the reference tick stays put, so the warp simulates those few ticks again.

### Waking brings late villagers home

> **Temporary stop-gap** until villager data moves into the flag (the flag owns each
> villager and the entity is only its body, as tried on branch `townie-puppet`).
> Everything in this section exists because the town state is captured from loaded
> entities. Once it comes from the flag's own villager data, remove it.

```mermaid
flowchart LR
    Save["any town state save<br/>(tick, morning)"] -- "not woken yet" --> Skip["keep the saved state"]
    Abs["ABSENCE"] --> Late{"saved villager not loaded,<br/>no journal waiting?"}
    Late -- "yes" --> Gate["spawn it at the gate from its record,<br/>register, save the state"]
    Late -- "no" --> Warp["warp"]
    Gate --> Warp
    Body["its old body's chunk loads"] --> Disc["register: a live copy is listed,<br/>discard the body"]
```

- **A save captures only the villagers that are loaded.** Before the town wakes,
  a villager whose chunk loads late isn't registered yet, so `putStateOnTile`
  stores nothing until `FlagWake.hasWoken`. Otherwise the first save drops it and
  its body finds no record when it loads.
- **After a load the first decision is always ABSENCE**, so every restart runs
  `bringLateVillagersHome` before the warp. The villager gets its saved record at
  the gate, and the warp's respawn keeps it there. Anything its old body gained
  after the last save is lost with the body.
- **A villager with a journal waiting is left to its respawn.** A relocation copies
  every never-absorbed villager into a journal and respawns the whole roster, so
  bring-home skips them; otherwise each comes back twice and one body is discarded.

### Time jump while the town is awake

```mermaid
flowchart LR
    Jump["player sleeps / /time set"] --> T["tick: > 10 game ticks,<br/>but last tick < 5 s ago"]
    T --> TJ["TIME_JUMP: reference tick = now, no warp"]
```

- The flag ticks every game tick while a player is near, so a jump that arrives
  moments after the previous tick is a sleep or a time command, not an absence.
  No warp runs, so it does not wait for the rooms.

### Waking a dormant town

```mermaid
flowchart LR
    Absorb["shutdown absorbs a villager:<br/>state saved on the flag,<br/>record removed from the town state"] --> Dormant["shutting down / dormant:<br/>town state never re-saved"]
    Dormant --> Wake["wakeInPlace: queue a respawn<br/>per absorbed villager"]
    Wake --> T["first tick: morning pass,<br/>or ABSENCE → warp → recoverMobs"]
    T --> R["queued respawns run<br/>from the absorbed state"]
```

- **The town state is not saved while the town is shutting down or dormant**, so
  a record left there is from before the shutdown. The wake's warp would respawn
  it, and the queued respawn would be discarded as a duplicate.
- Villagers never absorbed (not loaded when the shutdown began) keep their
  record; relocation copies those into the absorbed state (`adoptTownState`).

### Paths that run outside the rooms gate

```mermaid
flowchart LR
    Tick["AbstractTownFlagTicker.tickInner"] --> Morning["handleIfNewMorning"]
    Morning --> Upd["updateStoredData<br/>(FlagWake, gated)"]
    Upd --> Rooms["roomsHandle: room scan"]
    Tools["TimeWarpCommand, TestExecutor,<br/>TestBlueprintRegistry"] --> WT["TownFlagBlockEntity.warpTime<br/>→ warp, no gate"]
```

- **Known gap: the realtime morning pass does not wait.** `handleIfNewMorning`
  runs before `updateStoredData`, so a reload inside the morning window runs the
  morning pass before the rooms exist. The warp's `runMissedMorning` does wait.
  The realtime pass can also run before far villagers' chunks load, so the
  quest owner repair in it reads the roster, not the loaded villagers.
- **Dev and test warps skip the gate on purpose.** They run long after a load,
  when the rooms are already scanned.
- The bedless capture waits on the same scan through the sleep module's
  `bedsKnown`.

## Welcome-mat work spot — seeded state-0 invariant

A leaver's per-owner work-status ledger (this flag's `TownWorkStatusStore`) must be
able to say, for every leaver, "for me, the welcome mat is **state 0** (needs my
supplies)". Two sides, both pinned:

- **Seed side** — `TownWorkStatusStore.startingState` seeds the mat like any job block: the
  gatherer/hunter jobs name it as their block, so `ServerJobsRegistry.shouldInitializeWithState`
  is true and it starts at `State.fresh()` (state 0). From 2026-10-09 to 2026-11-05 the mat was
  also seeded unconditionally, for a soft-lock whose cause turned out to be villagers outside the
  autotest's force-loaded chunk not ticking (`480760a6`;
  `.scratch/village-self-sufficiency/gatherer-leaver-softlock-811.md` "Resolution"); that bypass
  is gone.
- **Read side** — a block with *no* state in the ledger is **unstarted work, not
  "no state"**: `State.seededOrFresh` / `State.freshAtState(0)` map it to fresh,
  matching the ticker's `getJobBlockState` upstream. Skipping nulls deadlocked the
  supply path (`shouldTakeItem REJECT needed-empty`, empty `cleanRooms()`).

Pinned by `StateTest`, `WorkStatusStoreMatSeedTest`, and the
`unseededMat` case in `TickerAdvancerEquivalenceTest` (the test stand must present
the leaver's held items as a room container — `ContainersClean.get` skips the job
block itself; a stand with no container at all was the 855 red spec).

Companion guard: `WelcomeMatBlock.Entity.revertedToItemBecauseNoFlagOwnsIt` — a mat that no loaded
flag owns (`TownFlags.ownsWelcomeMat`) is a misplacement (placement via the flag
item is the only owner path); after a 6s post-load wait it reverts to air + drops,
rather than persisting a flagless work spot. And `UtilClean.allPass`: "no global
special rules" is *no restriction*, not "denied" — an empty rule set passes the
fresh-block gate (`ResourceJobLoader.trySpecialRuleIsJobBlock` delegates to it;
pinned by `UtilCleanAllPassTest`).

## Post-downtime warp work-block assignment (`PostDowntimeWarper.findAssignedWorkBlock`, 2026-10-10)

`PostDowntimeWarper` assigns each job a **real work block** in the room before handing the
job to its warp-lane warper; a job with no assignment runs at a virtual position
(`BlockPos(villagerNum, villagerNum, villagerNum)`) and its `insert_into_slot_*` /
`take_from_slot_*` rules drop there ("No container at [0, 0]"). The value only matters for
jobs whose special rules mention a slot (`TimeWarpWorldInteraction.shouldUseRealWorkBlock()`
gates on `assignedWorkBlock != null`).

### Assignment is by block IDENTITY, not by the full `isJobBlock` predicate

The seam is `ServerJobsRegistry.jobBlockAt(job, level, pos)` →
`Work.isJobBlockAt(blockInfo, pos)` → `Work.shouldInitializeWorkState` — the block-identity
check (`ResourceJobLoader.shouldInitWS`: block id via `getBlockCheck` + `int_state` property
+ air-above when the job declares `require_air_above`). Deliberately **not**
`Work.isJobBlock`, which for slot-gated jobs also tests `has_item_in_slot_initially`
against the live container. The slot gate tests the world **as it is**, while the warp is
**still to produce it**: `baker/extract`'s gate is `2/minecraft:bread` (bread must already
sit in the output slot), so on the oven the warp is about to fill, the full predicate never
matches, the extract job stays at its virtual position for the whole warp, and the bread the
warp baked in memory is never extracted — the `baker/bread` warp autotest reported
`[FAIL] minecraft:bread: expected >= 1, got 0` with 8 wheat + 7 coal consumed. The old
furnace class-sniff (`AbstractFurnaceBlockEntity instanceof`) was content-agnostic, which is
why the cook family never hit this; a class-sniff is also wrong for the baker (its oven is a
plain `ContainerBlockEntity`), which is why the assignment now goes through the job's own
block check. The miss is cached per job in `assignedWorkBlocks` (the value, including null),
so the live slot contents can never re-test mid-warp.

With several matching blocks the villager is round-robined onto
`matches.get(villagerIndex % matches.size())`, matching the old furnace assignment.

Evidence: `baker/bread` held autotest — failed 2026-10-10 05:55 on the full-predicate
version, PASS 06:19 on the identity version (After `{bread=4, wheat=26, coal=10}` — the
bread is in the warper's villager journal, counted by the town census; the oven BE itself is
not in the census: it does not implement `MCContainerInterface`, mirroring how the vanilla
furnace stays outside the cook family's town containers). Pinned at the seam by
`WorkIsJobBlockAtTest` (content-agnostic match, no block-class sniff).

## `TownVillagerMoods` — config-split test seam (2026-10-13)

`TownVillagerMoods` was the last of the known-red `todo_…` unit tests because both of its
seams read a NeoForge config value that is unloaded outside a mod run (`Config.NEUTRAL_MOOD`
in `compute`, `Config.MOOD_TICK_INTERVAL` in the ctor). It now follows the standard
config-split so the mood math is unit-testable in a plain JVM:

- **`compute(int neutral, Collection<Effect>)`** is the pure seam — the neutral value is a
  parameter, no config read. The public `compute(Collection<Effect>)` is a thin wrapper that
  reads `Config.NEUTRAL_MOOD.get()` and delegates. Behaviour is unchanged (incl. the
  `reduce(…).orElse(neutral)` fold — preserved verbatim, not "cleaned up").
- **`TownVillagerMoods(long interval)`** (package-private) sets `moodTick` without a config
  read; the no-arg `TownVillagerMoods()` (used by `TownVillagerHandle`) still reads
  `Config.MOOD_TICK_INTERVAL`.
- `MoodEffects`/`Effect` are registry-free (`ResourceLocation`), and
  `staticInitialize()` (the `buffs` map, wired in `TownEvents`) is pure, so all of it runs
  without `Bootstrap.bootStrap()`. Pinned by `TownVillagerMoodsTest` (compute math, clamps,
  effect tracking). The remaining registry-bound moods gap (the live SLEEPLESS magnitude end
  to end) is verified in the held self-sufficiency run, not a unit test.

## Status-icon "learn about jobs" list: town-known jobs only (2026-10-13)

Clicking a townie's status icon opens the same-root job list
(`TownVillagerUIs.showJobsWithSameRootUI`, via `OpenJobMessage`). It used to
advertise the whole same-root catalogue from `ServerJobsRegistry.getAllJobs()`;
now the list is additionally filtered through the town-wide
`VillagerHolder.isUnlocked(JobID)` gate ("can anyone in town do this" - the
same gate the request board uses, same semantics as the day-1 econ-tab
lock-filter). The clicked townie's current job is always unlocked by that
townie, so the list can't be empty.

## Smelter fuel surfacing: `Blocked` on `#minecraft:coals`, not `NoRoom` (2026-10-13)

A cook whose furnace is unlit used to surface as "has nowhere to work"
(`NoRoom` - the room check sees no workable block, and `NoRoom` never routes
the item store, so the UNMET_ITEM bubble + economics tab showed nothing;
the best-scoring job's gate also swallowed the fuel job's own "Lacking
coal" because `registerUnmetNeeds` names only the best job's gate).
Ruling b (surviving the 2026-10-13 Q3): the DECISION layer stays as-is
(`RoomsWithWorkableStatefulBlocks` - what counts as a workable block -
untouched); only the surfacing names the fuel.
`TownPossibleWork.smelterFuelBlocker` (called from the `!townHasJobSite`
branch of `gateFacts`): a smelter job (`furnace_smelt_warp` global rule)
whose room check failed while an `AbstractFurnaceBlock` that is **not
`LIT`** physically exists in the base room **with input waiting in slot 0** (2026-10-23: an
unlit, empty furnace is idle, not blocked; it also runs ahead of `JobFacts.slotNotReady`, see
`jobs/COMPLEX.md` "Slot jobs score from their slot") -> `JobFacts.blockedOnLabel =
SMELTER_FUEL_KEY` (`#` + `ItemTags.COALS.location()`, the tag the family's
own fuel jobs declare). `gateReason` maps a fuel-labelled facts to
`GateReason.Blocked(0, [coals], [])` - so `registerUnmetNeeds` routes it
through `supplyItem()` to the item store: the bubble names coal (client:
`Ingredients.fromString`) and the economics tab lists it. A lit smelter
failing the room check for another reason is NOT misnamed. The LIT half
(`smelterFuelBlocker`: room scan + live blockstate read) is registry-bound -
`@Disabled` with the reason in `SmelterFuelGateReasonTest`, held-run
covered. In-game verification owed: bubble + econ name coal; refueling drops just the
coal key (the union diff in `refreshUnmetNeeds`) while any other live need
keeps showing.

### Morning pass: `runMorning` (double-morning fix, 2026-10-15 playtest)

The campfire-sleep wake path (`TownFlags.onSleepFinished`) called
`ticker.onMorning(...)` directly, bypassing the ticker's `isMorning`
marker. The next tick, `handleIfNewMorning` saw an unmarked morning, ran
the whole morning pass **again** in the same window: duplicate BOP apply
+ duplicate "changed job" broadcast + the "Clobbered time ... from 2600 to
2600" spam (the second pass re-adding live timers). `runMorning(TICK_DATA,
long)` on `AbstractTownFlagTicker` sets `isMorning = true` then calls
`onMorning`; both the detection path and the campfire path use it.
Idempotent: the detection path already set the flag, so the wrapper is a
no-op there.

### Morning clock: game time in, daytime read locally (r16 #6, 2026-10-24)

`TownFlagBlockEntity.morningTick(long gameTime)` has three callers and they used to disagree:
the ticker's MORNING detection passed game time (`getTick`), the campfire-sleep wake passed the
`SleepFinishedTimeEvent`'s new **daytime**, and the missed-morning catch-up
(`TownFlagState.runMissedMorning`) passed `level.getDayTime()`. The pass writes into two clocks:
`handleMorning` stamps SLEEPLESS expiry (`until = tick + sleeplessEffectDuration`) and
last-downtime ticks that are read on **game time** (`TownVillagerMoods` expiry, `DowntimeState`),
while `NBT_TIME_WARP_REFERENCE_TICK` is compared with `level.getDayTime()`. A sleep skip advances
daytime but not game time, so the daytime stamp stretched SLEEPLESS (r16: ~44 500 ticks instead
of 23 000) and grew with every slept night. Now every caller passes game time
(`AbstractTownFlagTicker.runSleptMorning` for the wake, `runMissedMorning(..., gameTime)`), and
`morningTick` reads the warp reference's daytime from the level itself. Pinned by
`SleepMorningClockTest` (the wake path; the block-entity half is registry-bound).

### Stuck-block self-heal (`reseedStuckBlocks`, 2026-10-15 playtest P0)

A job block sitting in a non-fresh state with **no timer** can be dead:
nothing advances it (no timer to expire, no villager writing). The 2026-10-15
playtest: the welcome mat sat at state 3 (the 3-state variant's terminal
state) with no timer - the leaver's extraction circuit
(`tryChoosingItemlessWork` -> `roomsWithCompletedProduct`, built from a
different room-source/handle view than the gate dump that kept showing
mat=3) never routed it to extraction, and `isUnfinishedTimeWorkPresent()`
was false (no timer), so every leaver parked in COLLECTING_SUPPLIES behind
it for the rest of the run.

`AbstractWorkStatusStore` now tracks, per position, ticks accumulated in a
non-fresh, timer-less state (`stuckTicks`). The counter resets on **any**
state write (`modifyJobBlockState`) and on `clearState`, so an actively
progressing block (p1 work writes, timer-driven advances) never accumulates.
`reseedStuckBlocks`, run once per `tick()` after the store-global timer
decay, reseeds to `State.fresh()` with a WARN when the window reaches
`TICKS_UNTIL_A_STUCK_BLOCK_IS_RESET` (20000 - ~16.7 in-game minutes; above the longest
declared time state of 6000 and any legitimate leaver round-trip).
State-0 blocks never accumulate (fresh is the only valid state-0 value, so
a reseed is a no-op anyway). Cost: one snapshot pass over the (small)
job-status map per tick.

Also in this change: `setJobBlockStateWithTimer` demotes the same-value
timer re-add from ERROR to the debug logger (the work-progress path
re-invokes the state-with-timer write; 11 "Clobbered time ... from N to N"
ERRORs in the 2026-10-15 log). A *different*-value clobber still ERRORs.

Pinned by `WorkStatusStoreTest` (Test_StuckBlock*, Test_BlockWithActive*,
Test_FreshState*).

**Resting states are exempt (2026-10-18, dev decision).** A work seeker always sees the
job board as ready to extract: its 0 -> 1 step needs no work, time, items or tools, and
the real "is there a job" check runs at extraction (`changeJobForVisitorFromBoard`). A
seeker that gets a job before extracting (the morning `getComputeStatusOverrideForSpecialJobs`
path, or the 1000-tick downtime fallback) leaves the board at state 1 in its per-owner store,
which is the board's resting state, not a stall. `AbstractWorkStatusStore.isRestingState`
(default false) lets a subclass exempt such a block; `TownWorkStatusStore` returns true for a
loaded `JobBoardBlock` at `WorkSeekerJob.MAX_STATE`. A block check rather than a special
rule: the seeker has usually left the job by the time the board would be reseeded, and the
stuck counters are not saved, so a write-time job mark would be lost on reload. day1's
`no-stuck-reseeds` tripwire stays strict for every other spot. Pinned by
`WorkStatusStoreTest.Test_RestingStateBlockIsNotReseeded` /
`Test_NonRestingBlockIsStillReseededBesideARestingOne` (both red without the exemption).

### Chest walk target: a standable neighbour, door side first (2026-10-17 playtest)

`TownContainers.fromChestBlockMaybe` set a room chest's interact position to
`p.relative(doorDirectionFromCenter(room))` unchecked. In the playtest store room (walls
x 104..107, z -61..-59, door (106,-61) north, chest (105,-60)) that cell is the north
WALL, so `ProductionJob.navTargetForContainer` sent villagers into the wall; the
pathfinder parked them on top of the chest ("can't find my way there"), stalling
hunting supplies and dining. It now uses `jobs/InteractionSpots.find` — the same rule
job blocks already used (`DeclarativeJob.doFindInteractionSpot`, now delegating):
door-side neighbour if standable, else any standable horizontal neighbour, else the door
cell for a 1x1 room — with `jobs/WalkTargets.isStandable` (ground solid, foot + torso
clear; `ProductionJob.isValidWalkTarget` delegates to it). If nothing qualifies, the old
door-side step remains the fallback. Pinned by `InteractionSpotsTest` (the playtest room).

### Warp cycle budget (`WarpCycleBudget`, 2026-10-18 playtest)

A catch-up warp out-produced realtime by 2–4×: a fresh hunter banked 19 items in one missed day
(realtime: at most 6 for `hunter/sword`, 8 for `sword_full_day`). Two layers multiplied:

- `ImportantTicks.forVillager` gives each `totalDuration` window `getWarpTicksPerCycle()` (≥ 5)
  sub-steps, meant as one status transition each.
- `PostDowntimeWarper.runToCompletion` runs each sub-step up to 64 inner warps until a cycle
  completes, and every inner warp reduces the job's timer by the same step delta
  (`withTimerReducedBy(workPos, ticksPassed)`), so one 400-tick step burns a 2000-tick hunt.
  Every villager goes through `PostDowntimeWarper` (`MCAdvanceTime.createWarperFactory`).

Fix: each `PostDowntimeWarper` (one per villager) carries a `WarpCycleBudget`. Every warp step
credits its delta; a job cycle may start only once the budget covers that job's
`getTotalDuration` (the sum of its timed states, looked up with a null owner like
`ServerJobsRegistry.canFit`), and a completed cycle spends it. A job resolved while
unaffordable is held (`unaffordedJob`) so the tier rotation does not skip it. Untimed jobs
(duration 0) are never gated.

Known shortfall: the held job is not swapped for a cheaper tier, so a full-day hunter that
finishes one 6000-tick hunt with 5500 productive ticks left banks nothing more (one warp day:
~3–4 items vs realtime's ~6). Bounded under-production, chosen over the unbounded
over-production.

Pinned by `WarpCycleBudgetTest` (pure) and the autotest `hunter/sword [one_day_yield]`
(`*` delta 1..8 over a 24000-tick warp): red on the pre-fix code (got 21), green after (3).
2026-10-29: the cap is now `OneDayYieldCaps.HUNTER` = 15. Outfitter ruling #25 (2026-10-26,
`ee97681d`) raised half-day trips to 5 attempts and full-day to 6, so two half-day trips bank 10 in
8000 ticks and the old cap of 8 failed ~1 run in 3. `OneDayYieldCapsTest` recomputes both one-day
caps (hunter, gatherer) from the job JSON, so the next yield change fails a unit test.
Full suite 71/75, all known reds.

### Known loot lookup ignores its prefix, and leavers depend on that (2026-10-20)

`KnowledgeStore.getAllKnownGatherResults(biomes, prefix)` ignores `prefix` and returns every
leaver's finds in those biomes. That makes the "known jobs produce this" hint list a miner or
hunter as producing a gatherer's apples. Scoping it to the prefix (as CONTEXT.md "Known loot"
describes) was tried and reverted: village/growth stalled at 1 villager, the first hunter stuck
at CANT_REACH and the raw-food quest never closed, because the lookup also gates what a fresh
leaver can extract (its own table has no finds yet). Fix the hint on the hint side (known loot ∩
the job's own table), not here. Ticket:
`.scratch/playtest-2026-10-20/food-producers-list-includes-leavers.md`.

## No "no quests found" fallback batch (removed 2026-10-23)

`AbstractTownFlagTicker` used to call `ensureCompletableQuestsExist` every tick:
after ~500 ticks with every quest complete and no quest-adding morning reward
pending, it asked for a batch for the first villager (`TownFlagTicker.addQuests`
→ `addBatchOfQuestsForVisitor`). Past onboarding that batch re-ran the last
tutorial beat (the miner beat: Mineshaft, Miner job, pickaxes, swords, coal),
whose quests were already satisfied, so backfill closed them the same second and
chat repeated "Quest completed: Mineshaft" every couple of minutes (agent
playtest 2026-10-22, findings:100). Dev ruling: drop the fallback entirely;
quests now come only from the tutorial phases and the quest-completion reward
chain (`TownQuests.defaultQuestCompletionRewards`,
`TownQuestsHandle.addReplacementQuestBatch`). Consequence to know: a town whose
reward chain ends with nothing open gets no new quest from the ticker.
Removal only; there is no unit seam (the ticker is a 30-hook abstract class
with no test double).

### always_consider jobs score between the bands (`JobScoreBands`, 2026-10-23)

`applyScores` keeps the PREFERRED band (score > `PreferredJobAcceptance`, 0.65) when any job of
the root reaches it, else the MIN band (> `MinJobAcceptance`, 0.25). An `always_consider` job
skips the supply gate (`gateFacts` returns max state), so it used to score 1.0 and sit in the
PREFERRED band beside a job that could really be done: cook/stock_fuel and
cook/stock_ingredients tied a ready food job, and the selection shuffle picked (the coin flip,
`.scratch/cook-scoring-tie/`). Dev ruling: keep the bypass, rank it lower.

- `evaluateJob` now scores an `always_consider` job at `JobScoreBands.alwaysConsiderScore`, the
  midpoint of the two thresholds (0.45 at defaults). A ready job (> 0.65) pushes it out of the
  band; when nothing reaches 0.65 it is still a candidate, so stocking runs whenever the root
  has no better work. It never checks whether the chest already holds the item.
- Applies to every job carrying the rule: the four stock jobs (cook/baker) and organizer/fetch,
  which is the only organizer job, so its selection is unchanged. `downtime` / `seeking_work`
  are unregistered meta-jobs, not scored here. The stock jobs are `exclude_from_warp`, so the
  warp list loses nothing.
- Unit seam: `JobScoreBands` (band filter + the score, thresholds passed in; `Config` cannot be
  read in a unit JVM). `JobScoreBandsTest`: ready food beats stock; stock still runs with no
  ready work.

### `canClaim` with no claim: allowed, not a crash (2026-10-25)

A job's claim supplier may return null: the diner jobs claim no spots. `AbstractItemWI`
already reads a null claim as "insert without claiming". `AbstractWorkStatusStore.canClaim`
called `owner()` on it instead, so a diner trying a spot another villager had claimed threw
an NPE during the entity tick and crashed the server. That happened in `village/growth` on
2026-10-25: a hunter in `dining_no_table` hit a spot the cook held, just after the miner
batch's new cook skill (`cook:beef`) was unlocked. A null claim now returns true. Pinned by
`WorkStatusStoreTest.canClaim_aJobWithNoClaimMayWorkAClaimedSpot` (red on the pre-fix NPE).

### Displays in town storage and the work-status store (2026-10-28, pointers)

`TownContainers.getAllContainersAndDisplays` / `getAllStacks` count armor stands and item frames
in town rooms as storage; `getAllContainers` leaves them out (`integration/minecraft/COMPLEX.md`
"Displays count as storage"). `TownWorkStatusStore` seeds an air position holding a display at
state 0 for the display jobs (`jobs/COMPLEX.md` "Display jobs"). `displaysIn` makes one entity
query per room (the room's `BoundingBox.encapsulatingPositions` as an AABB) filtered by
`DisplaySlots.isDisplay`. `TownPossibleWork`'s job-site scan memoizes the town's unique items once
per scan: a display job's block predicate reads them at each display position.

### Town chests carry a touch callback (2026-10-29)

`TownContainers` passes `() -> ChestTouches.touch(level, p)` into each chest's `MCContainer`, so a
villager's take or deposit animates the lid; see `integration/minecraft/COMPLEX.md` "Chest lids
open when villagers use them". The flag tick drives the closes.

### Unmet-need pass skips relaxing villagers (2026-10-29)

`TownPossibleWork.showsUnmetNeed`: a villager on a downtime job gets no UNMET_ITEM need; see
`mobs/visitor/COMPLEX.md` "A relaxing villager has no unmet-item need".

### The work roll takes the longest trip that fits the day (dev playtest 2026-10-29)

"hunter is preferring to work shorter jobs. But longer jobs are more beneficial (and are available)";
ruling: "Longest that fits the day". `JobCycler.nextValid` used to return the first valid job in its
shuffled rotation; the trip variants all scored ~1.0, so the pick was random. It now walks every
valid job and takes the one with the greatest `ServerJobsRegistry.tripLength` (a job that
`leavesTown()` - any status carries `remove_from_world` - returns its `getTotalDuration()`, any other
job 0); ties (all in-town jobs) keep the rotation. Validity still includes `canFit` (finishes by
evening), so late in the day a shorter trip wins. The return from eating is not a separate path: it
goes through the same work roll (`[board] ... dining_* -> sword via work-roll`). `JobCyclerTest`;
autotest `hunter/sword [longest_trip]` (first pick from the board is sword_full_day).

### Missing-room need (2026-10-29)

`TownPossibleWork`'s need pass falls back to `UnmetNeedTracker.primaryRoom` when no supply key
applies and sets `TownieNeed.MISSING_ROOM` with the room id; see `mobs/visitor/COMPLEX.md`
"MISSING_ROOM". The NO_ROOM rows still never write the econ item store.

### PendingJobSwitches.peek (2026-10-30)

The villager card shows a queued "switch after this trip" until it applies, so the store gained a
non-consuming `peek` beside `take` (`PendingJobSwitchesTest.aPeek_showsTheSwitchWithoutTakingIt`).

### Skill card products (2026-10-30)

`TownSkills.detailsResults` fills a skill details card's results. A `biome_loot` job (its
`Work.lootTableDefault`, the result's `default` table, set by `ResourceJobLoader`) lists that table's
items most likely first (`Loots.getMostLikelyItems` → `jobs/gatherer` `LootTableLikelihood`),
whatever the town has discovered; any other job lists its known results (`TownSkills.knownResults`,
`ServerJobsRegistry.getResults`). The Item Jobs screen (#569) reuses it through
`TownSkills.detailsList` to list the skills that could make an item. Before, a loot
job listed only the town's known finds for its table, which was empty for the r23 hunter. The
producer search (`getJobsKnownToProduce`) still uses the known finds.

### Need bubbles only for a villager having a hard time (dev playtest 2026-10-30)

"Villager is walking around with 'they need mutton to work' while happily carrying raw pork to the
kitchen. They should only show need bubbles if they're having a hard time finding work to do."
`TownPossibleWork.showsUnmetNeed(job, status)` now lets the unmet-need pass set UNMET_ITEM /
MISSING_ROOM only for a villager that is seeking work, or whose job is stuck: status NO_SUPPLIES
or NO_JOBSITE, outside downtime and the diners. A villager that is working, eating or relaxing has
the need cleared. (2026-10-29 only hid it for downtime.) The first build allowed only
`seeking_work`, and `farmer/harvest_wheat [no_supplies]` caught it: a farmer stuck in its own job
for supplies must still say so. `TownPossibleWorkUnmetNeedTest` (5).

### "All my requests are done" (dev ruling 2026-10-30)

The dev's idle cook sat by the board saying "They need raw pork to work" with mutton in the chest:
the board's food requests were stocked (paused), and cook:porkchop, the one job still answering an
open request, had no pork. Ruling: an idle villager whose fillable requests are all stocked shows
no need and says "All my requests are done". `RequestsDone.allDone` (pure, `RequestsDoneTest`)
decides it over the villager's unlocked jobs: done when no job answers an open request and at
least one answers a stocked one. Support jobs (`ServerJobsRegistry.makesNothing`: fuel, extract,
stock, display) are skipped: the first autotest run showed cook:fuel and cook:extract "answering"
the open porkchop request with gate Ok, so the cook was never done.

Revised 2026-10-31 (dev ruling): the first version also skipped jobs blocked on a room, supply or
tool, so the porkchop request with no pork left the cook "done". The dev's three cases instead:
a porkchop request and no raw pork shows a raw-pork bubble; raw pork but no coal shows coal; with
porkchop and beef requests and only beef and coal, a cook working through cook:beef shows no
bubble. So an open request keeps the villager from being done whether or not its job can run
(the `workable` flag is gone), and the bubble names that request's blocker first:
`refreshUnmetNeeds` collects `openKeyJobs` (the keys of jobs with `board.answersOpen()`) and asks
`primaryKey` / `primaryRoom` over those before falling back to any held job's key. Without the
preference the no-pork cook bubbled beef: cook:beef answers no request but registers its missing
beef (`GateReason.classify` reports Blocked before it looks at the board). The fallback keeps the
day-1 cook's mutton bubble on an empty board. A need left from seeking work is dropped the moment
the villager starts working (`VisitorMobEntity.clearNeedWhileWorking`, at `setJob` and on each
tick's status sync); before that, the working cook held a stale mutton/porkchop bubble for
~150 of ~2200 working ticks until the next pass.

- `RequestCheck.answersOpen` (`ServerJobsRegistry.answersUnpaused`: a job that makes nothing
  answers paused requests too, so `satisfied != null` can't mean "open") and `answersStocked`
  (`answersPaused`, checked only when no open request is answered) and the per-job `GateReason`s (now computed for every scored job, cached
  in `refreshUnmetNeeds`) feed it.
- `refreshUnmetNeeds` runs it for a villager seeking work, clears an
  UNMET_ITEM / MISSING_ROOM need and records the villager in `requestsDone`; any other pass for
  that villager removes it. Server-side only: `ServerJobsRegistry.getStatusText(job, status,
  townie)` swaps the need line for `message.questown.townie_status.requests_done` when
  `hasDoneAllRequests(uuid)`, and no entity data was added.
- The town-level need registry (economics item store, top-need quest beat) is unchanged: the pork
  need is still tracked for the town, just not shown on the villager.
- Autotests (`cookRequestsBlueprint`: cooked mutton 10 at limit 4, the cook also knows porkchop
  and beef as the dev's cook did, a per-tick probe, 4000 ticks): `cook/fuel [requests_done]`
  (mutton + coal, nothing open: need NONE and the done line on the first done tick),
  `[open_request_no_pork]` and `[open_request_no_coal]` (an open porkchop request: the first
  seeking-work bubble is raw pork / coal and the cook is never done), `[working_no_bubble]`
  (porkchop + beef open, beef + coal: zero ticks with an item/room need while on a cook job that
  isn't stuck). Done is for seeking work only: in the full suite a downtime villager keeps
  downtime's own status lines (downtime already hides needs).

### Glass walls come from the loader's glass tag

`WallDetection.isSolid` fails glass on shape alone (it lets skylight through), so glass is let in
by tag. The tag must be one the loader fills: Forge (1.19.2, 1.20.1) fills `forge:glass` and
`forge:glass_panes`, NeoForge (1.20.6) fills `c:glass_blocks` and `c:glass_panes`. A `c:` tag on
Forge is empty, which made every glass-walled room's door `NOT_ENCLOSED`. Panes also pass as
`IronBarsBlock`. Pinned by the `flag/glass_wall_room` autotest.

## When curated quests appear

On each tick at the fork, `TownQuests.postPathBatchesIfDue` checks the
unposted batches whose `opens_after` prerequisites are complete.
`QuestPathProgress.toPost` holds a batch until its `when` conditions
hold. A waiting batch keeps the path unfinished. The default is no wait.

- `villagers_at_least` checks the current villager count.
- `villager_on_root` checks whether a villager works on that job root.
- `beds_short_at_least` counts missing beds after allowing for bedroom
  quests already open.
- `quests_done` waits for each named quest in another batch of this
  path. The rest of that batch may still be open.

When the batch posts, `PathBatches` includes only quests whose own
`when` holds then. A skipped quest never joins that batch and reveals
no skill. At least one quest must be unconditional.

## Who hears the flag

```mermaid
flowchart LR
    Use["setPlacedBy, useFlag,<br/>TownFlagMenus.showUI,<br/>TownQuestsHandle.showQuestsUI"] --> List["FlagNotificationList<br/>(last FlagNotifyPlayers players,<br/>most recent first; NBT)"]
    Opt["SetFlagNotificationsMessage<br/>(Settings tab toggle)"] --> List
    List --> Rec["TownFlagBlockEntity.notificationRecipients<br/>(listed players who are online)"]
    Rec --> Chat["TownMessages: chat lines,<br/>tutorial + path toasts"]
    Rec --> Adv["town-event advancements<br/>(*Trigger.triggerFor)"]
    Rec --> Other["paths-coming-soon screen,<br/>camp-ready toast, BOP/unlock lines"]
```

- **Distance and dimension don't matter, but the town must be ticking.** A
  listed player in the nether gets every line, yet a flag with no player
  within `TownTickRadius` (compared against the squared distance, so 100
  blocks at the default 10000) stops ticking and has nothing to send.
- **A player who opted out holds no place on the list**, and their later clicks
  don't add them back; turning notifications on puts them at the front.
- **Advancements a player earns by their own action in the flag's screens**
  (first flag menu, first BOP view/spend, farm quest, crafting, a work request)
  stay with that player, skipped when they opted out. Campfire sleep,
  ApproachTownTrigger and talking to a visitor ignore the list.
- A flag saved before the list existed loads with nobody on it: its town is
  silent until someone opens it.
- TownMessages' BroadcastPacer logs `Broadcasting message` only for a line
  it sends at once; a queued line (`Queued broadcast`) is sent later without
  a log line.

## Onboarding beats from questown_onboarding/onboarding.json

```mermaid
flowchart LR
    Start["JobFileEvents<br/>(server start)"]
    L1["QuestPaths.LISTENER<br/>questown_paths/"]
    L2["OnboardingPaths.LISTENER<br/>questown_onboarding/"]
    All["QuestPaths.all()<br/>(curated paths)"]
    ById["OnboardingPaths.path()<br/>(one file, every beat)"]
    Flag["setUpQuestsForNewlyPlacedFlag<br/>(the starters)"]
    Tick["TownQuests.tick:<br/>postOnboardingBatchesIfDue"]
    Fork["atTheFork:<br/>the file's last batch done"]
    Paths["postPathBatchesIfDue"]
    Build["addPathBatch<br/>(pathQuestBatch, on_post, tag)"]
    Start --> L1 --> All
    Start --> L2 --> ById
    ById --> Flag --> Build
    ById --> Tick --> Build
    Tick --> Fork --> Paths
    All --> Paths --> Build
```

- **One file holds every beat, and the engine posts each.** A new flag
  gets the file's starters (campfire, gate). Every tick,
  `postOnboardingBatchesIfDue` posts each batch whose `opens_after` are
  done and whose `when` holds, with its `on_post` and, unless the batch
  turns it off or has a message, the new-quests notice. A town with no
  onboarding batch posted (one from before onboarding) gets none.
  `OnboardingFileGoldenTest` holds each posting equal to its golden file
  under `src/test/resources/onboarding_golden` (its quests, reward and
  posting effects).
- **No quest request moves onboarding on.** Onboarding rewards give only
  their gifts (a villager, Blocks of Progress, the camp toast); a request
  that arrives before the fork waits in `addTutorialBatches` until
  `pastOnboarding()`. The saved day-one rewards (`add_empty_room_batch`,
  `add_basics_batch`, `post_first_work_request_quest`) still load and do
  nothing.
- **The fork is the file's last batch done** (`atTheFork`, the miner
  beat). There the curated starters post, and `pastOnboarding()` turns
  true. With no curated path loaded, the Java fallback (top need, crafter,
  supply chain) runs from quest requests after the fork.
- **The file's flags drive three checks.** `TownQuests.isArrivalGateOpen`:
  villagers after the first wait on the quests marked `holds_arrivals`
  (the raw food). `TownQuests.boardBubbleEnded`: the job board's bubble
  ends with `ends_board_bubble` (the first work request).
  `TownQuests.campNightsDue`: the camp-ready toast runs from the campfire
  batch's done until its `camp_nights_until` batch (the gate) is.
- **Onboarding never reaches `QuestPaths.all()`.** Every beat's quests
  carry the tag `questown:onboarding/<batch id>` and get the beat's own
  reward, not `PHASE_PATH_END`. No curated path owns that tag, so
  `VillageGrowthExecutor`'s fork and loot checks, which read only curated
  tags (`QuestPaths.isCurated`), ignore onboarding.
- **A file that did not load means no onboarding.** The loader logs it
  once at load (missing, rejected or another id); new flags then get no
  quests and the engine posts nothing. A second file with the same id is
  dropped and logged; the first stays loaded.
- **Old saves are not converted.** Only beats posted by this build carry
  the tags; a town saved before them keeps its untagged batches.
- The Cook follow-up in `onboarding.json` asks for 15 Villager Snacks.
  The Cook earns 200 XP per batch and makes three snacks. Five batches
  earn the 1,000 XP needed to level up.
- Like path files, these load once at server start; `/reload` does not
  reload them.
