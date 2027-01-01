package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.completeBasics;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.facts;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.questsOfBeat;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.questsWithDayOneBatches;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The first-hunter batch is onboarding, so a Block of Progress spend promises the hunter. */
class TownQuestsHunterGathererOnboardingTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /**
     * The hunter-gatherer batch's quests, posted with {@code bedsShort} beds
     * short.
     */
    private static List<MCQuest> hunterGatherer(
            TownQuests quests,
            int bedsShort
    ) {
        completeBasics(quests);
        quests.postOnboardingBatchesIfDue(
                facts(quests, 1).bedroomQuestsNeeded(bedsShort).build()
        );
        return questsOfBeat(quests, OnboardingPaths.HUNTER_GATHERER_BATCH);
    }

    @Test
    void hunterGathererJobChangeQuestIsOnboardingAndFillsTheGuarantee() {
        TownQuests quests = questsWithDayOneBatches();

        MCQuest hunterQuest = hunterGatherer(quests, 1).stream()
                .filter(q -> q.getType() == Quest.QuestType.JOB_CHANGE)
                .findFirst()
                .orElseThrow();

        assertTrue(hunterQuest.isOnboarding(),
                "the first-hunter batch must be onboarding-flagged like the other tutorial batches");
        assertEquals(new JobID("hunter", "sword"),
                quests.onboardingJobChangeGuarantee(VillagerUUID.random()).orElseThrow(),
                "an open first-hunter quest must fill the BOP-spend guarantee slot");
    }

    @Test
    void bedroomQuest_usesTheStandardRoomTooltip() {
        List<MCQuest> batch = hunterGatherer(questsWithDayOneBatches(), 1);

        MCQuest bedroomQuest = batch.stream()
                .filter(q -> SpecialQuests.BEDROOM.equals(q.getWantedId()))
                .findFirst()
                .orElseThrow();

        assertNull(
                bedroomQuest.getFlavorText(),
                "the bedroom quest must not override the room tooltip"
        );
    }

    @ParameterizedTest(name = "{0} beds short: {2}")
    @CsvSource({
            "1, true, the town lacks a bed",
            "0, false, villager 1's arrival already posted its bedroom quest"
    })
    void hunterGathererBatch_carriesABedroom_onlyWhenNoOpenQuestAsksForIt(
            int bedsShort,
            boolean expectsBedroom,
            String reason
    ) {
        TownQuests quests = questsWithDayOneBatches();
        List<MCQuest> batch = hunterGatherer(quests, bedsShort);

        boolean hasBedroom = batch.stream()
                .anyMatch(q -> SpecialQuests.BEDROOM.equals(q.getWantedId()));
        assertEquals(expectsBedroom, hasBedroom, reason);
    }
}
