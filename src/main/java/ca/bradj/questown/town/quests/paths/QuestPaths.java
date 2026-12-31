package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;

/** The loaded curated paths. A file that fails to load is skipped with an error. */
public final class QuestPaths {

    private static volatile ImmutableList<QuestPath> loaded = ImmutableList.of();

    public static final PathFileListener LISTENER = new PathFileListener(
            "questown_paths",
            paths -> loaded = paths
    );

    private QuestPaths() {
    }

    public static ImmutableList<QuestPath> all() {
        return loaded;
    }

    /**
     * Whether a quest's path tag names a loaded curated path's batch,
     * rather than another path's, such as onboarding's.
     */
    public static boolean isCurated(String batchTag) {
        return loaded.stream().anyMatch(p -> p.ownsBatchTag(batchTag));
    }
}
