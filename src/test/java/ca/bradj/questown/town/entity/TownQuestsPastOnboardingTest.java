package ca.bradj.questown.town.entity;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** {@link TownQuests#pastOnboarding(boolean, boolean)}. */
class TownQuestsPastOnboardingTest {

    @ParameterizedTest(name = "{3}")
    @CsvSource({
            "false, false, true, a town with no onboarding quests is past it",
            "true, false, false, open onboarding quests keep the town in it",
            "true, true, true, at the fork the paths start",
    })
    void pastOnboarding(
            boolean anyOnboardingQuest,
            boolean atTheFork,
            boolean want,
            String reason
    ) {
        Assertions.assertEquals(
                want,
                TownQuests.pastOnboarding(anyOnboardingQuest, atTheFork),
                reason
        );
    }
}
