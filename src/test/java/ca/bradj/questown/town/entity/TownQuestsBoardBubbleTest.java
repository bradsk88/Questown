package ca.bradj.questown.town.entity;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.completeBasicsFromFile;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.facts;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.questsWithDayOneBatchesFromFile;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The job board's "no requests" bubble ends with the onboarding quest the
 * file marks {@code ends_board_bubble}: the first work request.
 */
class TownQuestsBoardBubbleTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void theBubble_endsWithTheFirstWorkRequestDone_sinceTheFileMarksIt() {
        TownQuests quests = questsWithDayOneBatchesFromFile();
        completeBasicsFromFile(quests);
        quests.postOnboardingBatchesIfDue(facts(quests, 1).build());
        assertFalse(quests.boardBubbleEnded(), "the request is still open");

        quests.markFirstWorkRequestCompleteIfActive();

        assertTrue(quests.boardBubbleEnded());
    }

    @Test
    void withNoOnboardingFile_theBubbleNeverEndsByQuest_sinceNoStepEndsIt() {
        assertFalse(new TownQuests().boardBubbleEnded());
    }
}
