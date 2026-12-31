package ca.bradj.questown.town.quests.paths;

import ca.bradj.questown.QT;
import com.google.common.collect.ImmutableList;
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

    /** The rules an onboarding file adds to the path format's. */
    static List<String> errors(QuestPath path) {
        if (path.batches().size() != 1) {
            return List.of(path.id() + ": an onboarding file holds one batch,"
                    + " got " + path.batches().size());
        }
        return List.of();
    }

    /** Keeps the first file for each id and logs every file it drops. */
    static void index(ImmutableList<QuestPath> paths) {
        Map<String, QuestPath> kept = new HashMap<>();
        for (QuestPath path : paths) {
            List<String> errors = errors(path);
            if (!errors.isEmpty()) {
                QT.QUESTS_LOGGER.error("Skipping onboarding beat: {}", errors);
                continue;
            }
            if (kept.putIfAbsent(path.id(), path) != null) {
                QT.QUESTS_LOGGER.error(
                        "Skipping a second onboarding beat with id {}: the"
                                + " first loaded file is kept (check data"
                                + " packs for a conflicting id)",
                        path.id()
                );
            }
        }
        byId = ImmutableMap.copyOf(kept);
        logShippedBeatsThatDidNotLoad();
    }

    /** Onboarding stops at a shipped beat that did not load. */
    private static void logShippedBeatsThatDidNotLoad() {
        SHIPPED_IDS.stream()
                .filter(id -> !byId.containsKey(id))
                .forEach(OnboardingPaths::logMissing);
    }

    private static void logMissing(String id) {
        QT.QUESTS_LOGGER.error(
                "Onboarding beat {} did not load from questown_onboarding"
                        + " (it ships with the mod; check data packs and"
                        + " earlier errors). Onboarding stops at that beat.",
                id
        );
    }
}
