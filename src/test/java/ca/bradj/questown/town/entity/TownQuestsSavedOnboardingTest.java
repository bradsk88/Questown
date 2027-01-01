package ca.bradj.questown.town.entity;

import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static ca.bradj.questown.town.entity.OnboardingTagAssertions.assertAllTaggedAs;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.batchOf;
import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.questsSavedBeforeTheTags;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TownQuestsSavedOnboardingTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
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

    private static OnboardingSave savedOnboarding(TownQuests town) {
        CompoundTag tag = new CompoundTag();
        town.saveOnboarding(tag);
        OnboardingSave saved = new OnboardingSave();
        saved.load(tag);
        return saved;
    }

    @Test
    void convert_tagsADoneBeatInPlace_andReplacesAnOpenOne() {
        TownQuests town = questsSavedBeforeTheTags();
        Map<String, MCQuestBatch> saved =
                LegacyOnboarding.beatsIn(town.questBatches.getAllBatches());

        town.convertSavedOnboardingIfDue(view(), null);

        Map<String, MCQuestBatch> after = LegacyOnboarding.beatsIn(
                town.questBatches.getAllBatches()
        );
        assertSame(saved.get(OnboardingPaths.HUNTER_GATHERER_BATCH),
                after.get(OnboardingPaths.HUNTER_GATHERER_BATCH),
                "done: kept");
        assertNotSame(saved.get(OnboardingPaths.COOK_BATCH),
                after.get(OnboardingPaths.COOK_BATCH), "open: replaced");
        assertTrue(after.get(OnboardingPaths.COOK_BATCH).getAll().stream()
                .noneMatch(Quest::isComplete), "its progress is dropped");
        assertEquals(saved.size(), town.questBatches.getAllBatches().stream()
                .filter(b -> beatOf(b).isPresent()).count(),
                "one batch per beat, no duplicate");
    }

    @Test
    void convert_tagsEveryQuestOfEveryBeat_soTheFilesWaitsCanReadThem() {
        TownQuests town = questsSavedBeforeTheTags();

        town.convertSavedOnboardingIfDue(view(), null);

        LegacyOnboarding.beatsIn(town.questBatches.getAllBatches())
                .forEach((id, b) -> assertAllTaggedAs(id, b.getAll()));
    }

    @Test
    void convert_savesTheSkippedBeats_andRunsOnce() {
        TownQuests town = questsSavedBeforeTheTags();
        town.convertSavedOnboardingIfDue(view(), null);
        List<MCQuestBatch> once = town.questBatches.getAllBatches();

        town.convertSavedOnboardingIfDue(view(), null);

        OnboardingSave saved = savedOnboarding(town);
        assertEquals(
                Set.of(OnboardingPaths.EMPTY_ROOM_BATCH,
                        OnboardingPaths.COOK_FOLLOW_UP_BATCH),
                saved.skipped()
        );
        assertFalse(saved.needsConversion());
        assertEquals(once, town.questBatches.getAllBatches());
    }

    @Test
    void convert_leavesATownWithNoOnboardingBeat_withNone() {
        TownQuests town = OnboardingFilesOnDisk.townQuests();
        ResourceLocation bakery = new ResourceLocation("questown", "bakery");
        MCQuestBatch procedural = batchOf(MCQuest.standalone(
                UUID.randomUUID(), null, bakery
        ));
        town.questBatches.add(procedural);

        town.convertSavedOnboardingIfDue(view(), null);

        OnboardingSave saved = savedOnboarding(town);
        assertEquals(Optional.empty(), procedural.getAll().get(0).pathBatch());
        assertEquals(Set.of(), saved.skipped());
        assertFalse(saved.needsConversion());
    }

    @Test
    void convert_waitsForTheOnboardingFile_soATownLoadedWithoutItConvertsLater() {
        AtomicReference<Optional<QuestPath>> file =
                new AtomicReference<>(OnboardingFilesOnDisk.onboarding());
        TownQuests town = questsSavedBeforeTheTags(file::get);
        List<MCQuestBatch> saved = town.questBatches.getAllBatches();
        file.set(Optional.empty());

        town.convertSavedOnboardingIfDue(view(), null);

        assertTrue(savedOnboarding(town).needsConversion(), "not converted");
        assertEquals(saved, town.questBatches.getAllBatches(), "untouched");

        file.set(OnboardingFilesOnDisk.onboarding());
        town.convertSavedOnboardingIfDue(view(), null);

        assertFalse(savedOnboarding(town).needsConversion(), "converted");
        LegacyOnboarding.beatsIn(town.questBatches.getAllBatches())
                .forEach((id, b) -> assertAllTaggedAs(id, b.getAll()));
    }

    @Test
    void aNewFlag_needsNoConversion_sinceItPostsTaggedBeats() {
        TownQuests town = OnboardingFilesOnDisk.townQuests();

        TownQuests.setUpQuestsForNewlyPlacedFlag(null, town);

        assertFalse(savedOnboarding(town).needsConversion());
    }
}
