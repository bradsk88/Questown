package ca.bradj.questown.town.quests.paths;

import ca.bradj.questown.QT;
import com.google.common.collect.ImmutableMap;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Onboarding beats in the path format, loaded from
 * {@code data/<ns>/questown_onboarding/} and looked up by id. Each file
 * holds one batch. They are held apart from {@link QuestPaths#all()}, so
 * they are never posted, tagged or rewarded as curated paths.
 */
public final class OnboardingPaths {

    public static final String MINER_ID = "questown:miner";

    private static final List<String> SHIPPED_IDS = List.of(MINER_ID);

    private static volatile ImmutableMap<String, QuestPath> byId =
            ImmutableMap.of();

    public static final PathFileListener LISTENER = new PathFileListener(
            "questown_onboarding",
            OnboardingPaths::index
    );

    private OnboardingPaths() {
    }

    public static Optional<QuestPath> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** Keeps the first valid file for each id and logs every file it drops. */
    static void index(List<QuestPath> paths) {
        Map<String, QuestPath> kept = new HashMap<>();
        paths.stream()
                .filter(OnboardingPaths::isLoadableBeat)
                .forEach(path -> keepFirst(kept, path));
        byId = ImmutableMap.copyOf(kept);
        logShippedBeatsThatDidNotLoad();
    }

    private static boolean isLoadableBeat(QuestPath path) {
        List<String> errors = OnboardingPathValidator.errors(path);
        if (!errors.isEmpty()) {
            QT.QUESTS_LOGGER.error("Skipping onboarding beat: {}", errors);
        }
        return errors.isEmpty();
    }

    private static void keepFirst(Map<String, QuestPath> kept, QuestPath path) {
        if (kept.putIfAbsent(path.id(), path) == null) {
            return;
        }
        QT.QUESTS_LOGGER.error(
                "Skipping a second onboarding beat with id {}:"
                        + " the first loaded file is kept"
                        + " (check data packs for a conflicting id)",
                path.id()
        );
    }

    private static void logShippedBeatsThatDidNotLoad() {
        SHIPPED_IDS.stream()
                .filter(id -> !byId.containsKey(id))
                .forEach(OnboardingPaths::logMissing);
    }

    private static void logMissing(String id) {
        QT.QUESTS_LOGGER.error(
                "Onboarding beat {} did not load from questown_onboarding"
                        + " (it ships with the mod;"
                        + " check data packs and earlier errors)."
                        + " Onboarding stops at that beat.",
                id
        );
    }
}
