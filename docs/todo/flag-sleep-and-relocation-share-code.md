# Flag sleep and flag relocation should share code

Dev, 2026-12-12: flag sleep (the town stops ticking when no player is near) and flag relocation
should *probably* use a lot of the same code. Parked while the 1.20 parity work is merged into 1.19.

Both are "the town wasn't simulating its villagers for a while; bring them back from saved data".
Today each does that its own way.

## How each brings villagers back today (1.19, after #467)

| | Sleep: no player near, then one returns | Relocation |
|---|---|---|
| While away | `TownFlagTicker` (~line 219-242) stops the flag's tick when no player is within `TOWN_TICK_RADIUS` | `TownRelocation.hydrateFrom` copies the town tag to the new flag |
| Catch-up | the next tick is an absence: `TownFlagState.warp` simulates the time from the saved town state (`advanceTime`) | the new flag's first tick is also an absence (warp only if more than 10 ticks of daytime passed) |
| Bodies | `recoverMobs`: discard every live body, respawn all from the town state at their warped positions | `adoptTownState` copies never-absorbed villagers into journals; `respawnRosterTask` respawns every roster villager at the gate from its journal (a blank gatherer if none) |

Counting the shutdown wake (`respawnAbsorbedAndActivate`, journals only) and #467's
`bringLateVillagersHome` (town state, unloaded villagers only), four paths now rebuild villager
bodies from saved data, from two stores (town state, journals), with different rules for who comes
back and where.

## What the split has cost

- #466: absorbed villagers had to be removed from the town state, or the wake's warp brought back
  their pre-shutdown record.
- #467: relocation spawned each never-absorbed villager twice (bring-home from the town state, then the
  roster respawn from its adopted journal) until bring-home learned to skip villagers with a journal.

## A possible shape (not checked)

Relocation as "the town slept, then wakes at a new spot": copy the tag, then run the same absence
catch-up as sleep, with `recoverMobs` placing villagers at the new gate. That would drop the roster
respawn and the adopted journals from relocation.

## Related

- The "flag owns the villager, the entity is its body" model (branch `townie-puppet`, ADR-0016 there).
  With villager data on the flag, sleep, relocation and shutdown would all be "move or respawn bodies
  for data the flag already holds".
