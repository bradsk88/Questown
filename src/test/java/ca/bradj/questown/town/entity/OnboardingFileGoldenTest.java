package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.quests.MCDelayedReward;
import ca.bradj.questown.town.quests.MCInstantReward;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.MCRewardContainer;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.QuestPath;
import ca.bradj.questown.town.rewards.AddBasicsBatchReward;
import ca.bradj.questown.town.rewards.AddBatchOfQuestsForVisitorReward;
import ca.bradj.questown.town.rewards.AddEmptyRoomBatchReward;
import ca.bradj.questown.town.rewards.GrantBlockOfProgressReward;
import ca.bradj.questown.town.rewards.PostFirstWorkRequestQuestReward;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Each onboarding.json batch, built the way a path batch is, matches the
 * batch today's Java posts for that beat: the same quests in the same
 * order, the same reward, and the same effects as it posts. The Java
 * rewards that post the next Java-built beat are left out: the file opens
 * each beat with {@code opens_after} and {@code when} instead.
 */
class OnboardingFileGoldenTest {

    private static final Set<Class<?>> POSTS_THE_NEXT_JAVA_BEAT = Set.of(
            AddEmptyRoomBatchReward.class,
            AddBasicsBatchReward.class,
            PostFirstWorkRequestQuestReward.class,
            AddBatchOfQuestsForVisitorReward.class
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /**
     * A quest as the player sees it, and the onboarding beat its tag
     * names, less its batch and owner.
     */
    record Asked(
            Quest.QuestType type,
            ResourceLocation wanted,
            int count,
            Optional<ResourceLocation> from,
            String flavorText,
            boolean onboarding,
            Optional<String> beatTag
    ) {
        static Asked of(MCQuest q) {
            return new Asked(
                    q.getType(), q.getWantedId(), q.getCountNeeded(),
                    q.fromRecipeID(), q.getFlavorText(), q.isOnboarding(),
                    q.pathBatch()
            );
        }
    }

    /** What posting a beat did: its batch, what it gives, and its effects. */
    record Posted(
            List<Asked> quests,
            List<String> gives,
            List<TutorialTrigger.Triggers> triggers,
            Set<String> messages,
            int blocksOfProgress
    ) {
        static Posted of(MCQuestBatch batch, TestTutorialTownView effects) {
            return of(batch, batch.getReward(), effects);
        }

        static Posted of(
                MCQuestBatch batch,
                MCReward reward,
                TestTutorialTownView effects
        ) {
            return new Posted(
                    batch.getAll().stream().map(Asked::of).toList(),
                    giftsOf(reward),
                    effects.getTriggersFired(),
                    Set.copyOf(effects.getMessagesSent()),
                    effects.getBopGranted()
            );
        }
    }

    /** One beat's two postings, taken at the same moment of one town. */
    record Beat(Posted java, Posted file) {
    }

    private static List<String> giftsOf(MCReward reward) {
        List<String> parts = new ArrayList<>();
        collectGifts(reward, "now", parts);
        parts.sort(String::compareTo);
        return parts;
    }

    private static void collectGifts(
            MCReward reward,
            String timing,
            List<String> parts
    ) {
        String when = timingOf(reward).orElse(timing);
        if (reward instanceof MCRewardContainer container) {
            container.getContainedRewards()
                    .forEach(r -> collectGifts(r, when, parts));
            return;
        }
        if (POSTS_THE_NEXT_JAVA_BEAT.contains(reward.getClass())) {
            return;
        }
        parts.add(when + ":" + giftName(reward));
    }

    private static Optional<String> timingOf(MCReward reward) {
        if (reward instanceof MCInstantReward) {
            return Optional.of("now");
        }
        if (reward instanceof MCDelayedReward) {
            return Optional.of("next_morning");
        }
        return Optional.empty();
    }

    /** A Block of Progress grant by its amount; other gifts by kind. */
    private static String giftName(MCReward reward) {
        if (reward instanceof GrantBlockOfProgressReward) {
            return reward.toNiceString();
        }
        return reward.getClass().getSimpleName();
    }

    private static QuestPath onboarding() {
        return OnboardingFilesOnDisk.onboarding().orElseThrow();
    }

    /**
     * The file's batch built now in {@code quests}' town, tagged, with the
     * effects a path batch's posting has: its on_post, then the new-quests
     * notice when due.
     */
    private static Posted fromFile(
            TownQuests quests,
            TestTutorialTownView view,
            String batchId
    ) {
        QuestPath.Batch batch = onboarding().batch(batchId).orElseThrow();
        MCQuestBatch built = quests.onboardingBatch(
                view, batch, PathBatches.reward(view, onboarding(), batch)
        );
        String tag = onboarding().batchTag(batch);
        built.getAll().forEach(q -> q.setPathBatch(tag));
        TestTutorialTownView effects = view(0, 0).build();
        PathBatches.runOnPost(effects, batch.onPost());
        if (batch.onPost().noticeDue()) {
            effects.broadcastMessage(TownQuests.NEW_QUESTS_NOTICE);
        }
        return Posted.of(built, effects);
    }

    private static TestTutorialTownView.Builder view(
            int villagers,
            int bedsShort
    ) {
        return TestTutorialTownView.builder()
                .villagerCount(villagers)
                .bedroomQuestsNeeded(bedsShort)
                .villagerRoots("cook")
                .roomForJob(new ResourceLocation(
                        "block_room/block.questown.mineshaft"
                ));
    }

    /**
     * The reward a Java beat asked its view for, as the game builds it:
     * the chain's own rewards are no-ops, since completing a batch applies
     * its reward and these towns have no flag behind them.
     */
    private static MCReward gameRewardAsked(TestTutorialTownView asked) {
        TestTutorialTownView game = view(0, 0).realRewards().build();
        if (!asked.getRewardPhaseNames().isEmpty()) {
            return game.makeReward(asked.getRewardPhaseNames().get(0));
        }
        return game.makeReward(asked.getBatchRewards().get(0));
    }

    /** A Java beat whose builder posts silently or with a fixed text. */
    private static Posted javaDayOne(MCQuestBatch batch, String... said) {
        TestTutorialTownView effects = view(0, 0).build();
        for (String message : said) {
            effects.broadcastMessage(message);
        }
        return Posted.of(batch, effects);
    }

    private static Map<String, Beat> dayOne() {
        TownQuests town = OnboardingFilesOnDisk.townQuests();
        TestTutorialTownView view = view(0, 0).realRewards().build();
        Map<String, Beat> beats = new LinkedHashMap<>();
        beats.put("campfire", new Beat(
                javaDayOne(TownQuests.campfireBatch(null)),
                fromFile(town, view, "campfire")
        ));
        beats.put("gate", new Beat(
                javaDayOne(TownQuests.gateBatch(null)),
                fromFile(town, view, "gate")
        ));
        beats.put("empty_room", new Beat(
                javaDayOne(
                        TownQuests.emptyRoomBatch(null),
                        TownQuests.EMPTY_ROOM_MESSAGE
                ),
                fromFile(town, view, "empty_room")
        ));
        beats.put("basics", new Beat(
                javaDayOne(
                        TownQuests.basicsBatch(
                                null, new MCQuestBatches(MCQuestBatch::new)
                        ),
                        TownQuests.NEW_QUESTS_NOTICE
                ),
                fromFile(town, view, "basics")
        ));
        beats.put("first_work_request", new Beat(
                javaDayOne(TownQuests.firstWorkRequestBatch(null)),
                fromFile(town, view, "first_work_request")
        ));
        return beats;
    }

    /**
     * Walks one town through the Java beats after the basics, taking the
     * file's batch for each just before the Java posts it.
     */
    private static Map<String, Beat> afterTheBasics(int bedsShort) {
        TownQuests town = TutorialPhaseFixtures.questsWithDayOneBatches();
        TutorialPhaseFixtures.completeBasics(town);
        Map<String, Beat> beats = new LinkedHashMap<>();

        beats.put("hunter_gatherer", javaPosting(
                town, view(1, bedsShort), "hunter_gatherer",
                town::addTutorialBatches
        ));
        completeAll(town,
                TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location(),
                Compat.getItemId(Items.STONE_SWORD),
                JobID.toRL(new JobID("hunter", "sword")),
                SpecialQuests.BEDROOM
        );
        beats.put("bedroom", javaPosting(
                town, view(1, bedsShort), "bedroom", town::addTutorialBatches
        ));
        completeAll(town, SpecialQuests.BEDROOM);
        beats.put("cook", javaPosting(
                town, view(2, bedsShort), "cook", town::addTutorialBatches
        ));
        completeAll(town, JobID.toRL(TownQuests.ONBOARDING_COOK_JOB));
        beats.put("cook_follow_up", javaPosting(
                town, view(2, bedsShort), "cook_follow_up",
                town::postCookFollowUpIfDue
        ));
        beats.put("miner", javaPosting(
                town, view(3, bedsShort), "miner", town::addTutorialBatches
        ));
        return beats;
    }

    private interface JavaPoster {
        void post(TutorialTownView view);
    }

    private static Beat javaPosting(
            TownQuests town,
            TestTutorialTownView.Builder facts,
            String batchId,
            JavaPoster poster
    ) {
        TestTutorialTownView view = facts.build();
        Posted file = fromFile(town, facts.realRewards().build(), batchId);
        Set<MCQuestBatch> before = new HashSet<>(town.questBatches.getAllBatches());
        poster.post(view);
        List<MCQuestBatch> posted = town.questBatches.getAllBatches().stream()
                .filter(b -> !before.contains(b))
                .toList();
        assertEquals(1, posted.size(), batchId + ": one Java batch posts");
        return new Beat(
                Posted.of(posted.get(0), gameRewardAsked(view), view), file
        );
    }

    private static void completeAll(
            TownQuests town,
            ResourceLocation... wanted
    ) {
        for (ResourceLocation id : wanted) {
            town.questBatches.markRecipeAsComplete(null, id);
        }
    }

    static Stream<Arguments> beats() {
        Stream<Arguments> dayOne = dayOne().entrySet().stream()
                .map(e -> Arguments.of(e.getKey(), e.getValue()));
        Stream<Arguments> bedsShort = afterTheBasics(1).entrySet().stream()
                .map(e -> Arguments.of(e.getKey() + ", beds short", e.getValue()));
        Stream<Arguments> bedsEnough = afterTheBasics(0).entrySet().stream()
                .map(e -> Arguments.of(e.getKey() + ", beds enough", e.getValue()));
        return Stream.of(dayOne, bedsShort, bedsEnough).flatMap(s -> s);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beats")
    void theFilesBatch_asksForWhatTheJavaBeatAsksFor(String beat, Beat b) {
        assertEquals(b.java().quests(), b.file().quests(), beat);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beats")
    void theFilesBatch_givesWhatTheJavaBeatGives(String beat, Beat b) {
        assertEquals(b.java().gives(), b.file().gives(), beat);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beats")
    void theFilesBatch_postsWithTheJavaBeatsEffects(String beat, Beat b) {
        assertEquals(b.java().triggers(), b.file().triggers(), beat);
        assertEquals(b.java().messages(), b.file().messages(), beat);
        assertEquals(
                b.java().blocksOfProgress(), b.file().blocksOfProgress(), beat
        );
    }

    /**
     * The tags let the file's waits read beats Java posted: the follow-up
     * waits on the cook job change of the Java-built cook batch.
     */
    @Test
    void aJavaPostedCookBatch_meetsTheFollowUpsQuestsDone() {
        TownQuests town = TutorialPhaseFixtures.questsAtPhase2_5();
        TestTutorialTownView view = view(2, 0).build();
        town.addTutorialBatches(view);
        completeAll(town, JobID.toRL(TownQuests.ONBOARDING_COOK_JOB));
        QuestPath.QuestRef cookJobChange = onboarding()
                .batch("cook_follow_up").orElseThrow()
                .when().questsDone().get(0);

        assertEquals(true, PathBatches.isDone(
                view, town.questBatches.getAll(), cookJobChange
        ));
    }

    @Test
    void everyBatchOfTheFile_hasAGoldenBeat() {
        Set<String> covered = new HashSet<>(dayOne().keySet());
        covered.addAll(afterTheBasics(1).keySet());

        assertEquals(
                Set.copyOf(onboarding().batches().stream()
                        .map(QuestPath.Batch::id).toList()),
                covered
        );
    }
}
