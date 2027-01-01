package ca.bradj.questown.town.entity;

import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A town saved before its onboarding beats carried onboarding.json tags
 * is converted once: its beats are found by their key quests, tagged, and
 * an open one is replaced by this build's batch for it.
 */
class TownQuestsSavedOnboardingTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** A town through the miner beat, as a save from before the tags. */
    private static TownQuests savedBeforeTheTags() {
        TownQuests town = TutorialPhaseFixtures.questsWithTwoJobChangesDone();
        town.questBatches.getAll().forEach(q -> q.setPathBatch(null));
        return town;
    }

    private static TestTutorialTownView view() {
        return TestTutorialTownView.builder()
                .villagerCount(3)
                .roomForJob(new ResourceLocation(
                        "block_room/block.questown.mineshaft"
                ))
                .build();
    }

    private static Optional<String> beatOf(MCQuestBatch batch) {
        return batch.getAll().get(0).pathBatch()
                .flatMap(OnboardingPaths::batchIdIn);
    }

    @Test
    void beatsIn_findsEachSavedBeatByItsKeyQuest() {
        TownQuests town = savedBeforeTheTags();

        Map<String, MCQuestBatch> beats =
                LegacyOnboarding.beatsIn(town.questBatches.getAllBatches());

        assertEquals(List.of(
                LegacyOnboarding.CAMPFIRE, LegacyOnboarding.GATE,
                LegacyOnboarding.BASICS, LegacyOnboarding.HUNTER_GATHERER,
                LegacyOnboarding.BEDROOM, LegacyOnboarding.COOK,
                LegacyOnboarding.MINER
        ), List.copyOf(beats.keySet()));
    }

    @Test
    void skippedUpstream_areTheEarlierBeatsTheSaveHasNoBatchFor() {
        Set<String> found = LegacyOnboarding.beatsIn(
                savedBeforeTheTags().questBatches.getAllBatches()
        ).keySet();

        assertEquals(
                Set.of(LegacyOnboarding.EMPTY_ROOM,
                        LegacyOnboarding.COOK_FOLLOW_UP),
                LegacyOnboarding.skippedUpstream(
                        OnboardingFilesOnDisk.onboarding().orElseThrow(), found
                ),
                "the first work request is no beat's prerequisite, so a"
                        + " save without it does not count it done"
        );
    }

    static Stream<Arguments> olderShapes() {
        return Stream.of(
                Arguments.of("a cook job change on another cook job",
                        jobChange(new JobID("cook", "smoker")),
                        LegacyOnboarding.COOK),
                Arguments.of("eight cooked meals, not five",
                        onboarding(MCQuest.loot(UUID.randomUUID(), null,
                                cookedFood(), 8)),
                        LegacyOnboarding.COOK_FOLLOW_UP),
                Arguments.of("a miner job on another miner job",
                        jobChange(new JobID("miner", "iron")),
                        LegacyOnboarding.MINER)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("olderShapes")
    void beatsIn_findsAnOlderShape_byItsKeyQuest(
            String reason,
            MCQuest keyQuest,
            String beat
    ) {
        MCQuestBatch batch = batchOf(keyQuest);

        assertEquals(
                Map.of(beat, batch),
                LegacyOnboarding.beatsIn(List.of(batch)),
                reason
        );
    }

    @Test
    void beatsIn_skipsACuratedPathsBatch_evenWithAnOnboardingJobChange() {
        MCQuestBatch start = batchOf(jobChange(new JobID("miner", "coal")));
        start.getAll().forEach(q -> q.setPathBatch("questown:outfitter/start"));

        assertEquals(Map.of(), LegacyOnboarding.beatsIn(List.of(start)));
    }

    @Test
    void convert_tagsADoneBeatInPlace_andReplacesAnOpenOne() {
        TownQuests town = savedBeforeTheTags();
        Map<String, MCQuestBatch> saved =
                LegacyOnboarding.beatsIn(town.questBatches.getAllBatches());

        town.convertSavedOnboardingIfDue(view(), null);

        Map<String, MCQuestBatch> after = LegacyOnboarding.beatsIn(
                town.questBatches.getAllBatches()
        );
        assertSame(saved.get(LegacyOnboarding.HUNTER_GATHERER),
                after.get(LegacyOnboarding.HUNTER_GATHERER), "done: kept");
        assertNotSame(saved.get(LegacyOnboarding.COOK),
                after.get(LegacyOnboarding.COOK), "open: replaced");
        assertTrue(after.get(LegacyOnboarding.COOK).getAll().stream()
                .noneMatch(Quest::isComplete), "its progress is dropped");
        assertEquals(saved.size(), town.questBatches.getAllBatches().stream()
                .filter(b -> beatOf(b).isPresent()).count(),
                "one batch per beat, no duplicate");
    }

    @Test
    void convert_tagsEveryQuestOfEveryBeat() {
        TownQuests town = savedBeforeTheTags();

        town.convertSavedOnboardingIfDue(view(), null);

        LegacyOnboarding.beatsIn(town.questBatches.getAllBatches())
                .forEach((id, b) -> assertTrue(b.getAll().stream().allMatch(
                        q -> q.pathBatch().equals(Optional.of(
                                OnboardingPaths.batchTag(id)
                        ))), id));
    }

    @Test
    void convert_savesTheSkippedBeats_andRunsOnce() {
        TownQuests town = savedBeforeTheTags();
        town.convertSavedOnboardingIfDue(view(), null);
        List<MCQuestBatch> once = town.questBatches.getAllBatches();

        town.convertSavedOnboardingIfDue(view(), null);

        assertEquals(Set.of(LegacyOnboarding.EMPTY_ROOM,
                LegacyOnboarding.COOK_FOLLOW_UP), town.onboardingSave.skipped());
        assertFalse(town.onboardingSave.needsConversion());
        assertEquals(once, town.questBatches.getAllBatches());
    }

    @Test
    void convert_leavesATownWithNoOnboardingBeat_withNone() {
        TownQuests town = OnboardingFilesOnDisk.townQuests();
        MCQuestBatch procedural = batchOf(MCQuest.standalone(
                UUID.randomUUID(), null, new ResourceLocation("questown", "bakery")
        ));
        town.questBatches.add(procedural);

        town.convertSavedOnboardingIfDue(view(), null);

        assertEquals(Optional.empty(), procedural.getAll().get(0).pathBatch());
        assertEquals(Set.of(), town.onboardingSave.skipped());
        assertFalse(town.onboardingSave.needsConversion());
    }

    @Test
    void aNewFlag_needsNoConversion() {
        TownQuests town = OnboardingFilesOnDisk.townQuests();

        TownQuests.setUpQuestsForNewlyPlacedFlag(null, town);

        assertFalse(town.onboardingSave.needsConversion());
    }

    @Test
    void theSave_roundTripsThroughNbt_andAnOlderTagNeedsConversion() {
        OnboardingSave converted = new OnboardingSave();
        converted.markConverted(Set.of(LegacyOnboarding.EMPTY_ROOM));
        CompoundTag tag = new CompoundTag();
        converted.save(tag);

        OnboardingSave loaded = new OnboardingSave();
        loaded.load(tag);
        OnboardingSave older = new OnboardingSave();
        older.load(new CompoundTag());

        assertFalse(loaded.needsConversion());
        assertEquals(Set.of(LegacyOnboarding.EMPTY_ROOM), loaded.skipped());
        assertTrue(older.needsConversion());
    }

    private static MCQuest jobChange(JobID job) {
        return onboarding(MCQuest.jobChange(UUID.randomUUID(), null, job));
    }

    private static MCQuest onboarding(MCQuest quest) {
        quest.setOnboarding(true);
        return quest;
    }

    private static ResourceLocation cookedFood() {
        return ca.bradj.questown.core.init.TagsInit.Items.VILLAGER_COOKED_FOOD
                .location();
    }

    private static MCQuestBatch batchOf(MCQuest quest) {
        MCQuestBatch.Inputs inputs =
                new MCQuestBatch.Inputs(quest.getBatchUUID(), null);
        inputs.addNewQuest(quest);
        return inputs.withRewardUponCompletion(new NoOpReward());
    }
}
