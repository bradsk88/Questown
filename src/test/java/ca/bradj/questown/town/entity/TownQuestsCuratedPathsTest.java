package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.SchoolQuests;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.QuestBatch;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.quests.paths.QuestPathParser;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Curated paths in {@link TownQuests}: starters post at the fork, later batches once their prerequisites are done, each once. */
class TownQuestsCuratedPathsTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static final QuestPath OUTFITTER = QuestPathParser.parse(new Gson().fromJson("""
            {"id": "questown:outfitter", "batches": [
              {"id": "start", "arrival": true, "quests": [
                {"room": "questown:crafting_room"}, {"job_change": "crafter/stick"},
                {"loot": "minecraft:stick", "count": 8}]},
              {"id": "armor", "opens_after": ["start"], "quests": [{"room": "questown:armory"}]},
              {"id": "weapons_1", "opens_after": ["start"], "quests": [{"skill": "crafter/wooden_shovel"}]},
              {"id": "weapons_2", "opens_after": ["weapons_1"], "arrival": true,
               "quests": [{"loot": "minecraft:stone_sword", "count": 1}]}
            ]}""", JsonObject.class));

    private static final QuestBatch.ChangeListener<MCQuest> NO_OP_LISTENER = new QuestBatch.ChangeListener<>() {
        @Override
        public void questCompleted(MCQuest quest) {}

        @Override
        public void questBatchCompleted(QuestBatch<?, ?, ?, ?> quest) {}

        @Override
        public void questLost(MCQuest quest) {}
    };

    private static TownQuests townWithMinerBeat(boolean minerDone) {
        TownQuests quests = OnboardingFilesOnDisk.townQuests();
        quests.questBatches.addChangeListener(NO_OP_LISTENER);
        quests.curatedPaths = () -> List.of(OUTFITTER);
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(batchUUID, null);
        JobID minerJob = OnboardingFilesOnDisk.onboardingMinerJob();
        MCQuest miner = MCQuest.jobChange(batchUUID, null, minerJob);
        miner.setOnboarding(true);
        miner.setPathBatch(
                OnboardingPaths.batchTag(OnboardingPaths.MINER_BATCH)
        );
        inputs.addNewQuest(miner);
        quests.questBatches.add(inputs.withRewardUponCompletion(new NoOpReward()));
        if (minerDone) {
            quests.questBatches.markRecipeAsComplete(
                    null, JobID.toRL(minerJob)
            );
        }
        return quests;
    }

    private static TestTutorialTownView view() {
        return TestTutorialTownView.builder().villagerCount(4).build();
    }

    private static List<MCQuest> tagged(TownQuests quests, String batch) {
        return quests.questBatches.getAll().stream()
                .filter(q -> q.pathBatch().map(("questown:outfitter/" + batch)::equals).orElse(false))
                .toList();
    }

    private static void completeBatch(TownQuests quests, String batch) {
        for (MCQuest q : tagged(quests, batch)) {
            quests.questBatches.markRecipeAsComplete(null, q.getWantedId());
        }
    }

    @Test
    void beforeTheFork_noPathBatchPosts() {
        TownQuests quests = townWithMinerBeat(false);

        quests.postPathBatchesIfDue(view());

        assertEquals(Set.of(), quests.pathBatchIds(OUTFITTER, false));
    }

    @Test
    void atTheFork_theStarterPostsOnce_onboardingFlagged_andCompletesTheTutorial() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();

        quests.postPathBatchesIfDue(view);
        quests.postPathBatchesIfDue(view);

        assertEquals(Set.of("start"), quests.pathBatchIds(OUTFITTER, false));
        List<MCQuest> start = tagged(quests, "start");
        // The crafter is learned at a school: its school quest is the 4th.
        assertEquals(4, start.size());
        assertTrue(start.stream().anyMatch(SchoolQuests::isSchoolQuest));
        assertTrue(start.stream().allMatch(Quest::isOnboarding), "plan ruling 22: the trunk's job-change treatment");
        assertTrue(start.stream().anyMatch(q -> q.getType() == Quest.QuestType.JOB_CHANGE
                && q.getWantedId().equals(JobID.toRL(new JobID("crafter", "stick")))));
        assertTrue(start.stream().anyMatch(q -> q.getType() == Quest.QuestType.LOOT && q.getCountNeeded() == 8));
        assertTrue(view.getTriggersFired().contains(TutorialTrigger.Triggers.TutorialComplete));
        assertEquals(List.of(TutorialTownView.PHASE_PATH_ARRIVAL), view.getRewardPhaseNames());
    }

    @Test
    void completingTheStarter_opensBothBranches_thenWeaponsOneOpensWeaponsTwo() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();
        quests.postPathBatchesIfDue(view);

        completeBatch(quests, "start");
        quests.postPathBatchesIfDue(view);
        assertEquals(Set.of("start", "armor", "weapons_1"), quests.pathBatchIds(OUTFITTER, false));

        completeBatch(quests, "weapons_1");
        quests.postPathBatchesIfDue(view);
        assertEquals(Set.of("start", "armor", "weapons_1", "weapons_2"), quests.pathBatchIds(OUTFITTER, false));
        assertEquals(Set.of("start", "weapons_1"), quests.pathBatchIds(OUTFITTER, true));
    }

    @Test
    void postingABatch_revealsItsNamedSkills() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();
        quests.postPathBatchesIfDue(view);
        assertEquals(List.of(), view.getRevealedSkills(), "the starter names no skill");

        completeBatch(quests, "start");
        quests.postPathBatchesIfDue(view);

        assertEquals(List.of(new JobID("crafter", "wooden_shovel")), view.getRevealedSkills());
    }

    @Test
    void thePathStep_holdsTheGardenUntilTheTakenPathIsFinished() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();

        assertEquals(TownQuests.Tutorial.SKIPPED, quests.tryCuratedPaths(view), "no path taken yet");

        for (String b : List.of("start", "armor", "weapons_1")) {
            completeBatch(quests, b);
            quests.postPathBatchesIfDue(view);
        }
        assertEquals(TownQuests.Tutorial.SKIPPED, quests.tryCuratedPaths(view), "weapons_2 is still open");

        completeBatch(quests, "weapons_2");
        assertNull(quests.tryCuratedPaths(view));
    }

    /** Nothing else asks for a quest batch once a path ends, so its last batch's reward does. */
    @Test
    void thePathsLastBatch_getsThePathEndReward() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();
        quests.postPathBatchesIfDue(view);
        for (String b : List.of("start", "weapons_1")) {
            completeBatch(quests, b);
            quests.postPathBatchesIfDue(view);
        }

        assertEquals(List.of(
                TutorialTownView.PHASE_PATH_ARRIVAL,
                TutorialTownView.PHASE_PATH,
                TutorialTownView.PHASE_PATH,
                TutorialTownView.PHASE_PATH_END
        ), view.getRewardPhaseNames());
    }

    /** Finishing the Outfitter fires an advancement. */
    @Test
    void finishingThePath_firesItsAdvancementOnce_andNotBefore() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();
        quests.postPathBatchesIfDue(view);
        for (String b : List.of("start", "armor", "weapons_1")) {
            completeBatch(quests, b);
            quests.postPathBatchesIfDue(view);
        }
        assertFalse(view.getTriggersFired().contains(TutorialTrigger.Triggers.OutfitterPath), "weapons_2 is still open");

        completeBatch(quests, "weapons_2");
        quests.postPathBatchesIfDue(view);
        quests.postPathBatchesIfDue(view);

        assertEquals(1, view.getTriggersFired().stream().filter(TutorialTrigger.Triggers.OutfitterPath::equals).count());
    }

    /** A finished path says more paths are coming, and keeps offering it to players who come by later. */
    @Test
    void finishingThePath_showsComingSoon_andNotBefore() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();
        quests.postPathBatchesIfDue(view);
        for (String b : List.of("start", "armor", "weapons_1")) {
            completeBatch(quests, b);
            quests.postPathBatchesIfDue(view);
        }
        assertEquals(0, view.getComingSoonOffers(), "weapons_2 is still open");

        completeBatch(quests, "weapons_2");
        quests.postPathBatchesIfDue(view);
        quests.postPathBatchesIfDue(view);

        assertEquals(2, view.getComingSoonOffers());
    }

    private static final QuestPath WAITS_FOR_FIVE = QuestPathParser.parse(
            new Gson().fromJson("""
                    {"id": "questown:five", "batches": [
                      {"id": "start", "when": {"villagers_at_least": 5},
                       "quests": [{"room": "questown:farm"}]}]}""",
                    JsonObject.class));

    @Test
    void aBatchWithAWhen_waitsAtTheForkUntilItHolds() {
        TownQuests quests = townWithMinerBeat(true);
        quests.curatedPaths = () -> List.of(WAITS_FOR_FIVE);

        quests.postPathBatchesIfDue(view());
        assertEquals(Set.of(), quests.pathBatchIds(WAITS_FOR_FIVE, false),
                "four villagers");

        quests.postPathBatchesIfDue(
                TestTutorialTownView.builder().villagerCount(5).build()
        );
        assertEquals(Set.of("start"),
                quests.pathBatchIds(WAITS_FOR_FIVE, false));
    }

    private static final QuestPath OWN_OUTCOMES = QuestPathParser.parse(
            new Gson().fromJson("""
                    {"id": "questown:own", "batches": [
                      {"id": "start",
                       "reward": {"grant_bop": 1},
                       "on_post": {"triggers": ["chapter_2"],
                         "path_toast": {"name": "questown.path.x",
                                        "icon": "minecraft:cooked_mutton"},
                         "message": "Build a kitchen.", "grant_bop": 3},
                       "quests": [{"room": "questown:farm"}]}]}""",
                    JsonObject.class));

    @Test
    void aBatchsOwnReward_replacesTheCuratedDefault() {
        TownQuests quests = townWithMinerBeat(true);
        quests.curatedPaths = () -> List.of(OWN_OUTCOMES);
        TestTutorialTownView view = view();

        quests.postPathBatchesIfDue(view);

        assertEquals(List.of(), view.getRewardPhaseNames());
        assertEquals(
                List.of(OWN_OUTCOMES.batches().get(0).reward().orElseThrow()),
                view.getBatchRewards()
        );
    }

    @Test
    void onPost_runsOnceAsTheBatchPosts_withItsMessageForTheNotice() {
        TownQuests quests = townWithMinerBeat(true);
        quests.curatedPaths = () -> List.of(OWN_OUTCOMES);
        TestTutorialTownView view = view();

        quests.postPathBatchesIfDue(view);
        quests.postPathBatchesIfDue(view);

        assertEquals(1, view.getTriggersFired().stream()
                .filter(TutorialTrigger.Triggers.Chapter2::equals).count());
        assertEquals(3, view.getBopGranted());
        assertEquals(List.of(
                "path_started:questown.path.x:minecraft:cooked_mutton",
                "Build a kitchen.",
                "message.questown.cosmetic_crafting_unlocked"
        ), view.getMessagesSent(), "no new-quests notice");
    }

    private static final QuestPath QUIET = QuestPathParser.parse(
            new Gson().fromJson("""
                    {"id": "questown:quiet", "batches": [
                      {"id": "start",
                       "on_post": {"new_quests_notice": false},
                       "quests": [{"room": "questown:farm"}]}]}""",
                    JsonObject.class));

    private static final QuestPath UNFLAGGED = QuestPathParser.parse(
            new Gson().fromJson("""
                    {"id": "questown:unflagged", "batches": [
                      {"id": "start", "onboarding_flag": false,
                       "quests": [{"room": "questown:farm"}]}]}""",
                    JsonObject.class));

    @Test
    void aBatchWithTheOnboardingFlagOff_postsPlainQuests_asTheCampfireIs() {
        TownQuests quests = townWithMinerBeat(true);
        quests.curatedPaths = () -> List.of(UNFLAGGED);

        quests.postPathBatchesIfDue(view());

        List<MCQuest> posted = quests.questBatches.getAll().stream()
                .filter(q -> q.pathBatch()
                        .flatMap(UNFLAGGED::batchIdIn)
                        .isPresent())
                .toList();
        assertFalse(posted.isEmpty(), "the unflagged batch posted");
        assertTrue(posted.stream().noneMatch(MCQuest::isOnboarding));
    }

    @Test
    void aBatchWithTheNoticeOff_postsWithNoNotice_asTheTownGateDoes() {
        TownQuests quests = townWithMinerBeat(true);
        quests.curatedPaths = () -> List.of(QUIET);
        TestTutorialTownView view = view();

        quests.postPathBatchesIfDue(view);

        assertEquals(List.of(
                "message.questown.cosmetic_crafting_unlocked"
        ), view.getMessagesSent());
    }

    @Test
    void aBatchWithNoMessage_getsTheNewQuestsNotice_soThePlayerHearsOfIt() {
        TownQuests quests = townWithMinerBeat(true);
        TestTutorialTownView view = view();

        quests.postPathBatchesIfDue(view);

        assertTrue(view.getMessagesSent().stream()
                .anyMatch(m -> m.startsWith("New quests are available")));
    }

    @Test
    void thePathStep_waitsForTheFork() {
        assertEquals(TownQuests.Tutorial.SKIPPED, townWithMinerBeat(false).tryCuratedPaths(view()));
    }

    @Test
    void thePathTagSurvivesNbtAndCompletion() {
        MCQuest q = MCQuest.standalone(UUID.randomUUID(), null, new ResourceLocation("questown", "armory"));
        q.setPathBatch("questown:outfitter/armor");

        assertEquals("questown:outfitter/armor",
                MCQuest.SERIALIZER.deserializeNBT(MCQuest.SERIALIZER.serializeNBT(q)).pathBatch().orElseThrow());
        assertEquals("questown:outfitter/armor", q.completed(null).pathBatch().orElseThrow());
    }
}
