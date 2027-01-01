package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;

/**
 * What the onboarding beats Java still builds share with the file's:
 * the new-quests notice and the beat tag.
 */
final class OnboardingBeatBatches {

    static final String NEW_QUESTS_NOTICE =
            "New quests are available! Right-click the town flag to see"
                    + " them.";

    private OnboardingBeatBatches() {
    }

    /**
     * Tags every quest of a Java-built beat with its onboarding.json
     * batch, so a beat posted by Java counts as posted and done for the
     * file's {@code opens_after} and {@code quests_done}.
     */
    static void tag(MCQuestBatch batch, String batchId) {
        String batchTag = OnboardingPaths.batchTag(batchId);
        batch.getAll().forEach(q -> q.setPathBatch(batchTag));
    }
}
