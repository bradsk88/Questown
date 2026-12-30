package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;

import java.util.Optional;

/**
 * Onboarding beats, loaded from {@code data/<ns>/questown_onboarding/} in
 * the path format. They are kept out of {@link QuestPaths#all()}, so the
 * curated-path code, path tags and the path-end reward never see them.
 * Each beat's Java gate looks its file up by id.
 */
public final class OnboardingPaths {

    private static volatile ImmutableMap<String, QuestPath> byId =
            ImmutableMap.of();

    public static final QuestPaths.Listener LISTENER = new QuestPaths.Listener(
            "questown_onboarding",
            OnboardingPaths::index
    );

    private OnboardingPaths() {
    }

    public static Optional<QuestPath> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    private static void index(ImmutableList<QuestPath> paths) {
        byId = paths.stream().collect(ImmutableMap.toImmutableMap(
                QuestPath::id,
                path -> path,
                (first, duplicate) -> first
        ));
    }
}
