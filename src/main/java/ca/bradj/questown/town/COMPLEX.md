# Flag wake — what a flag tick does about time that passed

Every flag tick compares the current day time with a reference tick kept in the
flag's NBT. `FlagWake.onTick` decides what the gap means; `TownFlagState.tick`
acts on the answer before its throttled container scan. The catch-up warp itself
(`TownFlagState.warp` → `advanceTime`) is out of scope here.

## Happy path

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

## After a load: the absence waits for the rooms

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

## Time jump while the town is awake

```mermaid
flowchart LR
    Jump["player sleeps / /time set"] --> T["tick: > 10 game ticks,<br/>but last tick < 5 s ago"]
    T --> TJ["TIME_JUMP: reference tick = now, no warp"]
```

- The flag ticks every game tick while a player is near, so a jump that arrives
  moments after the previous tick is a sleep or a time command, not an absence.
  No warp runs, so it does not wait for the rooms.

## Waking a dormant town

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

## Paths that run outside the rooms gate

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
