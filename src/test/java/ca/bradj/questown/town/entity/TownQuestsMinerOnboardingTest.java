package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.SchoolQuests;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.BatchReward;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.facts;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.questsBeforeTheMinerBeat;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.questsOfBeat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The miner beat, the onboarding file's last batch, as the engine posts it
 * after the cook.
 */
class TownQuestsMinerOnboardingTest {

    /** A visitor next morning; no Blocks of Progress, toast or batch. */
    private static final BatchReward MINER_OWN_REWARD =
            new BatchReward(true, 0, false, false);

    private static final ResourceLocation MINE_ROOM = new ResourceLocation("block_room/block.questown.mineshaft");

    private static final JobID MINER = new JobID("miner", "coal");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /**
     * A view with three villagers, a cook and the mineshaft as the miner's
     * room: the facts the miner beat's {@code when} needs.
     */
    private static TestTutorialTownView minerView(TownQuests quests) {
        return facts(quests, 3)
                .villagerRoots("cook")
                .roomForJob(MINE_ROOM)
                .build();
    }

    private static List<MCQuest> minerQuests(TownQuests quests) {
        return questsOfBeat(quests, OnboardingPaths.MINER_BATCH);
    }

    private static List<MCQuest> postedMinerQuests() {
        TownQuests quests = questsBeforeTheMinerBeat();
        quests.postOnboardingBatchesIfDue(minerView(quests));
        return minerQuests(quests);
    }

    @Test
    void theMinerBeat_waitsForAThirdVillager() {
        TownQuests quests = questsBeforeTheMinerBeat();

        quests.postOnboardingBatchesIfDue(
                facts(quests, 2).villagerRoots("cook").build()
        );

        assertEquals(List.of(), minerQuests(quests));
    }

    @Test
    void minerBatchIsOnboardingAndStartsAtTheSpend() {
        TownQuests quests = questsBeforeTheMinerBeat();
        quests.postOnboardingBatchesIfDue(minerView(quests));

        MCQuest minerQuest = minerQuests(quests).stream()
                .filter(q -> q.getType() == Quest.QuestType.JOB_CHANGE)
                .findFirst()
                .orElseThrow();
        assertTrue(minerQuest.isOnboarding(),
                "the post-cook miner batch must be onboarding-flagged like the other tutorial batches");
        assertEquals(
                List.of(MINER),
                quests.openOnboardingJobChanges(VillagerUUID.random()),
                "an open post-cook miner quest starts the miner pick at once"
        );
    }

    @Test
    void minerBatch_asksForASchool_thenTheMinersFourQuests_inOrder() {
        MCQuest school = SchoolQuests
                .schoolFirst(UUID.randomUUID(), MINER, false)
                .orElseThrow();

        assertEquals(List.of(
                Asked.of(school),
                new Asked(
                        Quest.QuestType.JOB_CHANGE,
                        JobID.toRL(MINER),
                        1,
                        "Your town needs a miner. Make a villager a miner"
                                + " at the school."
                ),
                new Asked(
                        Quest.QuestType.ITEM,
                        Compat.getItemId(Items.WOODEN_PICKAXE),
                        4,
                        "Craft 4 wooden pickaxes and place them in your store"
                                + " room chest."
                ),
                new Asked(
                        Quest.QuestType.LOOT,
                        Compat.getItemId(Items.COAL),
                        3,
                        "Your miner will bring back coal from its trips."
                ),
                new Asked(
                        Quest.QuestType.ROOM,
                        MINE_ROOM,
                        1,
                        "Craft one and place it somewhere nearby"
                )
        ), postedMinerQuests().stream().map(Asked::of).toList());
    }

    @Test
    void minerBatch_paysItsOwnReward_notAPathsEnd() {
        TownQuests quests = questsBeforeTheMinerBeat();
        TestTutorialTownView view = minerView(quests);

        quests.postOnboardingBatchesIfDue(view);

        assertEquals(List.of(), view.getRewardPhaseNames());
        assertEquals(List.of(MINER_OWN_REWARD), view.getBatchRewards());
    }

    @Test
    void theMinerFile_isAnArrivalBatch_soTheNewVillagerIsProvisionedFor() {
        QuestPath.Batch miner =
                OnboardingFilesOnDisk.batch(OnboardingPaths.MINER_BATCH);

        assertTrue(miner.arrival());
    }

    @Test
    void aTownAsksForOneSchool_notOnePerJobChange() {
        TownQuests quests = questsBeforeTheMinerBeat();
        QuestPath onboarding = OnboardingFilesOnDisk.onboarding().orElseThrow();
        QuestPath.Batch miner =
                OnboardingFilesOnDisk.batch(OnboardingPaths.MINER_BATCH);

        quests.postOnboardingBatch(minerView(quests), onboarding, miner);
        quests.postOnboardingBatch(minerView(quests), onboarding, miner);

        long schools = quests.questBatches.getAll().stream()
                .filter(SchoolQuests::isSchoolQuest)
                .count();
        assertEquals(1, schools);
    }

    private record Asked(
            Quest.QuestType type,
            ResourceLocation wanted,
            int count,
            String flavorText
    ) {
        static Asked of(MCQuest quest) {
            return new Asked(
                    quest.getType(),
                    quest.getWantedId(),
                    quest.getCountNeeded(),
                    quest.getFlavorText()
            );
        }
    }
}
