package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.special.SpecialQuests;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.complete;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.facts;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.newTownQuests;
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
    void aNewFlag_postsOnlyTheStarters_sinceEveryLaterBatchWaitsOnThem() {
        TownQuests town = newTownQuests();

        town.postOnboardingStarters(facts(town, 0).build());
        town.postOnboardingBatchesIfDue(facts(town, 0).build());

        assertEquals(
                Set.of(
                        OnboardingPaths.CAMPFIRE_BATCH,
                        OnboardingPaths.GATE_BATCH
                ),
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
    void theFork_comesWhenTheFilesLastBatch_theMiner_isDone() {
        TownQuests town = TutorialPhaseFixtures.questsBeforeTheMinerBeat();
        town.postOnboardingBatchesIfDue(
                facts(town, 3).villagerRoots("cook").build()
        );
        assertFalse(town.atTheFork(), "the miner beat is open");

        TutorialPhaseFixtures.completeMinerBeat(town);

        assertTrue(town.atTheFork());
    }

    @Test
    void aPathEndingAtTheGate_opensTheForkWithoutAMiner() {
        QuestPath shortPath = new QuestPath(
                OnboardingPaths.ID,
                ImmutableList.of(
                        OnboardingFilesOnDisk.batch(OnboardingPaths.CAMPFIRE_BATCH),
                        OnboardingFilesOnDisk.batch(OnboardingPaths.GATE_BATCH)
                )
        );
        TownQuests town = TutorialPhaseFixtures.listenedTo(
                new TownQuests(() -> Optional.of(shortPath))
        );
        town.postOnboardingStarters(facts(town, 0).build());
        complete(town, SpecialQuests.CAMPFIRE);
        assertFalse(town.atTheFork(), "the gate is still open");

        complete(town, SpecialQuests.TOWN_GATE);

        assertTrue(town.atTheFork());
    }

    @Test
    void withNoOnboardingFile_theTownIsNeverAtTheFork_sinceNoBatchIsLast() {
        assertFalse(new TownQuests(Optional::empty).atTheFork());
    }
}
