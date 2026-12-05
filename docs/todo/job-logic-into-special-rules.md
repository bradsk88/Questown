Job Logic Into Special Rules (cleanup sweep)
=============================================

A common smell in this codebase: code that every job runs through (the world-interaction classes,
`DeclarativeJob`, `ProductionJob`, job selection) carrying behaviour that only some jobs need. It shows
up as a branch on a job id or root (`new JobID("hunter", ...)`, `rootId().equals(...)`), or as a check
for one rule's name inside shared code (`specialGlobalRules.contains(SpecialRules.X)`).

That behaviour belongs in a special rule: a `JobPhaseModifier` registered in `QuestownSpecialRules` or
`VanillaSpecialRules` and named in the job's JSON. The shared code only runs the rule hooks.

Why
---
- A job-specific branch in shared code runs for every job, so every job pays for it and can break on it.
- Realtime and warp each need their own copy of the branch, and the copies drift. Before PR #443 the
  first-hunt raw-meat guarantee and the board-request loot preference ran only in warp, and
  "fullest display first" ran only on the walk, not on arrival.
- A rule is declared in the job's JSON, so a reader of the job sees everything it does.

How to fix one
--------------
1. Find a `JobPhaseModifier` hook that fires at the right moment. If none fits, add one (see below).
2. Move the behaviour into a rule handler and name the rule in the jobs that need it.
3. Call the hook from realtime and warp alike, so both run the same rule.
4. Delete the branch from the shared code.

Example: PR #443 moved the first-hunt guarantee, the requested-loot preference and the display order
into `first_hunter_raw_food`, `prefer_requested_loot` and `dress_display`.

Adding a hook
-------------
Follow the existing shape: a `void` method named for the event it runs before or after
(`beforeFindJobSite`, `beforeChooseWorkSpot`, `afterGenerateResults`), taking one event record. The
event carries what the rule may read, plus callbacks for what it may change (`sortBy`,
`replaceResults`, `applyWorkspotOverride`). A `Pre…Hook`/`Post…Hook` class in `jobs/declarative`
runs the job's rules in the order the job lists them.

Guard test
----------
`RootJobClassesNameNoJobTest` fails when a job id or root appears in `AbstractWorldInteraction`,
`RealtimeWorldInteraction`, `TimeWarpWorldInteraction`, `AbstractWorkWI` or `DeclarativeJob`. When a
sweep clears another shared class, add it to that test so the class stays clear (the test only
scans `jobs/declarative` today, so a class elsewhere needs its own path).

Candidates (scan at PR #443, 2026-12-05)
----------------------------------------
Not every hit is the smell. Job definitions that list their own rules (`DinerWork`, `ResterWork`,
the gatherer `*Work` classes) are fine. So is content that names a job on purpose, such as tutorial
quests. Look for shared code that changes behaviour based on which job is running.

- `DeclarativeJob`: branches on `CLAIM_SPOT`, `SHARED_WORK_STATUS`, `GLOBAL_TAKE_RANDOM_INGREDIENT`,
  `PREFER_INTERACTION_BELOW`, `PREFER_INTERACTION_STAND_ON_TOP`, `WORK_IN_EVENING`,
  `NO_EXPERIENCE_GAINED`, `PRIORITIZE_EXTRACTION`.
- `ProductionJob`: `SHARED_WORK_STATUS`, `ALWAYS_POPULATE_JOBSITE`, `REMOVE_FROM_WORLD`.
- `TownPossibleWork`: `ALWAYS_CONSIDER`, `CLAIM_SPOT`, `FURNACE_SMELT_WARP`.
- `ServerJobsRegistry`: `EXCLUDE_FROM_WARP`, `ALWAYS_CONSIDER`, and a `case "gatherer"` default job.
- `WorksBehaviour`: `PRIORITIZE_EXTRACTION`, `CLAIM_SPOT`, `NO_EXPERIENCE_GAINED`, `SHARED_WORK_STATUS`.
- `ResourceJobLoader`: `new JobID("cook", "simple_furnace_food")` special case, an `"armorer".equals(rootId())`
  branch that expands crafter armor-piece ids, `REQUIRE_AIR_ABOVE`, `PRIORITIZE_EXTRACTION`.
- `TownQuests`: `hunter/sword`, `miner/coal`, `crafter/stick` and others. Mostly tutorial content;
  check each before moving it.

Some rule-name checks are flags the shared code genuinely has to know about (for example whether a job
is excluded from warp). Those may stay as declared properties. The ones to move are those that carry
the job's behaviour itself.

