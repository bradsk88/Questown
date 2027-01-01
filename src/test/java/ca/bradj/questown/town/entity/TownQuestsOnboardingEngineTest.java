package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.batchOf;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.complete;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.facts;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.newTownQuests;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.questsSavedBeforeTheTags;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The onboarding engine posts each onboarding.json batch when its turn
 * comes and its {@code when} holds, in towns that have onboarding.
 */
class TownQuestsOnboardingEngineTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static Set<String> posted(TownQuests town) {
        QuestPath onboarding = OnboardingFilesOnDisk.onboarding().orElseThrow();
        return town.pathBatchIds(onboarding, false);
    }

    @Test
    void aNewFlag_postsOnlyTheStarters() {
        TownQuests town = newTownQuests();

        town.postOnboardingStarters(facts(town, 0).build());
        town.postOnboardingBatchesIfDue(facts(town, 0).build());

        assertEquals(
                Set.of(OnboardingPaths.CAMPFIRE_BATCH, OnboardingPaths.GATE_BATCH),
                posted(town)
        );
    }

    @Test
    void theEmptyRoom_postsOnceTheGateIsDone_notBefore() {
        TownQuests town = newTownQuests();
        town.postOnboardingStarters(facts(town, 0).build());
        complete(town, SpecialQuests.CAMPFIRE);
        town.postOnboardingBatchesIfDue(facts(town, 0).build());
        assertEquals(2, posted(town).size(), "the gate is still open");

        complete(town, SpecialQuests.TOWN_GATE);
        town.postOnboardingBatchesIfDue(facts(town, 0).build());

        assertTrue(posted(town).contains(OnboardingPaths.EMPTY_ROOM_BATCH));
    }

    @Test
    void aTownWithNoOnboardingBatch_getsNone() {
        TownQuests town = newTownQuests();
        town.questBatches.add(batchOf(MCQuest.standalone(
                UUID.randomUUID(), null,
                new ResourceLocation("questown", "bakery")
        )));

        town.postOnboardingBatchesIfDue(facts(town, 3).build());

        assertEquals(Set.of(), posted(town));
    }

    @Test
    void anOlderSave_getsTheFirstWorkRequest_sinceNoBeatWaitsOnIt() {
        TownQuests town = questsSavedBeforeTheTags();
        town.convertSavedOnboardingIfDue(facts(town, 3).build(), null);

        town.postOnboardingBatchesIfDue(facts(town, 3).build());

        assertTrue(town.questBatches.getAll().stream().anyMatch(
                q -> q.getType() == Quest.QuestType.FIRST_WORK_REQUEST
        ));
    }

    @Test
    void theBeatsCountedDoneAtConversion_areNeverPosted() {
        TownQuests town = questsSavedBeforeTheTags();
        town.convertSavedOnboardingIfDue(facts(town, 3).build(), null);

        town.postOnboardingBatchesIfDue(
                facts(town, 3).villagerRoots("cook").build()
        );

        assertTrue(town.questBatches.getAll().stream().noneMatch(
                q -> SpecialQuests.EMPTY_ROOM.equals(q.getWantedId())
        ), "the empty room, upstream of the saved basics");
        assertTrue(town.questBatches.getAll().stream().noneMatch(
                q -> TagsInit.Items.VILLAGER_COOKED_FOOD.location()
                        .equals(q.getWantedId())
        ), "the cook follow-up, upstream of the saved miner");
    }

    @Test
    void theFork_comesWhenTheFilesLastBatch_theMiner_isDone() {
        TownQuests town = TutorialPhaseFixtures.questsBeforeTheMinerBeat();
        town.postOnboardingBatchesIfDue(facts(town, 3).villagerRoots("cook").build());
        assertFalse(town.atTheFork(), "the miner beat is open");

        TutorialPhaseFixtures.completeMinerBeat(town);

        assertTrue(town.atTheFork());
    }
}
