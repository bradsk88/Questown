# Declarative jobs

## Loot guarantees — first-delivery prepends

The mod gives certain one-time items to the player **through the first delivery** of a
job, not a recipe. The pattern is:

1. A **once-only bit** on the town flag BE (`TownFlagBlockEntity`), persisted in
   `TownFlagTileData` NBT, scoped to the town (not the run), survives chunk unload
   and reload.
2. A **special rule** the job lists in its JSON (`first_hunter_raw_food`), whose
   `afterGenerateResults` prepends one item to the job's result set while the guard holds.
3. **`PostGenerateResultsHook.run`**, called at **both** result paths
   (`RealtimeWorldInteraction.getResults`, which resolves the flag off the town,
   and `TimeWarpWorldInteraction.getResults`, which looks it up at the flag pos via
   `flagBlockEntityAt`), runs the job's rules in order, so the drop arrives whether or
   not the player is present in a warp window.
4. A **flip** when the item reaches the quest: `LootDeliveries` calls the rule's
   registered listener (`FirstHunterRawFoodRule.beforeLootDelivered`).

The chicken-arc instance (the original) is documented in ADR 0014
(`docs/adr/0014-worldly-seeds-from-the-gatherer.md`). The hunter instance is
documented below.

### Guarantees table

The helper chicken's Worldly Seeds guarantee is out of this line with the chicken (its implementation: #409–#412).

| guarantee | bit (on `TownFlagBlockEntity`) | prepended item | guard (when to prepend) | flip (when the bit sets) |
|---|---|---|---|---|
| `FirstHunterRawFoodRule` (`first_hunter_raw_food`) | `firstHunterLootGuaranteeFired` | `minecraft:mutton` | bit unset + the job lists the rule + raw-food LOOT quest ACTIVE | `LootDeliveries` listener: a raw-food item delivered to the open quest |

### Guarantees flow (shared shape)

```mermaid
flowchart TD
    RT["RealtimeWorldInteraction.getResults\n(resolveFlagFromTown)"] --> Shared
    WP["TimeWarpWorldInteraction.getResults\n(flagBlockEntityAt at the flag pos)"] --> Shared
    Shared["PostGenerateResultsHook.run\n(the job's rules in order, lane-shared)"] --> Guard{"FirstHunterRawFoodRule:\nbit unset + quest open?"}
    Guard -- yes --> Prepend["afterGenerateResults prepends\n(one item, the once-only guarantee)"]
    Guard -- no --> Base["job's normal result set"]
    Prepend --> Return["the townie extracts the item (loot / work path)"]
    Return --> Settle["LootDeliveries listener\n(item reaches the raw-food quest)"]
    Settle --> Flip["set the once-only bit on the flag BE\n(persisted in TownFlagTileData)"]
    Flip -.next extract.-> Guard2{"shouldPrepend?"}
    Guard2 -- bit now unset -> false --> Base2["normal result set, no prepend"]
```

### The hunter guarantee (2026-07)

`FirstHunterRawFoodRule` closes the raw-food LOOT quest (`villager_simple_furnace_food_raw`)
on the first hunter delivery. This is the **unblock** for the
onboarding cook (`PHASE_JOB_CHANGE_FOOD`) — the cook quest is gated on that LOOT
closing, and in ~78% of fresh seeds (see `.scratch/cook-soft-lock/DIAGNOSIS.md` +
`run/samples/SUMMARY.md`) the `hunter/sword` job never starts (the `canFitInDay`
probe is timing-sensitive, no `ALWAYS_CONSIDER` global rule). The prepend
guarantees the first mutton reaches the LOOT quest regardless of whether the
townie actually runs the 2000-tick `sword` — the once-only bit caps the effect to
one mutton per town.

The guard (`FirstHunterRawFoodRule.shouldPrepend`) reads:
- `!flag.isFirstHunterLootGuaranteeFired()` (the once-only bit).
- `rawFoodLootQuestActive(flag)` — there is an open `LOOT`-type quest whose
  wanted id is the raw-food tag.
- Which jobs prepend is data since #443: only the three hunter sword jobs list the rule.
  Upkeep jobs (the diners, downtime, resting) never list it, so a starving hunter eating
  player-stocked raw beef can't close the raw-food quest on the meal (agent playtest r10 #7,
  2026-10-23, which the old root-id guard handled with `MetaJobs.isMeta`).

The flip (`beforeLootDelivered`, registered with `LootDeliveries` by `QuestownSpecialRules`) reads:
- the bit is unset and the raw-food LOOT quest is still open;
- the delivered item is in `#questown:villager_simple_furnace_food_raw`. Any raw food reaching
  the open quest uses up the guarantee, whoever brought it.

**Caveat:** the guarantee is a *symptom-level* fix that removes the
`canFitInDay` flakiness from the raw-food chain. A deeper fix would address the
`hunter/sword` job's lack of `ALWAYS_CONSIDER` in the global rules so it can
start on a partial day (the `canAlwaysStart` predicate would then be true
and the hunt would not depend on the day-boundary alignment). See
`.scratch/cook-soft-lock/DIAGNOSIS.md` for the full diagnosis.

## Dev-only stall instrumentation: [completed-product-view] log (playtest 2026-10-15)

The COLLECTING_SUPPLIES stall's root cause is a desync between the gate
dump (which sees a terminal mat, `mat=3`) and the leaver's extraction view
(`computeRoomsWithCompletedProduct` -> empty -> "get work supplies"). To
pin the exact disagreement on the next fresh playtest,
`computeRoomsWithCompletedProduct` now logs **only on the disagreement
signature**: the view is empty while at least one contained job block IS
in the terminal state (`maxState`). The line
(`QT.JOB_LOGGER`, tag `[completed-product-view]`) dumps `maxState`,
`location`, and per room match each job block's `work.getJobBlockState`
(read through the SAME per-owner handle the circuit uses, so a null or
non-terminal read is itself the evidence). A view that is empty because no
block is terminal yet is legitimate and stays quiet; on-dump it is
throttled to one line per 5 s per ticker instance (`System.currentTimeMillis`,
no in-game time - this is wall-clock diagnostics). The method otherwise
returns exactly what `DeclarativeJobs.roomsWithState` returns.

## Next-state timer starts on the completing work write (2026-10-17)

`AbstractWorkWI.applyWork` computes the next state's time (`getTimeForStep(curState + 1)`) on
every work write and used to pass it to `setJobBlockStateWithTimer` whether or not the write
finished the step. A **partial** write (work left after the decrement, state unchanged) therefore
started the next state's countdown while the block was still in the work state, and the
completing write a few ticks later re-set it — the `Clobbered time on block at (1,64,0) from 1990
to 2000` ERROR in village/day1 (hunter:sword: state 1 `work: 1`, state 2 `time:
2000`). Captured stack: `VisitorMobEntity.villagerTick` → `JobLogic.doTryWorking` →
`AbstractWorkWI.tryWork` → `applyWork`, prev `State{1, workLeft=0.3}` → new `State{2}`.

Now only the write that advances the block (`actionCompleted`) starts the timer; partial writes
use `setJobBlockState`, which leaves timers alone. Shared by the realtime and warp
interactions. Pinned by `AbstractWorkWITest.tryWork_partialWork_doesNotStartTheNextStatesTimer` /
`tryWork_completedWork_startsTheNextStatesTimerOnce` (red-verified: both failed on the old form
with `[1@2000]` / `[1@2000, 2@2000]`).

## Eating takes a tenth of the old work (2026-10-19)

Dev ruling ("Should take more like 1/10th the time"): the NEED_EAT work requirement is 5 at a
table (`DinerWork`, was 50) and 3 without one (`DinerNoTableWork`, `DinerRawFoodWork`, were 25).
Pinned by `DiningWorkDurationTest`; eating autotests 4/4. The 100 s "eating" waits also seen in
that playtest were a separate GOING_TO_JOB stall (ticket dining-going-to-job-stall.md).

## [STALL:collecting] tripwire (2026-10-21)

`CollectingStallTrace` (called from `DeclarativeJob.tryGetSuppliesForDeps`): once a villager has
been COLLECTING_SUPPLIES for 1200 ticks without a take (`lastSupplyTick` unchanged — a nullable
Long, compare with `Objects.equals`), log one `[STALL:collecting] job=.. villager=..` line, then
every 6000 ticks while stuck: status, held items, the supply target's contents, the states the
town says need input, and every non-zero spot in the villager's own and the town work-status
store with its timer and whether this villager can claim it. Added to catch the after-sleep
hunter stall (`.scratch/playtest-2026-10-21/hunters-stuck-collecting-after-sleep.md`), which no
autotest reproduces. Silent across the full suite (81/82, 0 reports).

Extended 2026-10-24 (growth stall: a hunter stood ~5 blocks outside the storeroom while its
swords sat inside; ticket `.scratch/autotest-suite/growth-hunter-never-fetches-sword.md`): the
line also prints `pos` (the villager's block), `walkTarget` (what `navTargetForContainer`
gives for the supply chest), `dist`, `chestRoom` (the container's room: door and spaces),
and from the live entity `brainWalkTarget`, `navDone`, `pathEnd` and `pathReaches`. Checked
live by dropping the first-report threshold to 20 for one `hunter/sword` run (5/5): e.g.
`pos=3, 64, 2 walkTarget=6, 64, 0 dist=3.6 chestRoom=Room{doorPos=...} brainWalkTarget=6, 64, 0
navDone=false pathEnd=6, 64, 0 pathReaches=true`. A mismatch between `walkTarget`,
`brainWalkTarget` and `pathEnd`, or `pathReaches=false`, is what to read next time.

Each report is followed by a `[STALL:collecting:trail]` line: the entity's exact position on every
stuck tick, the last 1200 (`PositionTrail`), as runs that did not move, e.g.
`from tick 100: +0..+37 (0.50,64.00,0.50); +38 (0.62,64.00,0.61)`. Added for
`cook_extract_food` (2026-11-09), where a hungry cook in `dining_raw_food` stood at 3, 64, 3
outside the kitchen for 1200 ticks with `pathReaches=true navDone=false`: the trail shows whether
it never moved, walked there and stopped, or jittered against a block.

The trails showed the third: villagers paced and jumped along the kitchen's west wall (x=3,
z=-1..2) for the whole window, aiming at a chest spot inside while the door is on the south side.
So the report also prints `moveTo` (where the move control is steering) and `pathNodes` (every
node as `x,y,z:TYPE`, the next one marked `*`): a path through the wall, or a `moveTo` that is
not the `*` node, is what to read.


## A job sound that isn't registered is skipped, not played (2026-10-26)

`RealtimeWorldInteraction.playSound` resolves the job JSON's `sound.id` with `Loader.soundFromId`,
which answers null for an id with no registered `SoundEvent`. The null went on to
`ServerLevel.playSound` and crashed the server ("Ticking entity", NPE on `SoundEvent.getRange`)
the first time a villager worked the job: all three `paths/outfitter` runs died the moment the
crafter forged a wooden sword (`minecraft:item.sword.hit`, never a vanilla sound). Now a missing
sound is skipped with one warning per id. The data is fixed too: the five sword jobs use
`entity.player.attack.sweep`, `arborist/plant_tree` uses `block.grass.place` (was
`item.shovel.place`). `JobSoundIdsDataTest` checks every job JSON's sound against the sound
registry.

## Full-day trips prefer requested items; half-day trips bring up to 5 (Outfitter #25, dev 2026-10-26)

Ruling: a longer leaver trip must yield more, net of its one-food ration, within the 6-slot
inventory. Half-day tiers went to `attempts: 5` (hunter 2, axe/rod 3, gather/miner 4; the Java
shovel half-day's config moved to `GathererHalfDayLootAmountV2`, default 5, so existing configs take
it). Full-day tiers have `attempts: 6` (the hunter's was 4) and the `prefer_requested_loot` rule on
their `EXTRACTING_PRODUCT` stage (the Java shovel full-day adds it in code).

The `prefer_requested_loot` rule (`PreferRequestedLootRule.afterGenerateResults`) runs inside
`getResults` in both lanes (`RealtimeWorldInteraction`, `TimeWarpWorldInteraction`) through
`PostGenerateResultsHook.run`, in the order the job lists its rules.
For a flagged job with anything on the board it calls the result generator a second time (the
same table and biome) and passes both rolls to `RequestedLootPreference.prefer`: the second roll's
requested items (matched by `WorkRequest.asIngredient()`) fill empty slots up to 6, then replace a
random non-requested item; its other items are dropped. A town with an empty board, or any other
job, keeps the first roll unchanged. "12 rolls" is 6 + 6: every leaver attempt brings back
exactly one item (next section). Pinned by `RequestedLootPreferenceTest` (pure);
the job-data and lane wiring are covered by held runs, not a unit JVM (the lanes need a loaded
flag and loot tables).

## A leaver attempt always brings back an item (dev, 2026-10-26)

Ruling: "Leaver work should ALWAYS bring back an item per attempt." `Loots.getFromLootTables`'s
leaver overloads passed `min = max / 2`, so `loadFromTables` picked a random count from half of
`attempts` to all of it (a 2-attempt hunter brought 1 or 2); since 2023 (`dcf7be84`, no recorded
reason). They now pass `min = max`. `loadFromTables` counts through `jobs/gatherer/LootRolls.roll`, which
skips empty rolls, so an empty table entry can't eat an attempt; it still gives up after
`Config.BASE_MAX_LOOP` rolls. Pinned by `LootRollsTest`. The
old `subList(0, min(size, max))` was sized before filtering empties and could overrun; it is a
`limit(max)` after the filter now. The fisher's `loot` result (`fisher_fish.json`, in town) still
calls `loadFromTables(level, loot, 1, maxResults)` and keeps its 1..2 range: it isn't a leaver.

## A BOP deposit after dusk (2026-10-29, pointers)

Two gates kept a villager who leveled up at night from depositing (dev playtest 2026-10-28):
`WorkSeekerJob` only sent a latched seeker to the board in the morning/noon branch, and
`DeclarativeJob.listAllWorkSpots` read downtime's leftover flag record (6 or 8) raw, so the
depositor found no state-0 spot. Both are fixed; the write-ups are `town/entity/COMPLEX.md`
"At any hour" and `jobs/COMPLEX.md` "Foreign work-state records read as fresh".

## An insert that its rule can't place (2026-12-05)

An insert step takes the ingredient from the villager first and runs the
step's post-insert rules after. A rule that can't place the item
(`insert_into_slot_N` with no container, or a taken slot;
`add_item_to_container` with no free slot, or
`dress_display` when the display cannot take the item) refuses the insert instead of
dropping it on the floor or losing it.

```mermaid
flowchart TD
    A[AbstractWorldInteraction: insert step] -->|item leaves villager, step counts it| B[postInsertHook]
    B --> C[AfterInsertItemEvent to the step's rules]
    C --> D{InsertIntoSlotSpecialRule: slot empty?}
    D -->|yes| E[item in the slot, step continues]
    D -->|no| F[event.refuseInsert]
```

```mermaid
flowchart TD
    F[refuseInsert] --> R{realtime or warp?}
    R -->|realtime| G[RealtimeWorldInteraction.refuseInsert: job block back to state 0, WorkToUndo record removed, item back to the journal or dropped]
    R -->|warp| H[TimeWarpWorldInteraction.refusedInsert: item back, recovery record removed, job block back to state 0]
    H -->|villager has no room| I[insert stands; NO_SUPPLIES recovery keeps the item]
```

- The job block goes back to state 0, not to the state before the insert. Once a block is past
  state 0 its `has_item_in_slot_initially` check is skipped (`jobBlockAlreadyUsed`), so going back
  only one step left the cook retrying a taken fuel slot every 50 ticks forever.
- Both sides remove the item from the insert record (`WorkToUndo` in realtime, `insertedItems` in
  warp). A record left behind is handed back again when the villager grabs inserted supplies, so
  the item is doubled.
- A taken slot logs a warning; a missing container (normal in warp, whose work spots have no
  containers) logs at debug.
- Autotest `cook/fuel [fuel_slot_taken]` covers the realtime case in game.
- `add_item_to_container` also narrows the job-block check: a container
  with no free slot (full, or a block with no item storage such as an
  ender chest, which `#forge:chests` holds) is not a job block, so the
  stock jobs don't walk back to it after a refused insert.

## Downtime: sit on a seating marker (2026-12-23)

Downtime's `recreation` rule (`RecreationWorkSpot`) picks, each time the
last pick ends, between sitting on a free seating marker in a room
(weight 3) and the town's ordinary wander (weight 2). The seat is a claim
in the villager's data (`SeatClaim`), so two villagers don't pick the same
one.
A marker a player hid with the Settings tab's "Seating markers: Hidden"
(client side: `ClientConfig`, read in `SeatingMarkerBlock.getRenderShape`)
is still a seat: `RecreationSiteScanner.seatAt` reads only the block and
its facing.

```mermaid
flowchart TD
    A[beforeTick, no pick] --> B{RecreationChooser: free marker, sit roll?}
    B -->|no| W[RandomShortLivedWorkSpot wander; choose again in 100 ticks]
    B -->|yes| C[target = the marker, seat claimed]
    C --> D{close to target?}
    D -->|no, under 1200 ticks| C
    D -->|no, 1200 ticks| X[claim cleared, choose again]
    D -->|yes| E[requestPose SeatedPose: VisitorSeating.sitOn]
    E --> F{300 ticks up, marker gone, or job no longer downtime?}
    F -->|yes| G[standUp: back to where it sat down from, claim cleared]
```

- Ported from 1.19.2, which has no sitting `Pose`: the villager stays
  `STANDING`, a synced `seated` flag makes `VisitorModel` draw vanilla's
  riding pose, and `VisitorSeating.sitOn` pins the entity with `noPhysics`
  at the marker's top face, facing its `FACING`.
- A seat is not saved: `addAdditionalSaveData` writes a sitter's position
  as its standing spot, so a reload never leaves a villager inside its
  seat.
- `VisitorMobEntity` gets a sitter up whenever its pose request is gone,
  since a downtime spell can end without the rule's own stand-up (a meal,
  a job change, a max-ticks switch).

## A job block's progress belongs to its job (2027-01-01)

Jobs can share a job block (every blacksmith recipe uses the
`blacksmiths_table`), and a block's progress is a state number, an
ingredient count and the work left. Two jobs whose steps line up (wooden
shovel and wooden sword: a stick, then planks, then work) could finish
each other's work, and the shovel job made a shovel from the sword's
materials. Progress now names the job that made it (`State.job`), and
other jobs leave the block alone until it is fresh again.

```mermaid
flowchart TD
    A[job writes through JobScopedWorkStatuses] --> B{state fresh?}
    B -->|no| C[state names this job]
    B -->|yes| D[state names no job]
    C --> E[another job looks at the block]
    E --> F[isJobBlock / canClaim: false]
    F --> G[that job picks another block or waits]
    C --> H[job extracts: block fresh, names no job]
```

- A state that names no job (a fresh block, or a seeded state such as
  `State.seededOrFresh` makes) is open to every job.
- Work states are not saved with the town, so a reload starts every
  block fresh.
- A block whose job nobody holds any more is freed by the stuck reset
  (`AbstractWorkStatusStore.reseedStuckBlocks`, 20,000 ticks, materials
  lost), but a finished product is never reset: it waits for its job.

## Hunger at the end of a work cycle

A villager eats when a work cycle that used up food finishes: the diners'
meal and a trip's packed `#questown:villager_food`. The rule is
`eat_consumed_food` on EXTRACTING_PRODUCT, run by the `afterCycleCompleted`
hook (`CycleCompletedHook`, once per cycle from
`AbstractWorldInteraction.tryExtractProduct`). It is not an `afterExtract`
rule because `PostExtractHook` runs once per extracted unit: the old
`hunger_fill_half` on a half-day trip fired per loot item, so a hunter with
two items came back full. Each item the cycle inserted (realtime:
`WorkToUndo.itemsInserted`) is eaten by `FoodValues.fillOf`: the
`#questown:villager_half_meals` tag (villager snack +
`#questown:villager_raw_food`) fills half, any other villager food fills
fully. In a warp nothing is eaten, as warp extraction feeds no one.

```mermaid
flowchart LR
    Load["cook/snack inserts raw meat<br/>insert_into_slot_0 + mark_snack_batch"] --> Owed["furnace owes 1 villager_snacks<br/>(BlockEntity persistent data)"]
    Owed --> Smelt["vanilla smelting: cooked meat in slot 2"]
    Smelt --> Take["cook/extract take_from_slot_2<br/>spends 1 owed load"]
    Take --> Give["3 villager_snack, one tryGiveItem each"]
    Give --> Eat["diner or packing trip<br/>eat_consumed_food: snack +0.5"]
```

- After a refusal, `PostInsertHook` skips the remaining rules so that an
  unsuccessful insert cannot turn another meal into snacks.
- The furnace tracks the number of snack batches. Vanilla smelting drops
  item data, and two loads of the same meat stack in slot 2, so each
  extraction spends one load.
- `WarpWorldAccess` copies the owed counts with the container snapshot and
  writes them back.
- `WorkToUndoSerializer` saves inserted items on the villager and in
  `TownState.VillagerData`. When a town hides and restores a villager,
  the town copy restores the meal along with the journal. A new job
  starts its own record on the first insert.
- `first_hunter_raw_food` adds mutton when the Hunter generates results.
  The meal rule runs once when the trip finishes.
- A warp leaves the meat in the furnace if the villager cannot carry the
  whole batch. Before a new load, the furnace limits earlier pending
  batches to the amount of output still present.
