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

## A stopped flag hides its villagers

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

## Waking brings late villagers home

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
