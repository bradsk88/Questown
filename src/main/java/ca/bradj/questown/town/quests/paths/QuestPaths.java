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
}
