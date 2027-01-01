package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.batchOf;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LegacyOnboardingTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void beatsIn_findsEachSavedBeatByItsKeyQuest_soAnUntaggedSaveConverts() {
        TownQuests town = TutorialPhaseFixtures.questsSavedBeforeTheTags();

        Map<String, MCQuestBatch> beats =
                LegacyOnboarding.beatsIn(town.questBatches.getAllBatches());

        assertEquals(List.of(
                OnboardingPaths.CAMPFIRE_BATCH, OnboardingPaths.GATE_BATCH,
                OnboardingPaths.BASICS_BATCH,
                OnboardingPaths.HUNTER_GATHERER_BATCH,
                OnboardingPaths.BEDROOM_BATCH, OnboardingPaths.COOK_BATCH,
                OnboardingPaths.MINER_BATCH
        ), List.copyOf(beats.keySet()));
    }

    static Stream<Arguments> foundBeats() {
        return Stream.of(
                Arguments.of("a town with no beat counts none done",
                        Set.of(), Set.of()),
                Arguments.of("a starter beat has nothing upstream",
                        Set.of(OnboardingPaths.CAMPFIRE_BATCH), Set.of()),
                Arguments.of("a lone miner beat counts its whole chain done",
                        Set.of(OnboardingPaths.MINER_BATCH),
                        Set.of(OnboardingPaths.GATE_BATCH,
                                OnboardingPaths.EMPTY_ROOM_BATCH,
                                OnboardingPaths.BASICS_BATCH,
                                OnboardingPaths.HUNTER_GATHERER_BATCH,
                                OnboardingPaths.BEDROOM_BATCH,
                                OnboardingPaths.COOK_FOLLOW_UP_BATCH)),
                Arguments.of("a save through the miner; the first work"
                                + " request is no beat's prerequisite, so it"
                                + " is not counted done",
                        LegacyOnboarding.beatsIn(TutorialPhaseFixtures
                                .questsSavedBeforeTheTags().questBatches
                                .getAllBatches()).keySet(),
                        Set.of(OnboardingPaths.EMPTY_ROOM_BATCH,
                                OnboardingPaths.COOK_FOLLOW_UP_BATCH))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("foundBeats")
    void skippedUpstream_areTheEarlierBeatsTheSaveHasNoBatchFor(
            String reason,
            Set<String> found,
            Set<String> expected
    ) {
        assertEquals(
                expected,
                LegacyOnboarding.skippedUpstream(
                        OnboardingFilesOnDisk.onboarding().orElseThrow(), found
                ),
                reason
        );
    }

    static Stream<Arguments> olderShapes() {
        return Stream.of(
                Arguments.of("a cook job change on another cook job",
                        jobChange(new JobID("cook", "smoker")),
                        OnboardingPaths.COOK_BATCH),
                Arguments.of("eight cooked meals, not five",
                        onboarding(MCQuest.loot(UUID.randomUUID(), null,
                                cookedFood(), 8)),
                        OnboardingPaths.COOK_FOLLOW_UP_BATCH),
                Arguments.of("a miner job on another miner job",
                        jobChange(new JobID("miner", "iron")),
                        OnboardingPaths.MINER_BATCH)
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

    private static MCQuest jobChange(JobID job) {
        return onboarding(MCQuest.jobChange(UUID.randomUUID(), null, job));
    }

    private static MCQuest onboarding(MCQuest quest) {
        quest.setOnboarding(true);
        return quest;
    }

    private static ResourceLocation cookedFood() {
        return TagsInit.Items.VILLAGER_COOKED_FOOD.location();
    }
}
