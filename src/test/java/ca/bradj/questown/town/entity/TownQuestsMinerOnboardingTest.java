package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.SchoolQuests;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.Quest;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The miner lesson after the cook: the mineshaft, pickaxes, some coal, and a job change to miner. */
class TownQuestsMinerOnboardingTest {

    private static final ResourceLocation MINE_ROOM = new ResourceLocation("block_room/block.questown.mineshaft");

    private static final JobID MINER = new JobID("miner", "coal");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void minerBatchIsOnboardingAndFillsTheGuarantee() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        quests.postMinerBeatIfLoaded(view());

        MCQuestBatch batch = quests.questBatches.getAllBatches().iterator().next();
        MCQuest minerQuest = batch.getAll().stream()
                .filter(q -> q.getType() == Quest.QuestType.JOB_CHANGE)
                .findFirst()
                .orElseThrow();
        assertTrue(minerQuest.isOnboarding(),
                "the post-cook miner batch must be onboarding-flagged like the other tutorial batches");
        assertEquals(new JobID("miner", "coal"),
                quests.onboardingJobChangeGuarantee(VillagerUUID.random()).orElseThrow(),
                "an open post-cook miner quest must fill the BOP-spend guarantee slot");
    }

    @Test
    void minerBatchNamesTheRoomThePickaxesAndTheCoal() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        quests.postMinerBeatIfLoaded(view());

        MCQuestBatch batch = quests.questBatches.getAllBatches().iterator().next();

        assertTrue(batch.getAll().stream()
                .anyMatch(SchoolQuests::isSchoolQuest));
        MCQuest roomQuest = batch.getAll().stream()
                .filter(q -> q.getType() == Quest.QuestType.ROOM)
                .filter(q -> !SchoolQuests.isSchoolQuest(q))
                .findFirst()
                .orElseThrow();
        assertEquals(MINE_ROOM, roomQuest.getWantedId());

        assertTrue(batch.getAll().stream().anyMatch(q -> q.getType() == Quest.QuestType.ITEM
                && Compat.getItemId(Items.WOODEN_PICKAXE).equals(q.getWantedId())
                && q.getCountNeeded() == 4));

        // A LOOT quest for coal, counted as the miner brings it back.
        assertTrue(batch.getAll().stream().anyMatch(q -> q.getType() == Quest.QuestType.LOOT
                && Compat.getItemId(Items.COAL).equals(q.getWantedId())
                && q.getCountNeeded() == 3));
    }

    private static TutorialTownView view() {
        return new TutorialTownView() {
            @Override
            public int bedroomQuestsNeeded() {
                return 0;
            }
            @Override
            public void provisionArrival(
                    ca.bradj.questown.town.quests.MCReward reward,
                    java.util.Collection<net.minecraft.resources.ResourceLocation> wanted,
                    java.util.function.Consumer<net.minecraft.resources.ResourceLocation> addRoomQuest
            ) {
            }
            @Override
            public void revealSkill(ca.bradj.questown.jobs.JobID skill) {
            }
            @Override
            public void showPathsComingSoonToNewPlayers() {
            }
            @Override
            public int villagerCount() {
                return 4;
            }

            @Override
            public boolean anyVillagerOnRoot(String rootId) {
                return false;
            }

            @Override
            public boolean tutorialBopGranted() {
                return true;
            }

            @Override
            public void grantBop(int amount) {
            }

            @Override
            public void markTutorialBopGranted() {
            }

            @Override
            public void broadcastMessage(String message) {
            }

            @Override
            public void broadcastTutorialToast(String titleKey, String descriptionKey) {
            }

            @Override
            public void broadcastPathStartedToast(String nameKey, ResourceLocation iconItem) {
            }

            @Override
            public void fireTutorialTrigger(TutorialTrigger.Triggers trigger) {
            }


            @Override
            public ResourceLocation getRoomForJob(JobID job) {
                assertEquals(new JobID("miner", "coal"), job, "the miner beat asks for the miner's own room");
                return MINE_ROOM;
            }

            @Override
            public MCReward makeReward(String phaseName) {
                return new NoOpReward();
            }
        };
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

    @Test
    void minerBatch_asksForASchool_thenTheMinersFourQuests_inOrder() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        quests.postMinerBeatIfLoaded(view());

        MCQuest school = SchoolQuests
                .schoolFirst(UUID.randomUUID(), MINER, false)
                .orElseThrow();
        assertEquals(List.of(
                Asked.of(school),
                new Asked(
                        Quest.QuestType.JOB_CHANGE,
                        JobID.toRL(MINER),
                        1,
                        "Your town needs a miner. Teach a villager the miner"
                                + " job so coal stops being hand-fed."
                ),
                new Asked(
                        Quest.QuestType.ITEM,
                        Compat.getItemId(Items.WOODEN_PICKAXE),
                        4,
                        "Craft 4 wooden pickaxes and place them in your store"
                                + " room chest. Each miner carries one."
                ),
                new Asked(
                        Quest.QuestType.LOOT,
                        Compat.getItemId(Items.COAL),
                        3,
                        "Your miner will dig coal so the furnaces keep"
                                + " running. This completes once they have"
                                + " mined 3."
                ),
                new Asked(
                        Quest.QuestType.ROOM,
                        MINE_ROOM,
                        1,
                        "The miner needs a mineshaft to work in. Craft one at"
                                + " the town flag from stone stairs and place"
                                + " it near the flag."
                )
        ), quests.questBatches.getAll().stream().map(Asked::of).toList());
    }

    /**
     * A path tag would make VillageGrowthExecutor's pathStarterPosted
     * check, which ends a Goal.FORK run, fire at the miner beat.
     */
    @Test
    void minerBatch_paysTheMinersOwnReward_andCarriesNoPathTag() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        TestTutorialTownView view = TestTutorialTownView.builder()
                .roomForJob(MINE_ROOM)
                .build();

        quests.postMinerBeatIfLoaded(view);

        assertEquals(
                List.of(TutorialTownView.PHASE_MINER),
                view.getRewardPhaseNames()
        );
        assertTrue(quests.questBatches.getAll().stream()
                .allMatch(q -> q.pathBatch().isEmpty()));
    }

    /** The gate finds a posted beat by its job change's job. */
    @Test
    void theMinerFile_namesTheJobTheGateLooksFor() {
        QuestPath.Batch batch = OnboardingFilesOnDisk.file(
                OnboardingPaths.MINER_ID
        ).batches().get(0);

        assertEquals(
                List.of(rootSlashJob(TownQuests.ONBOARDING_MINER_JOB)),
                batch.quests().stream()
                        .filter(s -> s.kind() == QuestPath.Kind.JOB_CHANGE
                                || s.kind() == QuestPath.Kind.JOB_ROOM)
                        .map(QuestPath.Step::id)
                        .distinct()
                        .toList()
        );
    }

    private static String rootSlashJob(JobID job) {
        return job.rootId() + "/" + job.jobId();
    }

    @Test
    void theMinerFile_isAnArrivalBatch_soTheNewVillagerIsProvisionedFor() {
        QuestPath beat = OnboardingFilesOnDisk.file(
                OnboardingPaths.MINER_ID
        );

        assertTrue(beat.batches().get(0).arrival());
    }

    @Test
    void withNoMinerFileLoaded_theBeatPostsNothing_andWaits() {
        TownQuests quests = new TownQuests();

        assertFalse(quests.postMinerBeatIfLoaded(view()));
        assertEquals(0, quests.questBatches.getAll().size());
    }

    @Test
    void aTownAsksForOneSchool_notOnePerJobChange() {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        quests.postMinerBeatIfLoaded(view());
        quests.postMinerBeatIfLoaded(view());

        long schools = quests.questBatches.getAll().stream()
                .filter(SchoolQuests::isSchoolQuest)
                .count();
        assertEquals(1, schools);
    }
}
