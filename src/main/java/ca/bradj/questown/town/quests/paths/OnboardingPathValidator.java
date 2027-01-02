package ca.bradj.questown.town.quests.paths;

import java.util.List;

/**
 * The rules an onboarding file adds to the path format's: every file
 * holds one batch, and the miner beat's batch holds exactly one job
 * change.
 */
final class OnboardingPathValidator {

    private OnboardingPathValidator() {
    }

    static List<String> errors(QuestPath path) {
        if (path.batches().size() != 1) {
            return List.of(path.id() + ": an onboarding file holds one batch,"
                    + " got " + path.batches().size());
        }
        return minerBeatErrors(path);
    }

    private static List<String> minerBeatErrors(QuestPath path) {
        if (!OnboardingPaths.MINER_ID.equals(path.id())) {
            return List.of();
        }
        int jobChanges = path.batches().get(0).jobChanges().size();
        if (jobChanges == 1) {
            return List.of();
        }
        return List.of(path.id()
                + ": the miner beat holds one job_change quest,"
                + " got " + jobChanges);
    }
}
