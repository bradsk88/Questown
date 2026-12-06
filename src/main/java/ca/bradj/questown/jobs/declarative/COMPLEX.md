# Declarative jobs

## An insert that its rule can't place (2026-12-05)

An insert step takes the ingredient from the villager first and runs the step's post-insert rules
after. A rule that can't place the item (`insert_into_slot_N` with no container, or a taken slot)
refuses the insert instead of dropping it on the floor or losing it.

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
