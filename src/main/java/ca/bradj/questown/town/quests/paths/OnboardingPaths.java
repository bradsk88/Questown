package ca.bradj.questown.town.quests.paths;

import ca.bradj.questown.QT;
import com.google.common.collect.ImmutableList;

import java.util.List;
import java.util.Optional;

/**
 * The onboarding path, loaded from {@code data/<ns>/questown_onboarding/}:
 * one file holding every onboarding batch in chain order. It is held apart
 * from {@link QuestPaths#all()}, so it is never posted, tagged or rewarded
 * as a curated path.
 */
public final class OnboardingPaths {

    public static final String ID = "questown:onboarding";

    /** The batch whose one job change names the miner beat's job. */
    public static final String MINER_BATCH = "miner";

    private static volatile Optional<QuestPath> loaded = Optional.empty();

    public static final PathFileListener LISTENER = new PathFileListener(
            "questown_onboarding",
            OnboardingPaths::index
    );

    private OnboardingPaths() {
    }

    public static Optional<QuestPath> path() {
        return loaded;
    }

    /**
     * The tag an onboarding beat's quests carry, {@code <id>/<batch id>},
     * whoever posts the beat: it names the file's batch for that beat.
     */
    public static String batchTag(String batchId) {
        return QuestPath.tag(ID, batchId);
    }

    /** The onboarding batch id {@code tag} names, if it is an onboarding tag. */
    public static Optional<String> batchIdIn(String tag) {
        String prefix = QuestPath.tag(ID, "");
        if (!tag.startsWith(prefix)) {
            return Optional.empty();
        }
        return Optional.of(tag.substring(prefix.length()));
    }

    /**
     * The rules the onboarding file adds to the path format's: its id is
     * {@link #ID}, and its miner batch holds exactly one job change.
     */
    static List<String> errors(QuestPath path) {
        if (!ID.equals(path.id())) {
            return List.of(path.id() + ": the onboarding directory holds"
                    + " only " + ID);
        }
        return minerBatchErrors(path);
    }

    private static List<String> minerBatchErrors(QuestPath path) {
        Optional<QuestPath.Batch> miner = path.batch(MINER_BATCH);
        if (miner.isEmpty()) {
            return List.of(path.id() + ": no " + MINER_BATCH + " batch");
        }
        long jobChanges = countJobChanges(miner.get());
        if (jobChanges == 1) {
            return List.of();
        }
        return List.of(path.id() + ": the miner batch holds one"
                + " job_change quest, got " + jobChanges);
    }

    private static long countJobChanges(QuestPath.Batch batch) {
        return batch.quests().stream()
                .filter(s -> s.kind() == QuestPath.Kind.JOB_CHANGE)
                .count();
    }

    /** Keeps the first valid onboarding file and logs every file it drops. */
    static void index(ImmutableList<QuestPath> paths) {
        Optional<QuestPath> kept = Optional.empty();
        for (QuestPath path : paths) {
            List<String> errors = errors(path);
            if (!errors.isEmpty()) {
                QT.QUESTS_LOGGER.error("Skipping onboarding file: {}", errors);
                continue;
            }
            if (kept.isPresent()) {
                QT.QUESTS_LOGGER.error(
                        "Skipping a second onboarding file with id {}: the"
                                + " first loaded file is kept (check data"
                                + " packs for a conflicting id)",
                        path.id()
                );
                continue;
            }
            kept = Optional.of(path);
        }
        loaded = kept;
        if (kept.isEmpty()) {
            logMissing();
        }
    }

    /** Onboarding stops at the miner beat when the file did not load. */
    private static void logMissing() {
        QT.QUESTS_LOGGER.error(
                "Onboarding file {} did not load from questown_onboarding"
                        + " (it ships with the mod; check data packs and"
                        + " earlier errors). Onboarding stops at the miner"
                        + " beat.",
                ID
        );
    }
}
