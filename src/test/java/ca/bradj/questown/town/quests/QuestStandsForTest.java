package ca.bradj.questown.town.quests;

import ca.bradj.questown.core.VillagerUUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

import static ca.bradj.questown.town.quests.Quest.QuestStatus.ACTIVE;
import static ca.bradj.questown.town.quests.Quest.QuestStatus.COMPLETED;
import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestStandsForTest {

    private static final int SMALL = 1;
    private static final int MEDIUM = 2;
    private static final int UNRELATED = 3;

    private static TestQuest upgrade(Quest.QuestStatus status) {
        return TestQuest.upgrade(owner(), MEDIUM, SMALL, status);
    }

    private static TestQuest completedJobUnlockHoldingStuckRoot(int root) {
        TestQuest q = TestQuest.standalone(owner(), MEDIUM, COMPLETED);
        q.initialize(owner(), Quest.QuestType.JOB_UNLOCK, 1, MEDIUM,
                COMPLETED, null, root);
        return q;
    }

    private static VillagerUUID owner() {
        return VillagerUUID.from(UUID.randomUUID());
    }

    static Stream<Arguments> cases() {
        return Stream.of(
                Arguments.of("its own recipe, so it is that quest",
                        upgrade(ACTIVE), MEDIUM, true),
                Arguments.of("a completed upgrade removed the small quest",
                        upgrade(COMPLETED), SMALL, true),
                Arguments.of("an open upgrade leaves the small quest standing",
                        upgrade(ACTIVE), SMALL, false),
                Arguments.of("an unrelated recipe was never this quest's",
                        upgrade(COMPLETED), UNRELATED, false),
                Arguments.of("a job unlock's stuck root is no old room",
                        completedJobUnlockHoldingStuckRoot(SMALL), SMALL,
                        false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void standsForTheRecipesThatQuestCoversInTheTown(
            String why, TestQuest quest, int recipe, boolean expected
    ) {
        assertEquals(expected, quest.standsFor(recipe), why);
    }
}
