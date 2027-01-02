# Declarative jobs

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

- 1.19.2 has no sitting `Pose`: the villager stays `STANDING`, a synced
  `seated` flag makes `VisitorModel` draw vanilla's riding pose, and the
  entity is pinned with `noPhysics` at the marker's top face, facing its
  `FACING`.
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
