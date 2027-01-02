package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;

import java.util.Collection;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class OnboardingTagAssertions {

    private OnboardingTagAssertions() {
    }

    static void assertAllTaggedAs(
            String batchId,
            Collection<MCQuest> quests
    ) {
        Optional<String> tag = Optional.of(OnboardingPaths.batchTag(batchId));
        assertFalse(quests.isEmpty(), batchId + ": no quests posted");
        assertTrue(
                quests.stream().allMatch(q -> q.pathBatch().equals(tag)),
                batchId
        );
    }
}
