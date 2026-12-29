# Questown Code Style

**Base**: [bradsk88/CodeStyle](https://github.com/bradsk88/CodeStyle),
`brad-johnson.code-review.md`. Every rule there applies here: short named
methods, names instead of comments, 80-column lines, why-test-names, table
tests, one class per file.

This file holds only the rules that are specific to Questown. Where a rule
here and a base rule pull different ways, this file wins for Questown code.

---

## Data & Content

### Keep Declarative Data as Data

**Guideline**: Content that a datapack could describe stays in JSON under
`src/main/resources/data/questown/`. Don't turn it into Java tables,
switches or constants. When the existing format can't say something, extend
the format (a new field, a custom recipe type with its own serializer), not
the code around it.

This covers, among others:
- Jobs: `questown_jobs/*.json` (work states, tools, results, special rules)
- Trip loot: `loot_tables/jobs/<job prefix>/<biome or default>.json`
- Rooms: `recipes/*.json`
- Recipes the town crafts: a recipe type with JSON rows, read by a
  serializer

**Why**:
- Modpack authors and datapacks can change or add content without a
  recompile
- One fact lives in one place; a Java copy of a JSON list drifts from it
- Java written per case is rigid: each new item, job or room means a code
  change and a review
- The base guideline "Load Prompts from External Files" makes the same
  point for long text; this extends it to game content

**Example**:
```java
// ❌ Bad: town crafting rows hard-coded in Java
static final List<Row> ROWS = List.of(
        new Row(Items.BOWL, 1, BOWL_RACK),
        new Row(Items.CRAFTING_TABLE, 3, ARMORERS_TABLE)
);
```
```json
// ✅ Good: one JSON file per row, a questown:town_crafting recipe
// (recipes/town_crafting/bowl_rack.json)
{
  "type": "questown:town_crafting",
  "order": 90,
  "ingredient": { "item": "minecraft:bowl" },
  "blocks_of_progress": 1,
  "result": { "item": "questown:bowl_rack" },
  "waits_for_a_room_that_needs_it": true
}
```

**A missing data file is a bug, not a gap to fill in Java.** The
gatherer's rod jobs read `loot_tables/jobs/gatherer_fishing/`, which
never existed, so their trips fell back to `gatherer_notool` forage. Fix
the data (or drop the job), and let a test check that the data exists
(`BiomeLootDefaultTableTest`), instead of listing the items in Java.

**Review check**: For each new Java list, map or switch over items, jobs,
rooms or biomes, ask whether a JSON file already holds (or should hold)
that list.

---

## Jobs

### Job-Specific Logic Goes in Special Rules

**Guideline**: Behaviour for one job, or for a set of jobs, never lives in
the root job classes (`AbstractWorldInteraction`,
`RealtimeWorldInteraction`, `TimeWarpWorldInteraction`). It goes in a
special rule handler: a `JobPhaseModifier` registered in
`QuestownSpecialRules` or `VanillaSpecialRules`, and named in the job's
JSON. If no hook fits, add a hook to the rule pipeline.

**Why**:
- Root code that names particular jobs or paths grows with every job and
  is shared by all of them
- A rule named in the job's JSON keeps the job's behaviour next to the
  job's data (see "Keep Declarative Data as Data")

**Example**:
```java
// ❌ Bad: a job check in the root class
if (jobId.rootId().equals("hunter")) {
    withLootGuarantees(...);
}
```
```json
// ✅ Good: the job's JSON names the rule (FirstHunterRawFoodRule holds
// the logic; hunter_unmapped_sword_short.json)
"special": [
  {
    "type": "core_state",
    "state": "EXTRACTING_PRODUCT",
    "rules": ["first_hunter_raw_food"]
  }
]
```

**Review check**: Flag any new branch on a job id, job root, special-rule
name or work property inside a `*WorldInteraction` class. The sweep of
existing ones is `docs/todo/job-logic-into-special-rules.md`.
