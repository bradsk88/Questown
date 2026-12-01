# Job proficiency — a both-paths work-speed multiplier

A per-**townie**, per-**proficiency-id** level in `[0,1]` that scales how fast a townie
completes work. It is applied on the **realtime** path *and* the **warp** path at the one
place they converge, and it levels once per **completed work action**. Design in
`docs/adr/0010-job-proficiency-both-paths-multiplier.md`; vocabulary in `CONTEXT.md`
("Proficiency"). Storage is documented in the second map below, not in `town/`.

**Inert on purpose, not merely incomplete**: no job JSON declares `proficiency_id`, so the
declared-id pool is empty, seeds are empty, and every multiplier is `1×`. It must stay that
way until the speed band is re-centered (last section) — until then, turning the feature on
can only subtract.

## Read + write: one seam, two paths

```mermaid
flowchart TD
    JSON["job JSON: optional proficiency_id"] --> Loader["ResourceJobLoader\nWork.withProficiencyId"]
    Loader --> Reg["ServerJobsRegistry\ngetProficiencyId / getAllDeclaredProficiencyIds"]

    Reg --> RT["RealtimeWorldInteraction.getWorkSpeedOf10\nmood x 10, scaled by mult, clamped 1-10"]
    Reg --> WP["TimeWarpWorldInteraction.getWorkSpeedOf10\nmoods.compute / 10, scaled by mult, clamped 1-10"]
    RT --> Apply["AbstractWorkWI.applyWork -> decrWork"]
    WP --> Apply

    Apply -->|"workLeft exhausted"| Done["onWorkActionCompleted"]
    Done --> Math["AbstractWorldInteraction.levelProficiencies\n-> Proficiency.levelUp: +gain x D on P, -decay x D on every other held id"]
    Math --> RTW["realtime: villagerHandle.setProficiencies"]
    Math --> WPW["warp: town.withVillagerData + withProficiencies"]
```

- Both `getWorkSpeedOf10` overrides call the **same** two base-class
  (`AbstractWorldInteraction`) helpers —
  `proficiencyMultiplier` (`Proficiency.multiplierFor(level, MIN, MAX)`; `1×` for a null
  proficiency-id) and `applyProficiencyToWorkSpeed` (the 1–10 clamp, see below) — and that
  sharing is what makes effective speed path-symmetric. Both `onWorkActionCompleted`
  lanes likewise funnel their leveling through the shared `levelProficiencies` seam: a
  config-wiring 3-arg overload over a pure 4-arg overload that JUnit can drive
  (the mod config is never loaded under the test LoaderApi).
- `D` is the WI's `interval` = job JSON `cooldown_ticks` = `WorkWorldInteractions.actionDuration`.
  Leveling is therefore **per completed action, not per tick**, and warp credits **N actions**
  for free because it re-enters the same `applyWork`.
- **Timer jobs** (gatherer/baker) advance on timed states and never reach `decrWork`, so they —
  and any job without a proficiency-id — are inert **by construction**, with no job-type branch.

## Storage: two lanes, one bridge

```mermaid
flowchart LR
    Live["TownVillagerProficiencies\nlive per-uuid holder"]
    VD["TownState.VillagerData.proficiencies\nwarp-side immutable copy"]
    Live -->|"TownFlagState build"| VD
    VD -->|"TownFlagState load -> setProficiencies"| Live
    Live -->|"TownVillagerHandlerSerializer\nunder NBT_VILLAGERS"| NBT["town data blob"]
    VD -->|"TownStateSerializer\nvillagers[].proficiencies"| NBT
    NBT -->|"ADR-0009 whole-blob copy"| Moved["relocated town"]
```

- Mirrors the mood/effects split exactly: live holder for realtime, `VillagerData` field for
  warp, `TownFlagState` bridging both directions each warp round-trip. Both lanes persist, and
  the warp-side copy is the one that wins on load — same authority the mood lanes use.
- **Seeding** happens at `TownVillagerHandle.register` (`Proficiency.seed` — UUID-seeded RNG,
  `PROFICIENCY_SEED_COUNT` distinct ids drawn from the declared pool), guarded by `isSeeded`;
  the warp-wake path then **overwrites the seed** with the persisted map, so loaded and
  relocated townies keep their levels.
- **Relocation needs no bespoke code** — both lanes ride the town data blob. The
  `flag/relocate_nearby` autotest stamps a known level pre-move and asserts it post-move
  (check 9), rather than assuming the copy carried it.

## The acceptance gate

`farmer/harvest_wheat [proficiency_parity]` is the ADR-0010 gate: the same work must move
proficiency by the same amount live or offline. Both windows measure the **same villager** —
the executor's realtime window, then an explicit `warpTime` inside the assertion — because the
executor kills and respawns the roster between its own warp and realtime phases, which would
leave the two halves describing different townies.

```mermaid
flowchart TD
    Post["postSpawnAction:\noverrideProficiencyIdForTest + baseline levels"] --> RT["realtime window\n(executor-monitored)"]
    RT --> Assert["customAssertion"]
    Assert --> M1["measure: gain / actions"]
    M1 --> Reset["reset to baseline + regrow crop\n+ publishStateToTileForTest"]
    Reset --> WP["warpTime(48000)"]
    WP --> M2["measure: gain / actions"]
    M1 --> Cmp{"per-action gain\nand decay equal?"}
    M2 --> Cmp
```

- Work is counted as **completed actions of proficiency-bearing jobs**
  (`AbstractWorldInteraction.getProficiencyBearingActionsForTest`), not produced items: a
  villager's held stack and a chest stack don't count alike. Normalizing per action is what lets
  two unequal windows be compared — and it is what makes a stale-data bug show up as a
  mismatch rather than as two identical numbers.
- The gate asserts **both paths did non-zero work** before comparing. Without that, zero work on
  either side makes every ratio vacuously equal — the one way this test could pass while
  measuring nothing.
- Three seams exist only for this gate: the proficiency-id override (shipped JSON declares none,
  so the leveling code is otherwise unreachable), the action counter, and
  `publishStateToTileForTest` — warp advances the **tile's stored state**, so a test that mutates
  a villager and warps must publish first or it silently measures the pre-mutation world.
- Two of those seams are **process-global** (a static counter and a static override map), so a
  scenario that left one set would skew the *next* scenario's numbers instead of failing it.
  `TestExecutor`'s constructor clears both. Cleaning on construction rather than teardown is the
  point: a scenario that throws mid-run cannot poison its successor, because the successor
  cleans up before it starts.

## Speed band saturation — the open blocker

`getWorkSpeedOf10` feeds `State.decrWork`, whose contract is **1–10**. The multiplier scales that
number, so the product is clamped by `applyProficiencyToWorkSpeed`. The clamp itself is not
negotiable: without it a well-fed townie past level ~0.33 computes 11+ and throws *inside the warp
loop*, whose handler downgrades the crash into a silently lost visit.

The **saturation** it causes is a defect, not the intended ceiling. Proficiency and mood compete
for the same band: at neutral mood (base 7) the reachable spread is a fair ~4–10, but at max mood
(base 10) every bit of upside is clamped away and only the 0.5× floor remains — so mastery is
worth *less* the better you treat a townie, which inverts what this feature exists to do.
ADR-0010's **Amendment (2026-07-26)** rules on this: re-center the band before any job JSON
declares a `proficiency_id`. Whether that means lowering the well-fed base or widening the
`decrWork` band is deliberately still open there; both have wide balance blast radius.

## Why `getProficiencyId()` defaults to null

`AbstractWorldInteraction.getProficiencyId()` returns null unless overridden, so a *new* subclass
is silently proficiency-inert rather than failing. That is deliberate, and it was re-confirmed
rather than assumed: the default is what keeps JUnit's world-interaction doubles away from
`ServerJobsRegistry`, which they never initialize, and "no proficiency-id" is already a
first-class state here (timer jobs and untagged jobs are inert **by design**) — so null is not an
accident-shaped value in this feature.

The cost is real but small: exactly two production subclasses resolve an id
(`RealtimeWorldInteraction`, `TimeWarpWorldInteraction`), and a hypothetical *third* execution
path that forgot to override would grant a flat 1× forever with nothing failing. Making the method
abstract would not actually prevent that — the path of least resistance in a new subclass is
`return null`, the same silence with a compiler prompt in front of it. The mechanism that *would*
prevent it is a test asserting every concrete production world-interaction resolves its id through
`ServerJobsRegistry`. That is worth adding when content-tagging makes the feature live, not while
it is inert.

## Reading an LZCD dependency before `populate()` — the `describe()` NPE trap

`LZCD.Dependency` nodes (`hasSupplies`, `hasSpace`, `containsWorkableBlocksAtAnyState`,
`RoomsWithWorkableStatefulBlocks`, …) compute lazily: `populate()` fills the `value`
(`Populated<WithReason<Boolean>>`) field, and **only then** is `value` — and therefore
`describe()` (which reads `value.value()`) — valid.

The `JobStatuses` decision tree evaluates branches in order and short-circuits, so a node
on an *unevaluated* branch is never populated in that compute pass. Any code that reads
such a node "just for a log string" without populating first NPEs — and if that happens
inside an entity tick, the `ReportedException: Ticking entity` takes the whole server down
(observed 2026-10-06: a dev-probe in `DeclarativeJobTicker.getStateComputer` read
`containsWorkableBlocksAtAnyState().describe()` for a `NO_JOBSITE` cook, where the tree had
chosen the supplies branch and never touched the workable branch).

Rule: a dependency read for display is safe only via `populate()` first (read-only — it
recomputes from town state, no side effects), or guard a null `value`.
`RoomsWithWorkableStatefulBlocks.describe()` is now null-safe as defense-in-depth.

## Usual-routine circuit: with prioritized extraction, extraction beats dropping-loot

The root node of `JobStatuses.usualRoutineRoot` ("work without items",
i.e. `tryChoosingItemlessWork`) is evaluated *before* any of the
dropping-loot nodes, gated on `prioritizeExtraction` +
"not already going to jobsite". So for jobs that set
`SpecialRules.PRIORITIZE_EXTRACTION` (notably `BOPDepositorWork`), a
villager holding its work item with an extractable product available
resolves to `EXTRACTING_PRODUCT` — even with a full inventory — and never
lands on `DROPPING_LOOT` first. This is the behaviour the old
"THIS IS BLOCKING BOP Depositor" test TODO described as missing; the
2026-10-10 close-out added the two pinning tests
(`JobStatusesTest.usualRoutineRoot_resolve_shouldExtractProduct_NotDropLoot_*`)
and found the circuit already correct, so the marker was removed.

# Where the job plumbing lives (2026-10-09 declarative consolidation)

The legacy `*Clean` helpers are gone — the jobs logic now canonically lives in
`jobs/declarative/` (plan: `docs/plans/2026-10-09-001-refactor-declarative-jobs-consolidation-plan.md`):

| Was | Now |
|-----|-----|
| `jobs/JobsClean.shouldTakeItem` / `hasNonSupplyItems` / `tryTakeContainerItems` / `SuppliesTarget` | `declarative/SupplyItems` |
| `jobs/JobsClean.rooms` / `isUnfinishedTimeWorkPresent` / `getStatesWithUnfinishedWork` / `getEntityCurrentJobSite` / `findJobSite` | `declarative/DeclarativeJobs` (static) |
| `jobs/ContainersClean` (+ `Block`/`JobSite`) | `declarative/ContainersClean` |
| `jobs/WorkWorldInteractions` (+ `ALWAYS_EMPTY_RESULT_GENERATOR`) | `declarative/WorkWorldInteractions` |

Two `DeclarativeJobs.rooms` overloads now coexist in-class: the original MC-specialized
(`Integer, RoomsNeedingVillagerInput<MCRoom,…>, WorkStatusHandle, Predicate`) is a thin
delegate to the moved generic one. A future dedupe should inline the generic body into the
MC specialization (callers are `MCRoom`/`BlockPos`/`WorkStatusHandle` typed) and drop the
generic overload — the opposite preserves the least-used signature.
`JobsCleanTest` / `JobsCleanShouldTakeItemTest` names historically refer to `SupplyItems` — the class is `declarative.SupplyItems`.

## Work-only state 0 — the start-gate trio (2026-10-09, cook/stick stall)

A job whose state 0 declares **only `work`** (cook/extract: `"work": 0.1`, no tools,
no ingredients) used to be unloadable / unstartable; the stick in its JSON was a load
workaround ("//TODO: Make jobs work without tools"). Three independent gates each
rejected a work-only state-0 block; all three were fixed in one commit and the stick was
removed from `data/questown/questown_jobs/cook_extract.json`:

1. **Loader** (`ResourceJobLoader.workStates`): `valid = valid || i != 0` made work-only
   state 0 throw `IllegalJobDefinition` — and with `CrashOnInvalidJobs = true` (the
   default and the run-config value) that is a server crash at job load, so the de-stick
   and this gate fix must ship together. cook/extract is the only work-only state-0 job
   in the data (every other work state also declares a tool).
2. **Room visibility** (`RoomsStatusLogic.compute` work bucket, `!requiresTools` only):
   the per-state filter was `State::hasWorkLeft`; a fresh/finished block of a
   work-declared state (workLeft 0 — cook's 0.1 floors to int 0) made the room
   *invisible* (empty `rooms-needing-input` map → `NO_JOBSITE`). The bucket now admits
   any state that declares work (`workDeclaredAt`, key presence even at floored 0)
   while still requiring `canClaim` (lock-in: `matExcludedByCanClaim`, 2026-10-07).
   Time-wait blocks can't match: a completed work state advances its processing state
   before the timer starts, and time states declare no work.
3. **Itemless-work admission** (`DeclarativeJobs.getStatesWithUnfinishedWork`, fed to
   `TickTownProvider.getStatesWithUnfinishedItemlessWork` → the status circuit's root
   "work without items" branch): the filter was `workLeft() > 0`; a fresh work-only
   block never reported itself. It now also admits `workDeclaredAt(state)`.

Why it matters end-to-end: with (2)+(3) the room is visible AND the state is reported,
so `tryChoosingItemlessWork` returns `fromJobBlockState(0)` (a working status); the
zero-work `tryWork` advances the block straight to `maxState`, and extraction fires at
`action >= maxState` (the post-extract `getResetFunc` resets the block to fresh — so
"block back at state 0" after a finished cycle is *correct*, not a stall). Supply-item
status for work-only states is `NOT_REQUIRED` (`getSupplyItemStatuses`), so the
"use items" branch can never fire for them — the itemless branch is the only entry.

Pinned by: `RoomsStatusLogicTest.compute_workOnlyState0_freshBlock_yieldsWorkOnlyBucket`
(the (2) contract, `dueToWorkOnly=true`), `CookEquivalenceTest.
cook_extract_workOnly_state0_emptyInventory_shouldExtractProduct` (the end-to-end cycle,
work-only JSON, empty inventory), `JobIntegrationTest.cook_extract_shouldLoadCorrectly`
(the de-stick'd data shape). Timer-wait regression tripwires: the baker/fisher
equivalence suites (`JobIntegrationTest`, `TickerAdvancerEquivalenceTest`).

### Consequence, found on re-watch (2026-10-09): `roomsAtState` NPE

The admission widened the state set `JobStatuses.tryChoosingItemlessWork` walks
(`town.getStatesWithUnfinishedItemlessWork()`, fresh-computed) and it reads each
state from the *cached* room map via `TickTownProvider.roomsAtState`, which did
`roomsNeedingVillagerInput.get().get(state).stream()` with no null guard. On a
fresh-world morning (kitchen registered two seconds earlier, no state-0 room in
the map yet) the held `self_sufficiency` run crashed the server thread
(`run/crash-reports/crash-2026-10-09_19.45.25-server.txt`;
`.scratch/cook-stick-rewatch/`). Guard: a state absent from the map answers an
empty room set, not a crash. Pin-by
`TickTownProviderTest.roomsAtState_stateAbsentFromRoomMap_yieldsEmptyCollection`
(the builder's room map is empty, so any state hits the guard). The two
suppliers diverge in time — fresh state set vs cached room map — so every
admission-path change has to assume `roomsAtState` can be asked about a state
the map does not hold. `TimeWarpWorldInteraction.roomsAtState` (the warp side)
was already guarded.

## Equivalence tests: equivalence is not completion (2026-10-09, hollow cook tests)

The `…tickerAndAdvancer_shouldProduceEquivalentResults` suites compare two simulation
sides field-by-field (`EquivalenceTestFramework.SimulationResult`: inventoryItems,
productExtracted, jobBlockState, workRemaining) and assert only that the fields are
*equal on both sides*. The "advancer" side is the same `DeclarativeJobTicker` sampled at
`ImportantTicks`'s sparse warp ticks (framework line ~342), so shared-code regressions
stall both sides identically and "equivalent" passes vacuously. Proven live: with the
tags unresolvable (below), `cook_fish` and `cook_fuel` both ran 200/50 ticks to
`productExtracted=false, jobBlockState=0, workRemaining=0` and the tests were green.

Two contracts now hold:

1. **Every equivalence test also asserts the terminal effect on BOTH sides** —
   `assertTrue(tickerResult.productExtracted() && advancerResult.productExtracted())`
   (added to all four cook tests; `cook_fish`/`cook_fuel` are the first tests in the
   family ever to have carried a non-vacuous assertion).
2. **Job tool/ingredient keys that are tags (`#ns:name`) resolve to real item sets in
   the harness** — `TestTagResolver` (test-only), wired at both predicate-building sites:
   `TestWorldInteraction.itemPred` (what `getChecks()` serves the ticker) and
   `TestTickerDependencies.buildPredicateMap` (`asChecks()`). Resolution order: the
   classpath resource `data/<ns>/tags/items/<name>.json` (vanilla: singular `item`)
   — so `#questown:*` reads the mod's own tag files, and `#c:*`/`#forge:*` read the
   copies inside the NeoForge universal jar (which *is* on the test classpath).
   Nested `#` entries expand recursively; NeoForge's weighted-object entry form
   (`{"id": …, "required": false}`) is read by its `id`, optional entries skipped.
   Vanilla tag data that no jar on the classpath provides is **vendored** under
   `src/test/resources/data/…` (as of 2026-10-09: `minecraft:{coals,logs,planks,
   saplings}`, `forge:mushrooms` — the coals/mushrooms contents verified against
   real data files; the 8-wood logs/planks/saplings sets are BELIEVED-from-knowledge
   of the vanilla 1.20.6 composition, extend as needed). An unresolvable tag
   throws instead of leaving the gate unsatisfiable.
   Test inventories may carry **tag references as items** (`TestItem("#minecraft:coals")`
   stands for "some member of that tag" — the pre-existing declarative tests seed
   this way): a tag gate matches the same tag or an intersecting tag's item; a
   literal gate matches a tag item iff the literal is a member; an empty slot
   matches nothing. The literal-equality default (`item.value.equals("#…")`) was
   the vacuous-stall bug: a tag tool could never match a literal item, both sides
   idled identically, equivalence passed. Pinned by `TestTagResolverTest`
   (8 cases: literal/tag gates, tag-as-item equality + intersection, nested
   expansion, the empty-slot and throw contracts, dependency-jar namespaces).

Scope note: `#c:*` (common-convention) tags and unvendored vanilla tags are
unresolvable on purpose — a loud throw in the test beats a silent stall.

# Warp-lane work-block seam: `Work.isJobBlockAt` / `ServerJobsRegistry.jobBlockAt` (2026-10-10)

`PostDowntimeWarper` assigns a job its real room container block for the warp lane through
`ServerJobsRegistry.jobBlockAt(job, level, pos)` → `Work.isJobBlockAt(blockInfo, pos)`,
which tests `Work.shouldInitializeWorkState` — the block-identity predicate the v2 loader
builds in `ResourceJobLoader.shouldInitWS` (block id + optional `int_state` + air-above),
**without** the `has_item_in_slot_initially` slot comparator and without the special-rule
`postJobBlockCheckPassed` tail that `isJobBlock` appends. Rationale (the slot gate tests the
world as it is, the warp still has to produce it — `baker/extract`'s `2/bread` gate can never
match the oven a warp is about to bake): `town/COMPLEX.md` "Post-downtime warp work-block
assignment".

BlockInfo variants:
- `ServerJobsRegistry.levelBlockInfo(level)` — pos-aware, reads `level.getBlockState(p)` /
  `getBlockEntity(p)` at the queried position (the air-above check works); production path.
- `ServerJobsRegistry.blockInfo(state, entity)` — position-agnostic capture (same state for
  every queried position); the plain-test helper. The air-above check is degraded there
  (a non-air block always fails it); no job that needs air-above should be assigned through
  the captured variant.

v1 jobs pass the same block-ingredient `BiPredicate` into both `WorkLocation` slots
(`ResourceJobLoader` v1 path), so the seam degrades to the old v1 identity check — no
content gate exists there to begin with.

## Job data v2 `block` is an object, and the production loader is the load gate

`ResourceJobLoader.workFromJsonV2` requires `"block"` to be a JSON object (`{"id": …}`);
the v1 string form throws `"block must be an object"` and the job is skipped at server
start (logged; `crash_on_invalid_jobs` can escalate). The 2026-10-10 cook-shape migration
shipped `baker_stock_wheat`/`baker_stock_coal` at `version: 2` with the v1 string form, so
both stock jobs silently failed to load — the MC-free `TestJobLoader` never inspects the
`block` field, so `JobIntegrationTest` coverage stayed green. Pinned by
`BakerStockJobLoaderTest`: it feeds the two files through the PRODUCTION
`ResourceJobLoader.ReloadListener.apply` (vanilla bootstrap in `@BeforeAll`) and asserts the
v2 fields survive the real parse (parents, room, `ALWAYS_CONSIDER`/`EXCLUDE_FROM_WARP`).
Any new v2 job file should be load-tested the same way, not only through `TestJobLoader`.

## `starter_recipes` — per-item initial unlock on expanded templates (2026-10-12)

The cook simple-furnace template (`cook_simple_furnace_food.json`) expands at
load time into one job per raw item in the
`questown:villager_simple_furnace_food_raw` tag (mutton, beef, rabbit, …). A
blanket `unlocked_with_root_job` on the template would bulk-grant every food
recipe — the skill-unlock ruling rejected that (recipes ARE the leveling
progression). But a cook with only extract + fuel "has no cook jobs" (the
2026-10-12 day-1 playtest; `.scratch/day1-playtest-2026-10-11/new-cook-has-no-cook-works.md`).
The seam is the template's `starter_recipes` JSON array: `makeCookJobs` parses
it and ORs membership into each expanded job's `unlocked_with_root_job`, so
the listed items join the root's initial set (`ServerJobsRegistry.getDefaultWork`)
for EVERY staffing path — spawn, register, job-change, BOP — without any
Java special-case. Per-item and data-driven: adding a new starter is a one-line
JSON change. The 2026-10-15 onboarding-only grant
(`ChangeJobReward.onboarding` flag) is gone — it was the same grant narrowed
by the wrong gate. Test: `CookStarterRecipeLoaderTest` pins the JSON load
gate; the registry-bound expansion itself is `@Disabled` with the reason
(the questown item tag does not load in vanilla bootstrap).

## Leaver-return read: `DeclarativeJob.getLeaverReturn` (G3, 2026-10-12)

## `available_at_level` — the skills-tab level gate (2026-10-13)

A job is only visible/unlockable in the skills tab once the townie's level
reaches the job's `available_at_level` (JSON field, default
`Work.DEFAULT_AVAILABLE_AT_LEVEL = 2` - the first level the tab appears; townies
start at level 1, so a fresh town has no unlockable jobs and the tab is hidden).
The 25 blacksmith material-tier files (`blacksmith_{wood,stone,iron,golden,diamond}_
{axe,shovel,pickaxe,hoe,sword}.json` - crafter-family ids, not a blacksmith root)
carry the values: wood 3, stone 5, iron 8, golden 11, diamond 14 (lowered 2026-10-26 for the
Outfitter path, plan ruling 15; were 7 / 12 / 17 / 22 / 27). The gate
lives on the **job, not the layer**: `ResourceJobLoader` parses the optional int
into `Work.availableAtLevel`; `ServerJobsRegistry.getAvailableAtLevel(JobID)` is
the lookup (pre-startup NPE guard, like `getAllRootJobs`); `TownVillagerUIsHandle.showUI`
filters `getChildJobsKnownToExist` (every known child under the villager's root, since
2026-10-26; `town/entity/COMPLEX.md` "Skills tab") by level and the empty set is what hides the
tab (client-side via `VillagerMenusPayload.showSkillsTab` + `VillagerTabs.
hideSkills`/`forMenu` gate); `UnlockJobMessage` re-checks server-side so a stale
client or a direct packet can't unlock a not-yet-available job. Onboarding jobs
are never retroactively gated: the gate only affects the skills tab's unlockable
set, not existing grants.

- Data oracle: `JobAvailableAtLevelDataTest` pins the 25 tier files to their
  values AND asserts no other job JSON carries the field (default semantics).
- `WorkAvailableAtLevelTest` pins the default + the `withAvailableAtLevel` chain.
- `ServerJobsRegistry.getParentOf(JobID)` (2026-10-26) reads a job's `parentID`, for revealing a
  curated path's named skill under its parent (`TownVillagerHandle.revealSkill`).

The timed leaver trip ("when will the leaver be back") is the gate-mat
timer: while a leaver job's timed state (the `time` work state — the roam
tail) is in flight, the per-owner work-status store holds a countdown at
the gate-mat pos, and its expiry is the point the townie is clear to
re-enter town. `DeclarativeJob.getLeaverReturn(TownInterface)` reads it:
`ticker.workSpot()` → job-block pos → the owner-scoped
`TownFlagBlockEntity.getRealWorkStatusHandle` (`SHARED_WORK_STATUS` →
global lane, same split as `getWorkProgressDebug`) →
`getTimeToNextState` (remaining) and `getJobBlockState` (current
processing state, whose declared time — `checks.getTimeForStep(state, 0)`
— is the trip total; the timer was set to exactly that value when the
block advanced into the state). Returns `jobs/LeaverReturn` (absolute
server `getGameTime()` + remaining, total) or null when any link is
absent. `VisitorMobEntity.getLeaverReturn()` is the thin owner-side
delegate; the consumers are the villagers-menu payload (gui/COMPLEX.md
"Leaver-return progress bar") and nothing else.

## Foreign work-state records read as fresh: the shared block-state slot (2026-10-14)

One job block position carries a SINGLE per-owner work-state record
(`WorkStatusHandle.getJobBlockState(pos)`), but several works can share that
block as their location with DIFFERENT state numbering: the flag block hosts
`bop_depositing` (states 0–2) and `DowntimeWork` (states 0–9) at the same
`SpecialQuests.TOWN_FLAG` location. A cycle interrupted mid-sequence (downtime
→ seeking_work at state 3) leaves the record where it was; completed cycles
reset to `State.fresh()` (`AbstractWorldInteraction` l.309/l.601), so only
*interrupted* cycles leave foreign records.

Read sites must normalize: **`processingState > maxState` ⇒ read as
`State.freshAtState(0)`** — an out-of-range value can never advance itself in
this job's state machine. The three sibling read sites (the "must agree"
warning in `DeclarativeJobs.rooms`):

- `DeclarativeJobTicker.computeRoomsNeedingInput` (supply loop) — had it first
  ("a foreign job's bare write, or an expired timer that overflowed past this
  job's maxState");
- `DeclarativeJobs.rooms` (the status gate behind NO_JOBSITE/NO_SPACE) and
  `DeclarativeJobs.findJobSite` (spot claim) — 2026-10-14 playtest: the gate
  read the raw foreign 3, found no spot at 0/1, and the BOP depositor soft-
  locked (ticket `.scratch/playtest-2026-10-14/bop-deposit-stall-and-
  duplication.md`; each stalled re-entry also re-granted a BOP — the
  hand-out is now idempotent, `town/entity/COMPLEX.md` "Earn → latch →
  assign"). Pinned by `DeclarativeJobsRoomsForeignStateTest` (red-verified;
  the in-range + null cases pin the existing behaviour against
  over-normalization).
- `DeclarativeJob.listAllWorkSpots` (the work loop's spots-by-state, read by
  `JobLogic.doTryWorking` and `setWorkLeftAtFreshState`), through
  `DeclarativeJobs.inRange` (2026-10-29). Dev playtest 2026-10-28: a depositor
  leveled up after dusk stood at the flag at state:0 holding its BOP all night;
  downtime's 6 or 8 filed the flag under a state the depositor never works, so
  `doTryWorking` found no state-0 spot ("Production spot was null somehow" every
  tick). A missing record stays missing there (an unseeded spot). Autotest
  `flag/bop_deposit_at_night`: 0/4 before, 3/3 after; unit
  `DeclarativeJobsRoomsForeignStateTest.inRange_*`.

**In-range foreign records: flag jobs start fresh (2026-10-31).** Normalizing only catches a
foreign state *above* the reader's maxState. Downtime's 1 is in range for a diner (0-2): in
`hunter/sword [sleep_mid_trip]` a hunter relaxed before the sleep (downtime wrote
`state=1, workLeft=0.3` at the flag), and after it the diner read that as its own meal in
progress. `workLeft > 0` made it unfinished itemless work, the status went GOING_TO_JOB, and
`findJobSite` (state 1 wants food in hand) answered "No job sites": no walk target until
`dining_no_table` timed out, then `dining_raw_food` likewise (both hunters at once in one run).
No flag job resumes another's cycle, so `TownVillagerHandle`'s `setJob` clears the villager's
record at the flag when the new job `worksAtTheFlag()` (downtime, the diners, BOP depositing).
Found by logging `findJobSite`'s reason, the itemless states and the admitted `State` in a
failing run; registry-bound, so the autotest is the pin (`hunter/sword` repeats; see the
`declaresUnfinishedWork` ingredient-state bullet for the first cause of the same symptom).

**One spot per position across matches.** `DeclarativeJobs.rooms` folds every
job-site match into one per-position spot map. Overlapping job sites put the
same block in two matches, and the old `ImmutableMap.Builder` threw "Multiple
entries with same key". That crashed the server the morning after a Kitchen
Diner was built (playtest r12 #11, 2026-10-23: `gatherer:dining`/`cook:dining`).
A spot's state and job-block flag are functions of its position alone, so the
maps keep the first entry (`putIfAbsent`). The per-room status lists still count
the block once per room. Pinned by `DeclarativeJobsRoomsSharedBlockTest`
(red-verified on the exact exception); verified live on the r12 day-12 world.

## `TownHasSupplies` requirement gate: no workable state ⇒ full requirement set (2026-10-14)

`TownHasSupplies.doPopulate` builds its "relevant ingredients/tools" from the
states that currently have a **workable** block (`roomsHaveWorkableBlocks`
true). That is right while a cycle is mid-work (only the active state's
supplies matter), but it is a **deadlock trap** at cycle boundaries: when the
job block sits at a terminal/timer state, *no* state is workable, the
requirement set collapses to empty, and `town has supplies` goes false even
though the village chest holds exactly the tool the next cycle needs.

Live instance (2026-10-14 playtest, `.scratch/playtest-2026-10-14/hunter-
stuck-sword-need-10-14.md`): the hunter's short-variant mat
(`hunter/sword`, states [tools, work, time 2000], maxState 3) sat at state 3
(extractable). The hunter no longer held its sword (an earlier drop-loot
deposited it — tools taken by the supply getter are not `locked()`), so the
status circuit needed the "get work supplies" branch to re-acquire it. Its
gate (`dTownHasSupplies`) read false because the sword requirement was
filtered out before the container scan — the gate dumps showed
`relevant tools = []` + `No matches found for … in any containers` while the
village chest listed `stone_sword`. The hunter then oscillated
NO_JOBSITE↔seeking_work indefinitely (job-change commands looked like a no-op
because the status is block-state-driven; the econ tab's "needs swords" was
the same root, not a separate room bug).

The fix: after the workable-state pass, if both requirement lists are empty
**and** at least one state exists, re-collect from **all** states (full
requirement set). The hand-off side was verified clean, not part of the fix:
`DeclarativeJobTicker.stateForJob` already normalizes a terminal mat
(`processingState == maxState && !hasWorkLeft() && timeToNextState == null`)
to `State.fresh()` (see the section above), so the gate room still reports the
tool as a need and `DeclarativeJob.setupForGetSupplies` (closest-chest scan
via `cleanRooms()` predicates) can hand it over. Pinned by
`TownHasSuppliesTest` (the no-workable-state case was red on
pre-fix code with the live dump's exact failure signature).

## `SpecialRules.CLAIM_SPOT` constant matched no job data (2026-10-14)

All 12 job JSONs spell the work-claim rule `claim_workspot`; the constant was
`claim_spot`, so the `specialRulesMap.get(CLAIM_SPOT)` gates never fired for it.
Offline warp sims (which only work through the special-rule claim suppliers)
therefore never claimed work blocks, and claim-gated jobs like
`farmer/harvest_wheat` stayed at `NO_SUPPLIES` for the whole warp window even
with the held tool present. Fixed by aligning the constant to the data. See also
`integration/minecraft/COMPLEX.md` for the sibling journal-NBT bug that was
masking this one.

## Max-ticks watchdog skips timed states (2026-10-17 playtest)

`JobLogic.tick` re-creates a job via `expiration.maxTicksFallbackFn()` when it has **no
work spot** and `ticksSinceStart > expiration.maxTicks()`. For most jobs the rules are
`ExpirationRules.never()`: `maxTicks = 3000` and the fallback is the **same job** — a
periodic re-creation meant to be harmless ("effectively keep doing this job forever").

It was not harmless for a leaver: while away on its timed state (e.g. hunter/sword's
`time: 2000`) the townie has no work spot, so the watchdog fired mid-hunt (live log
2026-10-17: `Reached max ticks for hunter:sword. Falling back to hunter:sword.` at
05:51:39, the mat's timer expired 05:52:13 to state 3 = product ready, and the fresh job
went to COLLECTING_SUPPLIES instead of extracting — no loot). The watchdog now also
requires `!status.isWaitingForTimers()`. A timed state whose timer is lost is not
stranded by this: `AbstractWorkStatusStore`'s stuck-state reseed (b4eb2045) resets a
block sitting in a non-fresh state with no timer.

Pinned by `JobLogicTest.tick_shouldNotHitMaxTicksFallback_WhileWaitingForTimedState`
(red on the pre-fix condition) and the control
`tick_shouldHitMaxTicksFallback_WhenIdleWithNoWorkSpot`. End-to-end (the hunt product is
extracted after a >3000-tick cycle) is not yet autotest-verified — ticket
`.scratch/playtest-2026-10-17/hunter-collecting-supplies-after-hunt.md`.

**Extract tick (r16 #3, 2026-10-24).** The timer guard opens on the tick a trip timer completes:
the status is then EXTRACTING_PRODUCT, not waiting on timers. r16's hunter hit its window on that
tick ("Reached max ticks for hunter:sword ... asking the board" in the same millisecond as
`WAITING_FOR_TIMED_STATE -> EXTRACTING_PRODUCT`), the board chose downtime, and the trip's loot and
XP waited unextracted until the next shift. While extracting, the watchdog now allows
`JobLogic.EXTRACT_GRACE_TICKS` (200) more ticks: a window, not an exemption, so a job stuck
extracting still hands off. Pinned by `JobLogicTest.tick_shouldNotHitMaxTicksFallback_OnTheExtractTick`
and `tick_maxTicksFallback_stillFires_WhenExtractingPastTheGrace`.

**Counted from the first extract tick (r22, 2026-10-26).** The grace was added to the window counted
from the job's start (`maxTicks + 200`). A trip longer than that window (r22's miner: GOING_TO_JOB
21:10:47, extract tick 21:12:55) reached its extract tick already past it, so the watchdog asked the
board in the same tick; the board's `bop-deposit` branch (level-up latch set on the previous trip)
sent the miner home with only the BOP, and it went back for the coal after (dev: "Why can't they
bring both the loot and the BOP at once?"). `JobLogic` now counts `extractingTicks` and holds the
hand-off for the first `EXTRACT_GRACE_TICKS` of extracting. Pinned by
`tick_shouldNotHitMaxTicksFallback_OnTheExtractTick_AfterATripLongerThanTheWindow` (red on the
start-counted grace).

## A deposit is a decision point for a starving townie (r16 #1, dev ruling 2026-10-24)

Only jobs flagged `CAN_INSTANTLY_SWITCH_TO_EATING` switch to dining from the hungry listener
(`TownFlagTileData`); every other townie reaches the board's `starving-diner-stage` branch only
when its job hands off. A leaver's job does not hand off at a deposit: the next tick starts the
next trip. r16: a hunter at -104% deposited raw mutton and hunted a whole second trip before the
board sent it to eat. Both drop points in `JobLogic.tick` now call `redecideIfStarving`: a
starving townie (`JLWorld.isStarving`, via `WorldDeps.isOwnerStarving` ->
`VillagerHolder.isStarving`) asks the board (`changeToNextJob`) after a successful drop, unless
its job is already a diner (`DiningStages.isDiner`; re-deciding would advance it to the next
diner stage). Pinned by `JobLogicTest.tick_starvingTownieAsksTheBoard_afterADeposit` (red with
the call removed), `tick_fedTownieCarriesOn_afterADeposit`, `tick_starvingDinerCarriesOn_afterADeposit`.

## Max-ticks fallback respects the day-fit rule (2026-10-22 playtest)

The fallback goes straight to `changeJob`, so it skipped the job board's day rule
(`ServerJobsRegistry.canFit`: a job may start only if it ends by NOON). A gatherer back
from a >3000-tick cycle hit the watchdog at day ~11180 (`Reached max ticks for
gatherer:gather. Falling back to gatherer:gather.`), re-took trip food and left at
nightfall on a 2000-tick trip it slept through (its card read "left town" all night).
Dev: "Villagers should not be starting work that won't fit in a day."

`JobLogic` now asks `JLWorld.fitsInDay(fallback)` first and hands off to the board
(`changeToNextJob`) when it is false. The real world answers with
`ServerJobsRegistry.fitsInDay`: unregistered meta-jobs (`seeking_work`, `downtime`) always
fit; otherwise `canAlwaysStart || canFit`. The meta-job case matters: `canFit` on a meta-job
hits `getWorkSupplier`'s "No work found ... Falling back to any job in the same root ID",
times an unrelated job, and the first build of this fix bounced idle townies between board
and fallback (28k log lines in 2 minutes) until meta-jobs were exempted.

## A same-job max-ticks fallback asks the board (2026-10-23, r12 #8 / r14 #2)

The default fallback (`ExpirationRules.never()`) is the job itself, and re-creating it went
straight to `changeJob`. A leaver between trips has no work spot, so a hunter hit the
watchdog every ~3000 ticks and chained `hunter:sword -> hunter:sword` without the board ever
running. The branches that live only on the board therefore never applied to it:
- `bop-deposit`: r12's hunter levelled up, latched its BOP, and its XP stayed frozen at 0/1200
  for 15+ real minutes. The miner, which did go through the board, deposited in ~5.5 min.
- `starving-diner-stage`: r14's hunter hunted on from 0% to -105% fullness, and ate only when
  the evening day-fit hand-off sent it through the board.

`JobLogic` now hands a same-job fallback to the board (`changeToNextJob`), on the same path as
a fallback that won't fit in the day, and with the same once-per-window counter reset. The
board's `work-roll` re-creates the job when nothing more urgent applies. A fallback to a
*different* job (e.g. `seeking_work -> downtime`) is a designed transition and still goes
straight to `changeJob`. Pinned by `JobLogicTest.tick_sameJobMaxTicksFallback_asksTheBoard`
(red on the old code); the control `tick_shouldHitMaxTicksFallback_WhenIdleWithNoWorkSpot` now
uses a different-job fallback.

Pinned by `JobLogicTest.tick_maxTicksFallback_handsOffToTheBoard_WhenTheFallbackWontFitInTheDay`
(red before the check). Live: no bounce and no "No work found" through an evening with 21
townies; the late-day timeout itself did not recur in that window.

**The hand-off restarts the max-ticks window (2026-10-22 r6).** When the board keeps the job
(a hunter stuck in NO_SPACE with full storage), the counter stayed past `maxTicks`, so the
branch asked the board, a full job evaluation, on every tick: 28 226 "won't fit in the day;
asking the board" lines in 7 minutes. `ticksSinceStart` now resets after the hand-off, so it
asks once per window, the cadence the old `changeJob` fallback had because a re-created job
starts its counter at 0. Pinned by
`tick_maxTicksHandOff_asksTheBoardOncePerWindow_whenTheBoardKeepsTheJob` (red: 15 asks in 20
ticks). Live: 1 line where there had been 28 226.

## Giving up on ingredients runs the extract hooks at most once (2026-10-22 playtest)

When a job gives up waiting for ingredients, `JobLogic` takes back what it inserted
(`grabbingInsertedSupplies` -> `grabbedInsertedSupplies`) and asks the board for the next job.
The grabbed branch used to call `tryExtractWithNoItem()` **every tick** until the job changed.
That runs the job's EXTRACTING_PRODUCT special rules, which for the diners are the meal
(`DinerNoTableWork` HUNGER_FILL, `DinerRawFoodWork` HUNGER_FILL_HALF + the raw-food effects).
When the board had nothing else (`Prepared for gatherer: []`), a diner that gave up got a meal
every tick for ~40 s: the "Fullness changed from 4990 to 5000" log flood, ~500 mood-effect
re-applications, all from one cooked mutton that was never eaten.

Now `tryExtractWithNoItem()` runs once, at the hand-off, and only when the cycle inserted
something (`timesInserted()` read before `clearInsertedSupplies()` wipes the record). The
grabbed branch only calls `changeToNextJob()`. Pinned by
`JobLogicTest.tick_givingUpWithNothingInserted_neverRunsTheExtractHooks` and
`tick_givingUpAfterInserting_runsTheExtractHooksOnce` (47 / 46 extracts in 50 ticks before).
Live (21 townies): 70 diner give-ups in 5 minutes with no flood; with 6 food stocked, 4 food
takes gave exactly 4 fullness rises. Ticket:
`.scratch/agent-playtest-2026-10-22/fullness-log-flood-free-meals.md`.

**A starving townie leaving a diner goes to the next diner stage (2026-10-22 r5/r6).**
The free meals had been hiding a loop. Once a town ran out of villager food, a starving
townie in `dining_no_table` gave up after 201 ticks, the grabbed branch asked the board, and
the board's starving branch started `dining_no_table` again (only leaving `dining_raw_food`
records a food attempt), every ~2.5 s, with raw meat in storage; nobody worked. The fix is in
the board, not here: `TownFlagBlockEntity.changeJobForVisitorFromBoard` picks the diner with
`DiningStages.next(currentJob, hasDiningRoom)`, which moves a townie that is still starving on
the way out of a diner one stage down (table -> no table -> raw food -> none). A townie that
ate is no longer starving, so it goes to work. A first attempt (14fab7cd) changed this branch
to jump to the job's declared no-supplies fallback; a diner that had already eaten sits in a
fresh cycle until that same 201-tick give-up, so every meal was followed by a raw one. Reverted.
Pinned by `DiningStagesTest` (3 of 5 red with the old "same diner" rule).

**A diner that ate and has no work relaxes (10-21 #17, 2026-10-22).** "It goes to work" held
by day only. At night the board found no work and returned no change, so the fed townie stayed
a diner; 500 ticks later `JobLogic`'s "gave up waiting for different work" fell back to
`dining_raw_food` and it ate a raw second meal. Dev ruling: hunger acceptable -> back to work,
or relax at night. The board's last step (`changeJobForVisitorFromBoard`, after the work pick and
the idle-rest escape) now sends a diner that is no longer starving (`DiningStages.isDiner` +
`!isStarving`) to downtime. A still-starving diner keeps the stage-down path, so the eating
fixtures' fallbacks are untouched. Pinned by autotest `eating/no_raw_meal_after_eating` (night
via a one-shot clock move after the monitor pins 1000; red: mutton -1 via dining_raw_food,
green: mutton 0, `eating/` 6/6) and `DiningStagesTest.theThreeDinersAreDiners_workIsNot`.

## Same-root fallback prefers a job unlocked with the root (2026-10-17 playtest)

`ServerJobsRegistry.getWorkSupplier` falls back to "any job in the same root" when a
JobID has no registered Work — e.g. the simple-furnace template's source id
`cook/simple_furnace_food`, which `ResourceJobLoader` expands into per-item jobs and never
registers (the onboarding cook beat and its blessed BOP name it). The fallback used to take
the FIRST same-root entry, which landed a new cook on `cook/stock_ingredients` (needs a
`kitchen_stocked` room = furnace + chest; the player had `kitchen_small`), so the cook sat
in COLLECTING_SUPPLIES with need=NONE. User ruling: "stock kitchen should not be a job that
gets unlocked initially". The pick is now `Work.preferInitiallyUnlocked`: the first
candidate with `Work.isUnlockedInitially(parent, unlocked_with_root_job)` (cook: `extract`,
`fuel`), else the first candidate. Pinned by `WorkSameRootFallbackTest`. The ERROR log line
and the raw-id broadcast (`messages.jobs.changed [cook:simple_furnace_food, …]`) remain —
ticket `.scratch/playtest-2026-10-17/cook-job-change-uses-unregistered-source-id.md`.

## Diners eat the finished meal instead of fetching more food (2026-10-17 playtest round 5)

Symptom: a hungry villager took food, ate it at the flag (state 1 consumes it), the flag spot
reached DONE (state 2) — and the villager went back to the chest for more food, stood there in
COLLECTING_SUPPLIES until the max-ticks expiry, then dropped/re-took food (the "carrot take/put
loop"). `eating/eat_direct` and `eating/dine_at_time` had failed on every full-suite run for the
same reason. Two causes in the usual-routine circuit, both fixed:

- **Terminal state is not unfinished work.** `getStatesWithUnfinishedWork` treats any *declared*
  work as unfinished (needed for cook_extract's 0.1 → 0 floor). The hand-coded diners declare
  `DONE: 0` at maxState, so the itemless branch saw `[2]` as unfinished work and answered
  GOING_TO_JOB — which the root's "not going to jobsite" input gate rejects, falling through to
  collect supplies. `DeclarativeJobs.declaresUnfinishedWork(state, maxState, declared)` now
  excludes maxState (a block there holds a finished product to extract). Both callers use it:
  `DeclarativeJobTicker` (realtime) and `TimeWarpWorldInteraction` (warp). JSON jobs never
  declare work at maxState, so they are unaffected. Test: `DeclarativeJobsTerminalStateWorkTest`
  (red-verified against the pre-fix form, 2 of 3 fail).
- **Diners prioritize extraction.** `DinerWork`, `DinerNoTableWork` and `DinerRawFoodWork` now
  list `SpecialRules.PRIORITIZE_EXTRACTION` (JSON jobs get it from `loadRulesV1/V2`). Without it the
  "work without items" root is skipped and a town with food in storage always wins the
  collect-supplies branch. No unit seam (the diner classes' `<clinit>` touches tag registries);
  verified by the `eating/` autotests.
- **An ingredient state is not itemless work (2026-10-31).** The diners also declare
  `CONSUME_FOOD: 0` work at state 1, where their food ingredient goes in. A diner pulled away
  mid-meal (work-state records are per villager, so the flag spot stays at state 1 across diner
  jobs) came back to "unfinished itemless work" at state 1: the itemless root answered
  GOING_TO_JOB, `findJobSite` skipped the state-1 spot for want of food in hand ("No job sites"),
  and the villager stood with no walk target until `dining_no_table` timed out, then the same in
  `dining_raw_food`, with 5 cooked beef in the chest. That is `hunter/sword [sleep_mid_trip]`
  (~2 in 8 runs of the hunter set) and most likely the dev's "stuck going to eat" (tickets
  `hunter-stuck-going-to-eat`, `cook-stuck-going-to-eat`, `dining-going-to-job-stall`; the 10-28
  `_qtdev nav` read `GOING_TO_JOB walkTarget=none`, as here). `declaresUnfinishedWork` takes
  `ingredientRequired` and the work-declared admission skips ingredient states; `workLeft > 0`
  still counts. Found with a `findJobSite` reason probe and the scenario's 500-tick nav sampler.
  Test: `DeclarativeJobsTerminalStateWorkTest.mealLeftAtConsumeFood_withoutFood_isNotUnfinishedWork`
  (red before: `[1]`).

Verification: `eating/` 4/4; full suite 70/73 (only the known roof_gatherer, skip_chicken_command,
farmer-parity failures).

## Special jobs never fall back to a same-root Work (2026-10-17 playtest)

`ServerJobsRegistry.getWork` asked a matching special job for its `Work` and, when the answer
was null, fell through to `getWorkSupplier` — which logs `No work found for job ID: …` and
answers with the root's first unlocked regular job. Seeking work is the one special job whose
reference is `id -> null` (it has no `Work`), so every `getWork` lookup on a seeker
(`getProficiencyId`, `getResults`, `getAvailableAtLevel`, `isParentOf`) logged that ERROR and
returned some other hunter/gatherer job's data (playtest log, dev-server-9: 3× for
`hunter:seeking_work`, 2× for `gatherer:seeking_work`). A matching special job now answers for
itself, null included; `isParentOf` is null-safe (it NPE'd on a Work-less child).

Not verified against the live trigger: no autotest reproduces the playtest's hits (village/day1's
seekers never logged it, including with a temporary stack trace on the fallback), so which caller
fired is unknown. The fallback ERROR now logs the caller's stack, so the next live hit names it —
including from the direct `getWorkSupplier` callers this change leaves alone (`canAlwaysStart`,
`getRoomForJobId`).

## "N known jobs which produce this item" counts results, not declarations (2026-10-19)

The job board's confirm hint (`AddWorkFromUIMessage` INQUIRED) already filtered to town-known jobs
(2026-10-15), but a job also counted when its declared `initial_request` matched — e.g. every
gatherer tier declares wheat seeds — regardless of what the town had found. Dev: count only jobs
where the item is in the town's knowledge store. `ServerJobsRegistry.getJobsKnownToProduce`
counts a job only through its `results` (for loot jobs that is the town's known loot for the
table, `allKnownGatherItemsFn`); `getAllJobsThatProduce` keeps the declaration shortcut for its
other callers. Not unit-pinned (registry-bound); check the hint in a client.
The item-jobs screen ("jobs that produce this item", opened from a quest icon) uses the same query:
by declaration, cook/fuel, cook/stock_fuel, cook/stock_ingredients and baker/fuel "produced"
`#questown:villager_food`, so the "8 food" quest listed only jobs that consume food (2026-10-19).

## The cook could not extract: two stacked gates (2026-10-19 playtest blocker)

Playtest: the onboarding cook sat in `cook/fuel` / COLLECTING_SUPPLIES with every furnace fuelled
and cooked food waiting; forcing `cook/extract` did nothing. Reproduced by the realtime autotest
`cook/fuel [fuelled_output_ready]` (0 cooked beef moved before; 5/5 after). Both fixes are
job-agnostic:
1. **Supplies** (`TownHasSupplies`): with no workable state, the 2026-10-14 hunter fallback demanded
   the full requirement set, so "town has supplies" stayed true and the cook collected coal for a
   furnace that could not take it (no furnace passes cook/fuel's empty-fuel-slot precondition). The
   fallback now applies only when the town has at least one job block for the job
   (`TickTownProvider` passes `townHasAnyJobBlock`). Pinned by
   `TownHasSuppliesTest.tool_does_not_count_when_the_town_has_no_job_block_at_all`.
2. **Work-only rooms** (`DeclarativeJobs.rooms`): rooms in the `dueToWorkOnly` bucket were filtered
   out ("TODO: Validate that this is actually needed"). A job whose state needs neither tool nor
   ingredient (`cook/extract`: work 0.1) gets its rooms only from that bucket, so "town has workable
   blocks" was false and its status flipped GOING_TO_JOB <-> NO_JOBSITE. This was the remaining
   gate after c9e55434 de-sticked cook/extract (unit-pinned only); restoring the stick made the
   scenario pass — the dev's hunch ("jobs require at least one tool or ingredient"). The filter is
   gone, and the dead MC-typed `rooms(maxState, roomHandle, ...)` overload that duplicated it was
   deleted (dev: "No duplicate code"). Realtime and warp share the one implementation.

Tried and dropped: gating ALWAYS_CONSIDER jobs on their slot precondition in
`TownPossibleWork.gateFacts`. It also fed the warp's once-per-warp preselected job list, which then
lacked cook/extract and baker/extract (furnace/oven empty at warp start): cook/simple_furnace_food
and baker/bread produced nothing. With fixes 1+2 the cook alternates fuel <-> extract quickly and
extracts, so the gate was unnecessary. (Superseded 2026-10-23: the gate now reads the slot, and the
warp gets its own list; see "Slot jobs score from their slot" below.)

## Slot jobs score from their slot; the warp keeps its own list (2026-10-23)

`always_consider` was a gate bypass from its introduction (9e533826: "causes the job to ignore
[the supply gate] so villagers can always start the associated job"). cook/fuel, cook/extract,
baker/fuel and baker/extract carried it because the scoring gate could not see furnace slots, so
all four scored 1.0 forever and tied the real cook jobs: selection shuffled ~7 equal candidates
and the cook's status flipped at random (the coin flip, `.scratch/cook-scoring-tie/`). Dev ruling:
remove the bypass and have the gate read the data the jobs already declare.

- The four jobs no longer carry `always_consider`. Their `block.has_item_in_slot_initially`
  (fuel `1/minecraft:air`, extract `2/<product>`) is already part of the job-block predicate
  (`ResourceJobLoader.isJobBlockV2` → `SlotPrecondition.test`), which the gate's room check runs
  through, so an idle furnace fails cook/extract and a fuelled one fails cook/fuel.
- A site that exists with only the slot unmet now is `JobFacts.slotNotReady`: score 0, room
  present, no item label. It must not fall into the "lacks job site" path, whose
  `smelterFuelBlocker` would post a coal need for any unlit furnace.
- **The warp keeps a second list** (`TownPossibleWork.warpPreselectedJobs`, served by `getForWarp`
  to `TownFlagState.createWork`): the same bands, scored with the slot test skipped
  (`DeclarativeJob.hasRoomsAtStateIgnoringSlot`; `blockAlreadyUsed=true` is the context switch
  that skips it). The warp picks once and simulates the furnace step by step, so a stage that is
  not ready at warp start must still be in its list. That is exactly what broke the 2026-10-22
  A+B attempt (warp cooked 0 beef).
- Only a **slot-gated** job (`Work.getSlotPrecondition() != null`) gets the slot-blind view or
  `slotNotReady`: the slot-blind context also skips special-rule job-block checks, so applying it
  to every job let a non-furnace job whose rule rejects its block read as "site present". And a
  furnace that is unlit **with input waiting** stays a fuel need (`smelterFuelBlocker`, checked
  before `slotNotReady`); an unlit empty furnace is idle, not blocked.
- `cook/stock_fuel`, `cook/stock_ingredients` and `organizer/fetch` keep `always_consider`.
  Their tie with a ready food job is closed by scoring the rule between the acceptance bands
  (2026-10-23; `town/COMPLEX.md` "always_consider jobs score between the bands").

Evidence: `_qtdev work_score 0 64 0 cook` on a held `cook/simple_furnace_food` (the dump now prints
`warpPreselected=`): furnace fuelled with empty output → realtime `[stock_ingredients, stock_fuel,
beef]`, warp `[..., fuel, beef, extract]`; cooked beef in the output slot → fuel and extract
back at 1.0 in realtime. Autotests `cook` 7/7 (warp simple_furnace_food 6 cooked beef), `baker` 1/1,
full sharded suite 92/94 (known reds only), full `:test` 1457/0. No unit seam: the gate is registry-bound (`DeclarativeJob`, the world).

## A wrapping-up job hands off before fetching (2026-10-19)

`JobLogic.tick`'s tail used to run `tryGetSupplies()` and then, when `wrappingUp` (the job just
finished a cycle: its spot went back to state 0), `changeToNextJob()`. The board cascade
(`TownFlagBlockEntity.changeJobForVisitorFromBoard`) first deposits carried work output
(`depositCarriedWorkOutput`) and returns without changing job, so the item just fetched for a
new cycle went straight back into the chest, every tick. A raw-food diner took and returned its
food ~300 times per meal (eating/eat_raw_food: 313 takes from a 16-beef chest, net -1), a cook
diner ~3000 mutton in six minutes of village/growth, and the hunter its stone sword the same way.
The wrap-up branch now changes job and returns before `tryGetSupplies`. Red/green:
`JobLogicTest.tick_shouldNotGetSupplies_WhileWrappingUp` (`[supplies, next]` -> `[next]`);
eat_raw_food takes 313 -> 1 at the same fullness. Probe recipe that found it: a temporary log
beside `[PROBE:supplies]` printing the container slot after `removeItem`, and one in
`depositCarriedWorkOutput` — the TOOK line alone cannot tell a loop from consumption.

## A slot-extract job requests what its slot holds (2026-10-20 playtest)

The work picker (`JobCycler.isValid`) only takes a job that satisfies a board request whenever
the board holds any, and a `uses_special_rules` job's only declared product is its
`initial_request` (`ServerJobsRegistry.canSatisfy`). `cook/extract` requested
`minecraft:cooked_cod` while its slot precondition (`has_item_in_slot_initially`) is
`2/#questown:villager_food`, so with the cook batch's cooked-mutton request on the board it was
"[Product not requested]" and never picked: the cook kept fuelling and inserting while cooked
food piled up in the furnace. Now `#questown:villager_food`, like `cook/fuel`. The data rule is
pinned for every `take_from_slot_N` job by `SlotExtractJobRequestTest` (red on cook_extract);
the live behaviour by `loot:cook_extract_food`, which now posts a cooked-mutton request (0/8 with
the old request, 5/8 after).

## A finished cycle holding output carries on, not hands off (2026-10-20 playtest)

The dev saw cooked food land in the storeroom without the cook ever carrying it. A finished
cycle (`wrappingUp`) called `changeToNextJob()` while the villager still held its output; the
board cascade's first step, `TownFlagBlockEntity.depositCarriedWorkOutput`, then moved every
carried item into the nearest chest with no walk (the 2026-09-24 plan said "walks to the nearest
chest"). Now, when `JLWorld.holdsWorkOutput()` (the status tree's `hasNonSupplyItems`, so tools
don't count) the cycle clears `wrappingUp` and carries on: the job's status keeps working while
there is work, then drops loot by walking to a chest, and the empty-handed dropping-loot branch
hands off. `depositCarriedWorkOutput` still exists for output that reaches the board another way
(the hungry path it was written for). cook_extract_food: 5/5 meals via the walked
`Jobs.tryDropLoot`, 0 teleported (was 0/5).

Two shapes tried first and dropped: waiting one tick before the handoff (the fresh status is
"keep extracting", not dropping loot, so it still teleported 5/5), and holding with `wrappingUp`
still set (counted toward the 500-tick give-up; farmer/harvest_wheat [held_tool_warp] failed its
"farmer holds the hoe" precondition 4/4).

Cost: walked output reaches the chest later, so realtime-window measurements read lower (the
farmer variants' extrapolated realtime wheat 70–110 -> 10); warp yields are unaffected
(JobLogic is realtime-only). Red: `JobLogicTest.tick_shouldNotHandOff_WhileHoldingWorkOutput`.
Dev ruling (2026-10-20, confirmed in a client): carrying output by hand is how it should work,
and the extra walking time is expected — not a production regression to tune away.

## via_other_job jobs produce their declared product (2026-10-20 playtest)

"Cooked mutton: 0 jobs produce it." The hint (`ServerJobsRegistry.jobsThatProduce`) skips
`Work.hasNoOutput()`, which is the world result generator's `isResultAlwaysEmpty()`. The loader
mapped both `uses_special_rules` (cook/fuel: a rule moves items, nothing produced) and
`via_other_job` (every simple-furnace recipe: its cooked item comes out through cook/extract) to
`ResultGenerator.alwaysEmpty()`, so every cook recipe was skipped. `ResultGenerator.forSpecialType`
now gives `via_other_job` a generator that yields nothing from its own cycle but is not "always
empty". `hasNoOutput` has no other reader. Measured in a running server: producers of cooked
mutton = [cook/mutton]; of #questown:villager_food = the six cook recipes + two soup jobs, no
fuel/stock/extract. Red: `ResultGeneratorSpecialTypeTest.viaOtherJob_producesItsDeclaredProduct`.

## Drop loot before starting a new cycle (2026-10-20 playtest, option 2)

e425b8e5 (a finished cycle holding output carries on instead of handing off) broke leavers: in
`JobStatuses.usualRoutineRoot` "use items" (holding the job's tool) came before every drop-loot
branch, so a hunter or miner holding its loot started the next trip instead, forever ("stuck
working and not returning"; the board's instant deposit used to empty its hands). New node right
after the root ("work without items", i.e. prioritised extraction): **drop loot before starting a
new cycle** when the villager holds work output and the town has space. The cook still finishes
extracting first; every job walks its output home before a new cycle.

"Work output" is `EntityInvStateProvider.holdsWorkOutput()`: an item no state of the job uses as
ingredient or tool (`DeclarativeJobTicker.holdsWorkOutput` -> `HeldWorkOutput`, from `deps.item(s)`/`deps.tools(s)`
for every state). The first cut used `hasNonSupplyItems`, which only counts ingredients of the
states that need input right now: a held tool or another state's ingredient counted as loot, so a
baker dropped the coal it had just fetched (9 unit reds: Baker/CookEquivalence, baker stock jobs,
crafter fishing rod). JobLogic's wrap-up carry-on uses the same query. ~~Known: the drop step
(`Jobs.tryDropLoot`) still empties every unlocked item, so a hunter leaves its sword in the chest
and re-fetches it, as the old board deposit did.~~ **Closed 2026-10-24 (r16 #9):** the drop takes
`HeldWorkOutput.itemsToDrop` (`DeclarativeJob.getItemsForDrop`): the work output only, so a hunter
keeps its sword and a BOP depositor its BOP (it used to drop the BOP with its trip loot, re-take it,
time out on the walk, and strand a blessed BOP in storage). With **no** output in hand it still
drops every item: the other drop branches ("hands full", "no work supplies available", "no work
possible") fire without output and would otherwise sit in DROPPING_LOOT forever. Consequence:
tools are no longer shared between trips (each hunter keeps its own sword). Pinned by
`HeldWorkOutputTest`. The BOP deposit also stopped borrowing the 200-tick dining-table timeout
(`BOPDepositorWork.MAX_TICKS` = 3000, the production limit).
Red: `JobStatusesTest.StatusShouldBe_DroppingLoot_WhenHoldingOutput_BeforeUsingItemsForANewCycle`
(item_work before). Two older tests set "holding non-supply items" incidentally (their names are
about holding supplies) and now pass false; the tree-shape test walks the new node;
`JobIntegrationTest` gatherer-axe now checks the time state per tick (the harness store accepts no
items, so a villager holding loot waits there after the cycle). Realtime
hunter (loot_on_extract_accumulate): meat walked to the chest, 0 board deposits (was 0/0);
cook_extract_food: 5 cooked beef walked, 0 board deposits. Dev chose this
over narrowing the carry-on to the cook (ticket
`.scratch/playtest-2026-10-20/leavers-never-deposit-after-carry-change.md`).

**Moved to the root (2026-10-21 playtest).** A miner woken holding coal walked back to the
mineshaft: the root, "work without items" (prioritised extraction), still outranked the drop.
The node ("drop loot before more work") now wraps the whole tree, so a villager holding work
output drops it before any work, itemless or not. The status interface cannot tell "take out
more output" from other itemless work (a cook's extract is ordinary state-0 work), so the cook
now carries each meal out before taking the next. Red:
`JobStatusesTest.StatusShouldBe_DroppingLoot_WhenHoldingOutput_EvenIfItemlessWorkIsAvailable`.

**No storage space while holding output → NO_SPACE (2026-10-21, dev ruling "b").** With the
storeroom full ("town has storage space" = `Jobs.townHasSpace`: some registered container has
an empty slot), the drop node was skipped and a hunter and a miner went back out with their
loot. A second node right under the drop ("stop when holding output and the town has no space")
returns `noSpace` whenever the villager holds work output, so it stops visibly ("needs an empty
chest in a room to deposit their items") until space frees up, then drops and carries on. Red:
`JobStatusesTest.StatusShouldBe_NoSpace_WhenHoldingOutput_AndTownHasNoSpace`.

## Collect a finished product before anything else (2026-10-21; the 2026-10-15 stall's root)

The `[STALL:collecting]` tripwire caught it live: a hunter at the storeroom chests, holding its
sword and loot, its own work record holding the welcome mat at 3 (finished hunt, no timer),
`statesNeedingInput=[0]`. The itemless-work root ("work without items") collects a finished
product only when already on site: away from it the leaf returns `goingToJobSite`, which the
root's `dStatusNotGoing` dependency rejects, and the tree falls to "get work supplies" — which,
with the villager already holding its tool, had nothing to take ("No match"), forever. (The
rooms-needing-input view reads a terminal timer-less state as fresh, hence `[0]`.)
`.scratch/playtest-2026-10-15/collecting-supplies-stall.md` hit the same wall and shipped only a
20000-tick reseed watchdog. Fix: `Job.tryCollectingFinishedProduct()` (default null;
`productionRoutine` implements it from `roomsWithCompletedProduct`: extract on site, else go
there) as a node right under the two holding-output nodes, above the itemless root. Red:
`JobStatusesTest.StatusShouldBe_GoingToJob_WhenAFinishedProductWaitsElsewhere_EvenWithSuppliesInTown`
(collecting_supplies before). A realtime fixture (hunter teleported to the supply chest, mat at 3
in its own store) was tried and dropped: that chest is inside the town-gate room, so it passed
without the fix.

## "working" status texture override (2026-10-21 playtest)

The dev asked for the cook's working status image to be the vanilla furnace front. Work states
(`state:N`, built by `ProductionStatus.fromJobBlockStatus`) and EXTRACTING_PRODUCT have no
default art (`StatusArt` maps only idle/collecting/... — the rest fall back to `error.png`), and
`status_texture_overrides` rows of type `core_state` cannot name them (`getCore` only finds
registered core statuses). New row type `{"type": "working", "new_texture": "<ns:path>"}` →
`Overrides.workingTexture`, served by `Overrides.textureFor` for every work state and extraction
(a named override still wins). Two loader gaps fixed with it: the V2 loader never applied
`status_texture_overrides`/`status_text_overrides` at all (only V1 did; every existing user was
V1), and the cook template expansion (`makeCookJobs`) dropped them for every recipe. Both apply
`withOverrides` right after `withPriority` — `withOverrides` does not copy the slot precondition,
so it must come before `withSlotPrecondition`. cook_extract / cook_fuel /
cook_simple_furnace_food use `minecraft:textures/block/furnace_front.png` (no asset copied);
cook_stock_fuel / cook_stock_ingredients (chest work) use the questown "collecting supplies" icon
(`questown:textures/menu/gatherer/get_supplies.png`, dev's call). Unit: `OverridesTest`.

**Downtime uses it too (2026-10-22 r4).** `DowntimeWork` is a Java job and overrode only
NO_JOBSITE, but downtime is spent in its nine work states and extraction, so the villagers tab
showed the `error.png` checkerboard with "Gatherer is busy with their work." Its
`overrides()` now sets the relaxing art as the working texture and the existing
`job_common.status_1.DOWNTIME` text ("is relaxing for a moment.") on every work state and
extraction. Unit: `DowntimeWorkOverridesTest`.
**The art is idle, not RELAXING (dev playtest 2026-10-28).** The 2026-10-22 fix picked
`ProductionStatus.RELAXING`'s art for the word "relaxing", but RELAXING is the end-of-day status
("has finished for the day") and its art (`relaxing.png`) is the night scene. Every downtime status
(work states, extraction, NO_JOBSITE, NO_SUPPLIES) now shows `idle.png`. Pin:
`DowntimeWorkOverridesTest.everyDowntimeStatus_showsTheIdleArt` (asserts the texture, not just "some art").

## Deposits never stack, by design (pointer, 2026-10-21)

`Jobs.tryDropLoot` puts each item in the first empty slot, and `MinecraftWorldAccess.insertIntoContainer`
calls `Compat.insertInNextOpenSlot(handler, item, 1)` (target size 1). Villagers cannot stack: a
deliberate storage cost, now in CONTEXT.md "Unstacked deposit" and commented at both sites. An agent
playtest misread it as a bug because the rule was only in `docs/project-qa.md`; do not "fix" it.

## Full storage stops a villager before it collects a finished product (2026-10-21)

`JobStatuses.usualRoutineRoot` gained a node between "stop when holding output and the town has no
space" and "collect a finished product": **a finished product waits and the town has no space →
NO_SPACE**. Collecting it would only move it into the villager's hands with nowhere to go, and
before this a villager holding nothing gave no storage signal at all: the agent playtest's miner
left its coal at the mineshaft and wandered as "going to work", and the cook said "nowhere to work"
(findings #40; the dev's "slow miner"). NO_SPACE feeds the NO_STORAGE bubble and the flag's
`StorageBlockTally` (`countStorageBlockedVillagers`), so these villagers now count too.

The node requires `Job.finishedProductNeedsStorage()`. Jobs whose product is **consumed** (diners,
resters, the BOP depositor: `WorksBehaviour.noResultDescription()` → `WorkDescription.productConsumed`
= true) answer false, so full storage never stops a villager from eating. Path:
`WorkDescription.productConsumed` → `WorksBehaviour.getJobFunc` → `DeclarativeJob.withFinishedProductNeedsStorage`
→ `DeclarativeJobTickerDependencies.finishedProductNeedsStorage` → `TickTownProvider` →
`JobStatuses.productionRoutine`'s job adapter. `ResultGenerator.isResultAlwaysEmpty` is **not** this
signal: cook/extract's generator is empty too (its meal arrives through the take-from-slot rule).

Pins: `JobStatusesTest` (no-space when a product waits; going-to-job when the product needs no
storage), `cook/fuel [storage_full]` (meal stays in the furnace: 5 of 5; red with the node disabled:
4 of 5), `eating/eat_storage_full` (a drained diner eats with every chest full; red with diner
meals treated as storable: NO_SPACE, fullness 0).

## Player-facing producer lists: own loot tables only (2026-10-22)

`WorksBehaviour.TownData.allKnownGatherItemsFn` is a loot job's results. The engine's
(`TownFlagBlockEntity.getTownData`) reads `KnowledgeStore.getAllKnownGatherResults(biomes, prefix)`,
which ignores `prefix`: every biome-loot job "produces" the seed floor plus every other job's
finds. That same lookup gates a leaver's extraction, and scoping it stalled village/growth at one
villager on 2026-10-20 (a fresh hunter never brought meat back), so the dev ruled: narrow the
count only.

- `TownFlagBlockEntity.getTownDataForDisplay` filters the engine's set to the items the job's own
  tables can drop: `jobs/gatherer/Loots.previewForPrefix` (per-prefix cache over
  `data/questown/loot_tables/<prefix>/**`, rebuilt when the server's resource manager changes)
  over the pure `jobs/gatherer/LootTableDrops.itemIds` (every `minecraft:item` entry, nested pools
  and alternatives included; `minecraft:tag` entries are not expanded).
- Used by the board's request confirm (`AddWorkFromUIMessage` INQUIRED) and the item-jobs screen
  (`TownVillagerUIs`). Everything else keeps `getTownData`.
- Pins: `LootTableDropsTest` (walk + the real tables: seeds only in the no-tool gatherer tables),
  autotest `flag/producer_count_own_tables` (display roots `[gatherer]` vs engine
  `[gatherer, hunter, miner]`; red with the display lookup pointed at the engine one).

## `experience`: declared XP per completion (dev ruling 2026-10-24)

XP for a completed job came only from `DeclarativeJob.getExperienceEarned`: work units x action
length + a tenth of the timed duration, at least 1. That pays a timed trip ~0.1 XP per tick and a
worked action ~1 XP per tick, and it pays furnace jobs nothing: every cook and baker job declares
`"work": 0.1`, which `ResourceJobLoader` reads with `getAsInt()` as 0, so each completion earned
the minimum 1 (logs: 267 `[Experience] +1 from cook` beside `+200 from hunter`), and a cook needed
~1000 meals for level 2. The dev rejected that as the status quo and chose an explicit field.

- The optional JSON `experience` is parsed on all four loader paths (v1, v2, the cook
  simple-furnace template, the armorer template) into `Work.experience`, carried through every
  `Work` copy (`withPriority`, `withNeeds`, `withOverrides`, `withSlotPrecondition`).
- The realtime grant (`VisitorMobEntity`'s completion listener) asks
  `ServerJobsRegistry.getExperienceEarned(id, formula)`: the declared value, else the formula.
- All 11 cook and baker jobs declare 200 (the dev's value: a hunter's short trip; cooks complete
  about as often as hunters in the logs).
- `JobExperienceFieldTest` pins the v1/v2 parse through the production loader and the 200 on every
  cook/baker file. The template expansions are registry-bound in a unit JVM (empty item tags).
- Warp XP: see the next section.

## Warp pays XP too (dev ruling 2026-10-24: "fix the warp XP gap")

Realtime XP comes from a job-completion listener `VisitorMobEntity` registers on its own job's
world interaction. Warp runs each job through a fresh `TimeWarpWorldInteraction`
(`WorksBehaviour.productionWarper`) that has no listener, and nothing else wrote XP, so a town
that warped earned no levels and therefore no Blocks of Progress. Now:

1. **One formula.** `JobExperience.formula` (work x action length + a tenth of the timed
   duration, at least 1; 0 under `no_experience_gained`) is what `DeclarativeJob` pays, and
   `productionWork` computes the same value for the warper from the job's `WorkStates`, then
   `ServerJobsRegistry.getExperienceEarned` applies a declared `experience`
   (`JobExperienceTest`).
2. **Record on the warp state.** `AbstractWorldInteraction.tryExtractProduct` calls a new
   `onJobCompleted` hook beside the completion listeners (default: no change). The warp override
   adds the cycle's XP to `MCTownState.recordExperience` for that townie: a mutable map shared by
   reference through the copy paths and carried by `MCAdvanceTime.finalizeState`, the same channel
   shape as the LOOT records (`TimeWarpExperienceTest`).
3. **Settle once.** `TownFlagState.warp`, after `recoverMobs`, calls `grantWarpExperience`: one
   `addExperience` per townie, logs `[warp] experience granted: {...}`, then clears the map. The
   map is never serialized, so a reload cannot grant it twice.

**At most one level per townie per warp, by design** (dev 2026-10-24: "we want to discourage
players from leaving for too long"). A warp's XP arrives as one `addExperience` call per townie,
which levels at most once (it keeps `newExp % target`) and adds nothing while the townie holds an
unspent Block of Progress. Realtime can level several times over the same span (the townie
deposits each BOP in between); the warp cannot, so a long absence yields at most one BOP per
townie. That is the BOP stall's job as the counterweight to warp (`CONTEXT.md` "Block of
Progress"). Do not loop the grant or simulate deposits during warp.

## Job blocks in walls count (r17 #19, 2026-10-25)

The dev's cook carried raw mutton to the kitchen 30 times and never inserted. The kitchen's
furnace was built into the room's east wall. Room recipe matching (RoomRecipes
`RecipeDetectionClean.getBlocksInRoom`) reads every block from corner to corner, walls included,
so the kitchen quest completed; but the job-block scans read only the interior
(`InclusiveSpaces.PositionType.INTERIOR_ONLY`), so the cook saw no work spot
(`gave up waiting ... workSpot: null, inJobSite: true, ... spotsByState: {}`, the r16 #10
give-up line, which now also prints `spotsByState`). Every job got stuck in a max-ticks loop:
JobLogic asked the board, the board re-rolled the same job.

- `JobBlockScan.CELLS` (= `WALLS_AND_INTERIOR`) is used by the three job-block scans:
  `DeclarativeJob.listAllWorkSpots` (live work spots), `TownWorkState` (special-rule state
  seeding) and `TownFlagState`'s warp room positions. The farm scan and wander targets stay
  interior-only. `JobBlockScanTest`.
- A job block in a wall line is used from inside: `InteractionSpots.find` first tries a standable
  neighbour in the room's interior (`InteractionSpotsTest.jobBlockInAWall_...`; red before: it
  picked the outdoor cell).
- Verified live on the dev's saved r17 world: the cook targeted the wall furnace, fuelled it, and
  with mutton in the storeroom produced cooked mutton (`data get block -147 63 -154 Items`).

## Hunters bring back some wool (r17 #9, dev 2026-10-25)

"Leave it mostly to the player to get wool for beds, but the hunter could bring SOME back (maybe
1 every 5 trips) to unblock a scenario where wool or steel (for shears) is scant." Every
`loot_tables/jobs/hunter_sword` table now gives `minecraft:white_wool` a fifth of its roll weight
(before: default 5/130, desert and savanna 10/85, the six other biome tables none, and a biome's
own table replaces the default). A short trip is one item from one roll (`Loots.loadFromTables`,
attempts 1), so about 1 trip in 5 brings wool; half-day and full-day trips (2 and 4 items) bring
proportionally more. The food share of each roll drops by the same fifth. Known loot (town
knowledge) only shapes the job's described outputs, not the roll. `HunterWoolDataTest`.

## Only the cook's recipe steps pay XP; eating is twice the r19 work (r22, dev 2026-10-26)

"Seems like the cook might be leveling a touch too fast": every cook step paid 200, so one meal
(`cook:fuel`, the recipe step e.g. `cook:mutton`, `cook:extract`) was ~600 XP against a 1000 / x1.2
curve (r22: level 2 -> 4 in 11 minutes). Dev ruling: only the recipe step pays. `cook_fuel`,
`cook_extract`, `cook_stock_fuel` and `cook_stock_ingredients` declare `"experience": 0` (a declared
0 replaces the formula like any value, `Work.experienceEarned`); the recipe template
`cook_simple_furnace_food` and `cook_fish` keep 200. The cook now reaches level 2 (the cook skill
quest) about 3x later. Pinned by `JobExperienceFieldTest.cookRecipeStepsAndBakerJobsEarn200_cookSupportStepsNothing`
and `declaredZero_earnsNothing_notTheFormula`.

"Villagers eat too quickly. I would update it to 2x the work.": NEED_EAT work is 10 at a table
(`DinerWork`) and 6 without one or for raw food (`DinerNoTableWork`, `DinerRawFoodWork`), from the
2026-10-19 tenth (5 / 3). Pinned by `DiningWorkDurationTest`.

## Downtime never reads "looking for supplies" (r22, 2026-10-26)

The `JobStatuses` circuit's last fallback is `noSupplies`. Downtime needs no supplies, but its
`tryChoosingItemlessWork` is null when no wander spot is found ("Could not find wander target: all
N room(s) filtered out"), so a relaxing villager fell through and the tab said "is looking for
supplies" (r22: 36x `hunter:downtime` NO_SUPPLIES in one run). `DowntimeWork.overrides()` maps
NO_SUPPLIES to the relaxing text like NO_JOBSITE. Pinned by
`DowntimeWorkOverridesTest.noSupplies_readsAsRelaxing`. Why the wander filter rejects every room is
not addressed here.

## Hunters bring back leather a quarter of the time (Outfitter #21, dev 2026-10-26)

The Outfitter's Armor batch asks for Leather x4, and at forest's 10.4% that took ~40 short trips:
Armor finished long after both Weapons batches. Every `hunter_sword` table that drops leather now
gives it at least a quarter of the roll: `default`, `forest`, `dark_forest`, `snowy` and `taiga`
were raised to 25% (weight = the rest of the table / 3); `desert`, `savanna` (48%) and
`mushroom_fields` (27%) were already above it; `jungle` has no leather. The rest of the table
shrinks in proportion, so forest's meat share drops from 69% to 58% and wool stays inside the
8-12% band `HunterWoolDataTest` pins. Pinned by `HunterLeatherDataTest`.

## Armor tiers are level-gated like tool tiers (Outfitter #11, dev 2026-10-26)

The armorer templates (`armorer_*.json`) expand per material in
`ResourceJobLoader.makeArmorerJobs`, which never read `available_at_level`, so every piece up to
diamond was open from level 2 for one BOP each. The expansion now sets
`ArmorTierLevels.forPrefix(prefix)`: leather 3, iron 8, golden 11, diamond 14, beside the tool
tiers' 3/5/8/11/14. The parent chain (`deriveArmorerParent`) is unchanged. `ArmorTierLevels` is a
registry-free class so the mapping is unit-testable (`ArmorTierLevelsTest`); the loader itself
touches `Items` and can't load in a unit JVM.

## A product job is named for its item (Outfitter #19, dev 2026-10-26)

`Jobs.getVariantNameComponent` (skill cards, chat, the skill tree, "Learn More") fell back to
`JobNames.variant`, which sentence-cases the id: "Unlock Wooden shovel". Now, when a job's icon is
the item its id names (`JobNames.product`: the icon's path equals the job id, e.g.
`crafter/wooden_shovel` -> `minecraft:wooden_shovel`), the name is that item's own name
(`Compat.getItemName`), so it reads like the tooltip and is translated by the game. A scan of the
job files at the time matched 35 jobs (the crafter's tools, armor expansions, stick, bowl, paper,
baker/bread, miner/coal, ...); leaver variants (`hunter/sword_half_day` -> iron sword icon) and
helper jobs (`cook/fuel` -> furnace) don't match and keep the fallback. The icon comes from the
loaded `Works` on the server and from the synced copy on the client
(`VillagerAdvancements.getIconId`, filled by `SyncVillagerAdvancementsMessage`), so a dedicated
client and the server's chat read the same name. That sync used to go out only when a villager
menu opened, so the held check (2026-10-26) saw chat say "Unlock Wooden Sword" while the quest card
still read "Unlock Wooden sword"; `JobFileEvents.playerJoined` now sends it on join too
(`TownVillagerUIs.syncWorkToClient`). The named-skill quest's flavor text uses the same
name. Pinned by `JobNamesTest.aProductJobIsNamedForItsIconItem` and
`aJobWhoseIconIsAnotherItemHasNoProduct`.

## Display jobs: the villager works at an armor stand or item frame (2026-10-28)

Dev: putting armor on a stand is "its own job ... the villager \"work\"[s] at the stand", and the
same for swords in item frames. `crafter/display_armor` (parent `crafter/leather_boots`) and
`crafter/display_weapons` (parent `crafter/stone_sword`) are v2 JSON jobs shaped like the stock
jobs: state 0 holds the item as a tool (fetched from storage), state 1 inserts it, and the
`dress_display` rule (`DressDisplaySpecialRule`) puts it in the display's slot that fits
(`DisplayFit.slotFor`: a stand's feet/legs/chest/head by the item's `Equipable` slot; a frame's
one slot).

A display stands in an **air** block, which every work-spot path rejected. Four changes:
- **Job JSON** `"block": {"display": "armor_stand" | "item_frame", "accepts": "<item/#tag>"}`
  (`ResourceJobLoader.isDisplayJobBlock`): the spot is a display of that kind with an empty slot
  that an accepted item the villager holds, or the town stores, fits. Its `shouldInitWS` is
  always false: no block state can answer it, so it must stay out of the block-state interest
  cache (`ServerJobsRegistry.shouldInitializeWithState`). It returns false before the entity
  lookup when the block isn't air, so job-site scans over a room's solid blocks stay cheap.
- **Work-status store** (`TownWorkStatusStore`): an air position holding a display is seeded at
  state 0, and the "block is gone" check is "air and no display".
- **`ServerJobsRegistry.isJobBlock`**: for air, asks the jobs' own predicates when a display
  stands there.
- **World seam** (`QTWorldAccess.getDisplaySlots` / `setDisplaySlot`); warp has no displays, and
  both jobs carry `exclude_from_warp`.

Selection follows `cook/fuel` (dev ruling): `initial_request` is what the job serves (armor,
`#questown:swords`), so it answers those board requests (a skill unlock posts one), and no
`always_consider`: it scores only where its work-spot predicate finds a display to fill.
A job with `initial_request: null` satisfies **every** request (`ServerJobsRegistry.canSatisfy`),
so a display job must name one.

## Work-spot feet are never lifted out of a doorway (dev playtest 2026-10-29)

"3x3 room (walls included) the only valid interaction spot is the door. But the villager chooses
to stand on the roof instead." `InteractionSpots.find` returns the door cell for a 1x1-interior
room, and `Util.workWithSurfaceInteractionPos` then lifted any solid feet cell one block. A closed
door counts as solid, and the lift is re-applied to its own output each pass, so the live cook's
spot went 83,65,3 (door top) -> 83,66,3 (wall) -> 83,67,3 (roof), 27/27/3 log lines, never the
doorway floor. `WalkTargets.surfaceFeet` now leaves a door cell alone (the same rule as
`VillagerPathNavigation`'s door stop); other solid cells still lift one block.
`WalkTargetsSurfaceFeetTest`. See also `mobs/visitor/COMPLEX.md` "A door target is lifted to the
roof".

## A Block of Progress never goes into a chest (dev 2026-10-30)

Dev, on r23 #7 (a depositor carried a stored BOP to the flag and kept its own): "Storage is fine.
The fact that blocks are ending up IN STORAGE is the real suspicious thing. BOPs should ALWAYS be
deposited on the flag." The path: `HeldWorkOutput.itemsToDrop` treats a BOP as output for every
job but the depositor, and with no output in hand falls back to every item, so the loot drop
stored it. `Item.isBlockOfProgress` (`MCTownItem`: `instanceof BlockOfProgressItem`) and
`HeldItem.staysWithVillager` (locked or a BOP) now gate every villager-to-chest path that skipped
locked items: `Jobs.tryDropLoot`, `ProductionJournal.hasAnyLootToDrop`,
`DefaultInventoryStateProvider.hasAnyDroppableLoot`, `ProductionTimeWarper.dropIntoContainers` and
the warp's drop simulation. The flag side is `town/entity/COMPLEX.md` "Earn → latch → assign".
Pinned by `ProductionTimeWarperTest.dropIntoContainers_ShouldLeaveABlockOfProgressWithTheVillager`
and the `flag/bop_carried_with_loot` autotest (red before: flag 0, chest 1).

`Work.lootTableDefault` (2026-10-30): the `biome_loot` result's `default` table path, chained by
`ResourceJobLoader` and copied by every `Work.with*`; null for other
results. Only the skill card reads it (`town/COMPLEX.md` "Skill card products").

## Eating at the flag takes 12 work (dev playtest 2026-10-30)

Dev: "Eat at flag is about 2x too fast". `DinerNoTableWork` and `DinerRawFoodWork`, the two
diners whose job site is the town flag, take 12 work at NEED_EAT (was 6; 25 -> 3 -> 6 -> 12 in the
inline comments). The table diner (`DinerWork`) stays at 10, so a dining room is now the quicker
meal. Pinned by `DiningWorkDurationTest`. `eating/` autotests: 7/8, and the failing
`dine_at_time` also fails with this change reverted (the villager takes the bread as gather trip
food and never dines; it passed at 922d118c and nothing behavioural has landed since), so it's not
caused by this.

## Crafters sound like an anvil (dev playtest 2026-10-30)

"Crafter should make anvil sounds when they work." Every `crafter/*` job JSON with a work sound (34
of 36) now plays `minecraft:block.anvil.use`. Most were `item.axe.scrape`; a few were wood/metal
hits or a sweep. The chance and duration fields are unchanged. `JobSoundIdsDataTest`. Not heard
in game.

## Display jobs never destroy items; corner frames (dev playtest 2026-10-30)

Live: "Item lost: no free display slot for 1 minecraft:stone_sword @ (-18,77,28)" every ~25 s. The
dev's Grand Smithy had item frames on two walls of each corner, so two frames shared one block
position. `DisplaySlots.at` returned whichever frame the entity list gave first, and that order
isn't stable: the display job's spot check (`ResourceJobLoader.isDisplayJobBlock`) could see the
empty frame while `DressDisplaySpecialRule` inserted into the full one, which deleted the item.
- `DisplaySlots.at` -> `preferFree`: the first display at the position with an empty slot,
  else the first one, so the check and the insert agree.
- `DressDisplaySpecialRule`: an item with no free slot is dropped there
  (`QTWorldAccess.dropItem`; a no-op in warp, where display jobs are excluded), never deleted.
Autotests: `crafter/display_weapons [corner_frames]` (two frames on one block, one full: red with
the old lookup, holding=1; green, holding=2, none dropped) and `[full_frame]` (three swords, one
frame: none lost; the frame counts as town storage). `TestBlueprint.withRealtimeTicks` added.

## Display jobs fill the most-equipped display first (dev playtest 2026-10-30)

"Display_Armor job should prefer adding pieces to the most well-equipped stand." `DeclarativeJobs
.findJobSite` gains a `preference` overload. It collects the job blocks that pass `isJobBlock`
across the shuffled rooms, scores each once (`preference`), and tries the highest first (a stable
sort, so ties keep the shuffle). `DeclarativeJob` passes the job's rules' `workSpotPreference`
(`WorkSpotPreferenceHook.score`); `dress_display` answers with the number of non-empty slots on the
display at that block, and a job without a preferring rule scores every block 0. Autotest `crafter/display_armor [fullest_stand]` (an empty stand and one wearing boots;
the chestplate must go on the dressed one): with the preference off, 1 of 2 runs failed (the pick
was random); with it, green. The display fixture now clears earlier scenarios' displays and item
entities first: in a shared server they made `fullest_stand` (a second dressed stand) and
`corner_frames` (old drops) fail. `crafter/display` 5/5.

**That steered only the walk (fixed later that night).** The night's full suite failed
`fullest_stand`, and 4 repeats failed 2: `findJobSite` picks the walk target, but on arrival
`AbstractWorldInteraction.tryWorking(extra, Preferred)` tries the work spots in shuffled order
(the preferred value is the last spot worked, null on a first visit), and two stands two blocks
apart are both in reach. The 5/5 above was luck. Now the shuffle goes through an `orderSpots` hook,
which both lanes stable-sort by the same rule preference (`WorkSpotPreferenceHook.sort`; the warp
reads its own world view). Job-specific choices live in rules, never in the world-interaction
classes; a job with no preferring rule keeps the shuffle. `fullest_stand` 7/7 (one more run died on flag init, not the scenario).

## Diamonds only on deep miner trips (dev ruling 2026-10-30)

"Two diamonds already. Too easy." -> "Deep trips only". The diamond (weight 1) is gone from
`loot_tables/jobs/miner/default.json`; `jobs/miner/deep.json` is the old table, diamond included,
and only `miner/coal_full_day` uses it (`result.default`). The short and half-day trips can no
longer find diamonds.

## Hunters bring more meat; longer trips stay worth it (dev ruling 2026-10-30)

"Food continues to be a bit of a bottleneck. Maybe we should make hunters bring meat more often?"
-> more meat per trip, "but I want to make sure the half-day and full-day jobs are comparatively
still beneficial". Every meat entry (mutton, porkchop, beef, chicken, rabbit) in the
`jobs/hunter_sword` tables now has `set_count` 2. A trip is `attempts` single rolls, so per 1000
ticks the trips were short 0.5, half-day 1.25 and full-day 1.0 items: the full day was worse than
the half day. It now has 8 attempts (1.33 per 1000 ticks). `OneDayYieldCaps.HUNTER` is 32 (two
full-day trips x 8 x 2), and `OneDayYieldCapsTest` derives the per-roll factor from the loot
tables.

## The work roll prefers the highest-level job (dev ruling 2026-10-30)

"Crafter should prefer building the highest level thing", for every villager. `JobCycler.nextValid`
takes a `level` key after `tripLength`: among valid jobs with the same trip length (all in-town
jobs are 0), the one with the highest `ServerJobsRegistry.getAvailableAtLevel` wins, and the
remaining ties keep the rotation. A longer trip still beats a higher level. `JobCyclerTest`
(`amongInTownJobs_theHighestLevelWins_everyTime`, `aLongerTrip_beatsAHigherLevel`).

## The work-day window lives in Signals

`ServerJobsRegistry.canFit` looks up the job's duration and asks `Signals.fitsInWorkday(start,
duration)`: work fits when it ends in the same morning or noon. The window is pure, so
`SignalsTest` tests `fitsInWorkday` itself instead of a restated copy, and the disabled
`ServerJobsRegistryCanFitTest` placeholder is gone. The declared-producer lookup is
`rootsThatCanMake` (was `staticProducerRootsForItem`/`staticProducerRootsFor`); its two
tag-membership cases were disabled (tag contents need a loaded data pack) and are removed.

