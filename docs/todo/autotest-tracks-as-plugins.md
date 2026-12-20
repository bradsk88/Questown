Autotest tracks as plugins, instead of tracks built into the runner.

Taking the helper chicken out of the 1.19 line (slice 35a, #420), its autotest track came out of `AutoTestRunner` cleanly: a category constant, its executor, its blueprint registry, a track name in `AutotestLogFormatter`, and its place in `AutoTestShard`'s numbering. Nothing else in the runner knew about it. That is the shape of a plugin sitting in the runner as embedded code.

The other tracks are wired the same way today: `runJobs` / `runVillage` / `runSelfSuff`, each executor named in the runner, and the shard order written out by hand.

Idea: the runner keeps a registry of tracks. A track gives its category, its scenario names, its executor and its log track name; the runner filters, shards and reports whatever is registered. Questown registers jobs, village and self-sufficiency; the helper chicken's mod registers its own track through the same registry.

This is the "autotest scenarios" extension point in the chicken-mod plan (`docs/plans/2026-11-07-001-feat-helper-chicken-own-mod-plan.md` on the 1.20.6 branch, API item 5 and open decision 5), but worth doing for Questown's own tracks whether or not the chicken uses it.
