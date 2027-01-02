package ca.bradj.questown.town.quests.paths;

import java.util.List;
import java.util.Optional;

/**
 * The rules the onboarding file adds to the path format's: its id is
 * {@link OnboardingPaths#ID}, and its miner batch holds exactly one job
 * change.
 */
final class OnboardingPathValidator {

    private OnboardingPathValidator() {
    }

    static List<String> errors(QuestPath path) {
        if (!OnboardingPaths.ID.equals(path.id())) {
            return List.of(path.id() + ": the onboarding directory holds"
                    + " only " + OnboardingPaths.ID);
        }
        return minerBatchErrors(path);
    }

    private static List<String> minerBatchErrors(QuestPath path) {
        Optional<QuestPath.Batch> miner =
                path.batch(OnboardingPaths.MINER_BATCH);
        if (miner.isEmpty()) {
            return List.of(path.id() + ": no " + OnboardingPaths.MINER_BATCH
                    + " batch");
        }
        int jobChanges = miner.get().jobChanges().size();
        if (jobChanges == 1) {
            return List.of();
        }
        return List.of(path.id() + ": the miner batch holds one"
                + " job_change quest, got " + jobChanges);
    }
}
