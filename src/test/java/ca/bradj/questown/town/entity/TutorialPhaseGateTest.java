package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.special.SpecialQuests;
import ca.bradj.roomrecipes.core.space.InclusiveSpace;
import ca.bradj.roomrecipes.core.space.Position;
import ca.bradj.roomrecipes.serialization.MCRoom;
import com.google.common.collect.ImmutableList;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static ca.bradj.questown.town.entity.TutorialPhaseFixtures.*;
import static org.junit.jupiter.api.Assertions.*;

class TutorialPhaseGateTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static boolean hasCookJobChange(TownQuests quests) {
        return hasJobChange(quests, OnboardingFilesOnDisk.onboardingCookJob());
    }

    private static boolean hasJobChange(TownQuests quests, JobID job) {
        ResourceLocation wanted = JobID.toRL(job);
        return quests.questBatches.getAll().stream().anyMatch(q ->
                q.getType() == Quest.QuestType.JOB_CHANGE
                        && wanted.equals(q.getWantedId()));
    }

    private static long openQuestCount(
            TownQuests quests,
            ResourceLocation wanted
    ) {
        return quests.questBatches.getAll().stream()
                .filter(q -> !q.isComplete())
                .filter(q -> wanted.equals(q.getWantedId()))
                .count();
    }

    @ParameterizedTest(name = "{0} villagers: {2}")
    @CsvSource({
            "0, false, the hunter-gatherer waits for a villager",
            "1, true, the first villager alone opens it"
    })
    void withTheBasicsDone_theHunterGathererPosts_withTheFirstVillager(
            int villagers,
            boolean expectsRawFood,
            String reason
    ) {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);

        quests.postOnboardingBatchesIfDue(facts(quests, villagers).build());

        assertEquals(expectsRawFood, quests.questBatches.getAll().stream()
                .anyMatch(q -> q.getType() == Quest.QuestType.LOOT
                        && TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW
                        .location().equals(q.getWantedId())), reason);
    }

    @Test
    void hunterGatherer_asksForStoneSwordsOnly_sinceOneSwordQuestCoversBoth() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);

        quests.postOnboardingBatchesIfDue(facts(quests, 2).build());

        List<MCQuest> all = quests.questBatches.getAll();
        assertTrue(all.stream().anyMatch(q ->
                Compat.getItemId(Items.STONE_SWORD).equals(q.getWantedId())
                        && q.getType() == Quest.QuestType.ITEM
                        && q.getCountNeeded() == 4
        ), "the consolidated sword quest asks for 4 stone swords");
        assertTrue(all.stream().noneMatch(q ->
                Compat.getItemId(Items.WOODEN_SWORD).equals(q.getWantedId())
        ), "the wooden-sword quest is gone (one sword quest only)");
    }

    @Test
    void whenDayOneDoneAndTwoVillagers_hunterGathererAdded() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);

        quests.postOnboardingBatchesIfDue(facts(quests, 2).build());

        List<MCQuest> all = quests.questBatches.getAll();
        // The hunter's food quest is a LOOT quest on raw food.
        assertTrue(all.stream().anyMatch(q ->
                TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location().equals(q.getWantedId())
                        && q.getType() == Quest.QuestType.LOOT
        ));
        assertTrue(all.stream().anyMatch(q ->
                Compat.getItemId(Items.STONE_SWORD).equals(q.getWantedId())
        ));
        assertTrue(all.stream().anyMatch(q ->
                q.getType() == Quest.QuestType.JOB_CHANGE
                && q.getWantedId().equals(JobID.toRL(new JobID("hunter", "sword")))
        ));
        assertTrue(all.stream().anyMatch(q ->
                SpecialQuests.BEDROOM.equals(q.getWantedId())
        ));
    }

    @Test
    void whenDayOneDoneAndTwoVillagers_bopGranted() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);
        TestTutorialTownView view = facts(quests, 2).build();

        quests.postOnboardingBatchesIfDue(view);

        assertEquals(3, view.getBopGranted());
    }

    @Test
    void whenHunterBatchAlreadyOpen_notReapplied() {
        // No second hunter-gatherer batch while the first job change is pending.
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);
        TestTutorialTownView view = facts(quests, 2).build();
        quests.postOnboardingBatchesIfDue(view);
        int stoneSwordsBefore = (int) quests.questBatches.getAll().stream()
                .filter(q -> Compat.getItemId(Items.STONE_SWORD).equals(q.getWantedId()))
                .count();

        quests.postOnboardingBatchesIfDue(view);

        int stoneSwordsAfter = (int) quests.questBatches.getAll().stream()
                .filter(q -> Compat.getItemId(Items.STONE_SWORD).equals(q.getWantedId()))
                .count();
        assertEquals(stoneSwordsBefore, stoneSwordsAfter, "no duplicate hunter batch");
    }

    // ===== Phase 2.5: Hunter → Job Change + Food =====

    private TownQuests questsAfterHunterGathererDone() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);
        quests.postOnboardingBatchesIfDue(facts(quests, 2).build());
        completeBeat(quests, OnboardingPaths.HUNTER_GATHERER_BATCH);
        return quests;
    }

    @Test
    void whenHunterGathererDone_newcomerBedroomBatchAddedFirst() {
        TownQuests quests = questsAfterHunterGathererDone();

        quests.postOnboardingBatchesIfDue(facts(quests, 2).build());

        assertEquals(1, openQuestCount(quests, SpecialQuests.BEDROOM),
                "one new, open bedroom quest");
        assertEquals(0, openQuestCount(quests, SpecialQuests.EMPTY_ROOM));
        assertFalse(hasCookJobChange(quests), "the bedroom first");
    }

    @Test
    void whenBedroomOpen_cookBatchWaitsForIt() {
        TownQuests quests = questsAfterHunterGathererDone();
        TestTutorialTownView view = facts(quests, 2).build();
        quests.postOnboardingBatchesIfDue(view);
        quests.postOnboardingBatchesIfDue(view);
        assertFalse(
                hasCookJobChange(quests),
                "the cook batch waits for the bedroom"
        );

        completeBeat(quests, OnboardingPaths.BEDROOM_BATCH);
        quests.postOnboardingBatchesIfDue(view);

        assertTrue(
                hasCookJobChange(quests),
                "the cook batch follows the bedroom"
        );
    }

    @Test
    void cookBatchPosted_startsTheFeedingPath() {
        TownQuests quests = questsAfterHunterGathererDone();
        TestTutorialTownView view = facts(quests, 2).build();
        quests.postOnboardingBatchesIfDue(view);
        completeBeat(quests, OnboardingPaths.BEDROOM_BATCH);
        assertFalse(view.getTriggersFired().contains(TutorialTrigger.Triggers.Chapter2));

        quests.postOnboardingBatchesIfDue(view);

        assertTrue(view.getTriggersFired().contains(TutorialTrigger.Triggers.Chapter2));
        assertTrue(view.getMessagesSent().contains(
                "path_started:questown.path.feeding_the_village:"
                        + Compat.getItemId(Items.COOKED_MUTTON)
        ));
    }

    @Test
    void emptyRoomQuest_needsARoomNoCompletedQuestClaimed() {
        TownQuests quests = newTownQuests();
        MCQuestBatch batch = new MCQuestBatch(null, null, new NoOpReward());
        batch.addNewQuest(null, SpecialQuests.EMPTY_ROOM);
        batch.addNewQuest(null, SpecialQuests.EMPTY_ROOM);
        quests.questBatches.add(batch);
        MCRoom a = room(0, 0);
        MCRoom b = room(10, 0);

        quests.markQuestAsComplete(a, SpecialQuests.EMPTY_ROOM);
        quests.markQuestAsComplete(a, SpecialQuests.EMPTY_ROOM);
        assertEquals(1, quests.questBatches.getAll().stream().filter(Quest::isComplete).count(),
                "the same room cannot complete both empty-room quests");

        quests.markQuestAsComplete(b, SpecialQuests.EMPTY_ROOM);
        assertEquals(2, quests.questBatches.getAll().stream().filter(Quest::isComplete).count(),
                "a second, new room completes the second quest");
    }

    @Test
    void bedroomQuest_needsABedroomNoBedroomQuestClaimed() {
        // The new villager's bedroom quest doesn't close on the existing bedroom.
        TownQuests quests = newTownQuests();
        MCQuestBatch batch = new MCQuestBatch(null, null, new NoOpReward());
        batch.addNewQuest(null, SpecialQuests.BEDROOM);
        batch.addNewQuest(null, SpecialQuests.BEDROOM);
        quests.questBatches.add(batch);
        MCRoom a = room(0, 0);
        MCRoom b = room(10, 0);

        quests.markQuestAsComplete(a, SpecialQuests.BEDROOM);
        quests.markQuestAsComplete(a, SpecialQuests.BEDROOM);
        assertEquals(1, quests.questBatches.getAll().stream().filter(Quest::isComplete).count(),
                "the same bedroom cannot complete both bedroom quests");

        quests.markQuestAsComplete(b, SpecialQuests.BEDROOM);
        assertEquals(2, quests.questBatches.getAll().stream().filter(Quest::isComplete).count(),
                "a second, new bedroom completes the second quest");
    }

    @Test
    void roomQuest_mayCompleteOnARoomClaimedForAnotherRecipe() {
        // Only the same recipe claims a room: the store room still completes in the day-1 empty room.
        TownQuests quests = newTownQuests();
        MCQuestBatch batch = new MCQuestBatch(null, null, new NoOpReward());
        batch.addNewQuest(null, SpecialQuests.EMPTY_ROOM);
        batch.addNewQuest(null, SpecialQuests.STORE_ROOM_SMALL);
        quests.questBatches.add(batch);
        MCRoom a = room(0, 0);

        quests.markQuestAsComplete(a, SpecialQuests.EMPTY_ROOM);
        ResourceLocation storeRoom = SpecialQuests.STORE_ROOM_SMALL;
        quests.markQuestAsComplete(
                a, List.of(storeRoom, SpecialQuests.EMPTY_ROOM), storeRoom);

        assertEquals(2, quests.questBatches.getAll().stream().filter(Quest::isComplete).count());
    }

    @Test
    void storeRoomQuest_needsANewRoomAfterTheFirstStoreRoomWasUpgraded() {
        TownQuests quests = townWithUpgradedStoreRoom(room(0, 0));
        UUID arrival = addArrivalStoreRoomBatch(quests);

        quests.markQuestAsComplete(room(0, 0), SpecialQuests.STORE_ROOM_SMALL);
        assertFalse(isBatchCompleteNow(quests, arrival),
                "the upgraded store room already served a store room quest");

        quests.markQuestAsComplete(room(10, 0), SpecialQuests.STORE_ROOM_SMALL);
        assertTrue(isBatchCompleteNow(quests, arrival),
                "a second, new store room completes the arrival's quest");
    }

    @Test
    void storeRoomQuest_upgradedRoomStaysClaimedForItsOldRecipe() {
        TownQuests quests = townWithUpgradedStoreRoom(room(0, 0));

        List<ResourceLocation> wanted = quests.questBatches.getAll().stream()
                .map(Quest::getWantedId)
                .toList();
        assertEquals(List.of(STORE_ROOM_MEDIUM), wanted,
                "the upgrade removed the small store room quest");
        ResourceLocation small = SpecialQuests.STORE_ROOM_SMALL;
        List<ResourceLocation> upgraded = List.of(STORE_ROOM_MEDIUM, small);
        assertTrue(quests.isClaimedFor(room(0, 0), upgraded, small));
        assertTrue(quests.isClaimedFor(
                room(0, 0), upgraded, STORE_ROOM_MEDIUM));
    }

    @Test
    void storeRoomQuest_upgradeLeavesOtherRoomsFreeForANewStoreRoom() {
        TownQuests quests = townWithUpgradedStoreRoom(room(0, 0));

        ResourceLocation small = SpecialQuests.STORE_ROOM_SMALL;
        assertFalse(quests.isClaimedFor(room(10, 0), List.of(small), small));
    }

    private TownQuests townWithUpgradedStoreRoom(MCRoom storeRoom) {
        TownQuests quests = newTownQuests();
        MCQuestBatch basics = new MCQuestBatch(null, null, new NoOpReward());
        basics.addNewQuest(null, SpecialQuests.STORE_ROOM_SMALL);
        quests.questBatches.add(basics);
        quests.markQuestAsComplete(storeRoom, SpecialQuests.STORE_ROOM_SMALL);

        UUID upgradeBatch = UUID.randomUUID();
        MCQuestBatch.Inputs upgrade =
                new MCQuestBatch.Inputs(upgradeBatch, null);
        upgrade.addNewQuest(MCQuest.upgrade(
                upgradeBatch, null,
                SpecialQuests.STORE_ROOM_SMALL, STORE_ROOM_MEDIUM));
        quests.questBatches.add(
                upgrade.withRewardUponCompletion(new NoOpReward()));
        quests.markAsConverted(
                storeRoom, SpecialQuests.STORE_ROOM_SMALL, STORE_ROOM_MEDIUM);
        return quests;
    }

    private static UUID addArrivalStoreRoomBatch(TownQuests quests) {
        UUID batch = UUID.randomUUID();
        MCQuestBatch arrival = new MCQuestBatch(batch, null, new NoOpReward());
        arrival.addNewQuest(null, SpecialQuests.STORE_ROOM_SMALL);
        quests.questBatches.add(arrival);
        return batch;
    }

    private static boolean isBatchCompleteNow(TownQuests quests, UUID batch) {
        return quests.questBatches.getAll().stream()
                .filter(q -> q.getBatchUUID().equals(batch))
                .allMatch(Quest::isComplete);
    }

    private static MCRoom room(int x, int z) {
        return new MCRoom(
                new Position(x, z),
                ImmutableList.of(InclusiveSpace.from(x, z).to(x + 3, z + 3)),
                64
        );
    }

    /** As at phase 2.5, but with the raw-food quest still open. */
    private TownQuests questsAfterHunterRawLootOutstanding() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);
        quests.postOnboardingBatchesIfDue(facts(quests, 2).build());

        complete(quests,
                JobID.toRL(new JobID("hunter", "sword")),
                Compat.getItemId(Items.STONE_SWORD),
                SpecialQuests.BEDROOM);

        return quests;
    }

    @Test
    void cookKitchenQuest_asksForARoomOfItsOwn() {
        TownQuests quests = questsAtPhase2_5();
        quests.postOnboardingBatchesIfDue(facts(quests, 3).build());

        assertEquals(
                "The cook needs a kitchen. Place a furnace in a room "
                        + "of its own and register the door.",
                newestRoomQuestFor(quests, "kitchen_small").getFlavorText()
        );
    }

    @Test
    void bakerKitchenQuest_asksForARoomOfItsOwn() {
        TownQuests quests = questsWithCrafterDone();
        quests.addTutorialBatches(facts(quests, 3).build());

        assertEquals(
                "Your baker needs a kitchen. Place a furnace in a room "
                        + "of its own and register the door.",
                newestRoomQuestFor(quests, "kitchen_small").getFlavorText()
        );
    }

    private static MCQuest newestRoomQuestFor(
            TownQuests quests,
            String roomId
    ) {
        ResourceLocation room = new ResourceLocation("questown", roomId);
        return quests.questBatches.getAll().stream()
                .filter(q -> q.getType() == Quest.QuestType.ROOM
                        && room.equals(q.getWantedId()))
                .reduce((older, newer) -> newer)
                .orElseThrow();
    }

    @Test
    void whenHunterDoneAndThreeVillagers_jobChangeAndFoodAdded() {
        TownQuests quests = questsAtPhase2_5();
        TestTutorialTownView view = facts(quests, 3).build();

        quests.postOnboardingBatchesIfDue(view);

        List<MCQuest> all = quests.questBatches.getAll();
        assertTrue(hasCookJobChange(quests));
        assertFalse(hasCookFollowUpQuest(all), "phase 2.5 batch must not carry the cook follow-up quests");
        // The cook needs kitchen_small, so the batch carries that room quest.
        ResourceLocation kitchenSmall = new ResourceLocation("questown", "kitchen_small");
        assertTrue(all.stream().anyMatch(q ->
                q.getType() == Quest.QuestType.ROOM
                        && q.getWantedId().equals(kitchenSmall)
        ), "phase 2.5 batch must carry the kitchen_small room quest");
        ResourceLocation storeRoomMedium = new ResourceLocation("questown", "store_room_medium");
        assertTrue(all.stream().anyMatch(q ->
                q.getType() == Quest.QuestType.ROOM
                        && storeRoomMedium.equals(q.getWantedId())
                        && q.fromRecipeID().map(new ResourceLocation("questown", "store_room")::equals).orElse(false)
        ), "phase 2.5 batch must carry the Small Storeroom -> Storeroom upgrade quest");
        assertTrue(view.getTriggersFired().contains(TutorialTrigger.Triggers.FirstRoomUpgrade),
                "the upgrades lesson opens with the batch that carries the first upgrade");
    }

    /**
     * The cook batch posted, its job change done, with villagers on
     * {@code roots}.
     */
    private static TownQuests questsWithCookUnlocked(
            TestTutorialTownView.Builder facts
    ) {
        TownQuests quests = questsAtPhase2_5();
        TestTutorialTownView view = facts.questsDoneIn(quests).build();
        quests.postOnboardingBatchesIfDue(view);
        complete(quests, JobID.toRL(OnboardingFilesOnDisk.onboardingCookJob()));
        return quests;
    }

    @Test
    void cookFollowUp_notPostedBeforeTheCookIsUnlocked() {
        TownQuests quests = questsAtPhase2_5();
        TestTutorialTownView view = facts(quests, 2)
                .villagerRoots("cook")
                .build();
        quests.postOnboardingBatchesIfDue(view);

        quests.postOnboardingBatchesIfDue(view);

        assertFalse(hasCookFollowUpQuest(quests.questBatches.getAll()));
    }

    @Test
    void cookFollowUp_waitsForTheMorningJobChange() {
        // The food and skill quests wait for a villager who is actually a cook.
        TestTutorialTownView.Builder facts = TestTutorialTownView.builder()
                .villagerCount(2).villagerRoots("hunter", "gatherer");
        TownQuests quests = questsWithCookUnlocked(facts);

        quests.postOnboardingBatchesIfDue(facts.questsDoneIn(quests).build());

        assertFalse(hasCookFollowUpQuest(quests.questBatches.getAll()));
    }

    @Test
    void cookFollowUp_postedOnceTheCookIsUnlocked() {
        TestTutorialTownView.Builder facts = TestTutorialTownView.builder()
                .villagerCount(2).villagerRoots("hunter", "cook");
        TownQuests quests = questsWithCookUnlocked(facts);

        quests.postOnboardingBatchesIfDue(facts.questsDoneIn(quests).build());

        List<MCQuest> all = quests.questBatches.getAll();
        assertTrue(all.stream().anyMatch(q ->
                q.getType() == Quest.QuestType.LOOT
                        && q.getWantedId().equals(VILLAGER_SNACK)
                        && q.getCountNeeded() == 15
        ), "follow-up must carry Villager Snack x15");
        assertTrue(all.stream().anyMatch(q ->
                q.getType() == Quest.QuestType.SKILL_UNLOCK
                        && "cook".equals(MCQuest.skillTreeRoot(q.getWantedId()))
        ), "follow-up must carry the cook skill-unlock quest");
        assertTrue(all.stream().anyMatch(q ->
                q.getType() == Quest.QuestType.ITEM
                        && q.getWantedId().equals(Compat.getItemId(Items.COAL))
                        && q.getCountNeeded() == 5
                        && q.getFlavorText().contains("Place 5 coal")
        ), "follow-up must carry Coal x5, one per meal");
        // The follow-up brings villager 3, so the bedroom becomes a big bedroom.
        ResourceLocation bedroom = new ResourceLocation("questown", "bedroom");
        ResourceLocation bigBedroom = new ResourceLocation("questown", "big_bedroom");
        assertTrue(all.stream().anyMatch(q ->
                q.getType() == Quest.QuestType.ROOM
                        && bigBedroom.equals(q.getWantedId())
                        && q.fromRecipeID().map(bedroom::equals).orElse(false)
        ), "the follow-up (brings villager 3) must carry the Bedroom -> Big Bedroom upgrade");
    }

    @Test
    void cookFollowUp_postedOnlyOnce() {
        TestTutorialTownView.Builder facts = TestTutorialTownView.builder()
                .villagerCount(2).villagerRoots("hunter", "cook");
        TownQuests quests = questsWithCookUnlocked(facts);

        quests.postOnboardingBatchesIfDue(facts.questsDoneIn(quests).build());
        quests.postOnboardingBatchesIfDue(facts.questsDoneIn(quests).build());

        long skillQuests = quests.questBatches.getAll().stream()
                .filter(q -> q.getType() == Quest.QuestType.SKILL_UNLOCK)
                .count();
        assertEquals(1, skillQuests);
    }

    private static boolean hasCookFollowUpQuest(List<MCQuest> all) {
        return all.stream().anyMatch(q ->
                (q.getType() == Quest.QuestType.LOOT
                        && q.getWantedId().equals(VILLAGER_SNACK))
                        || q.getType() == Quest.QuestType.SKILL_UNLOCK
                        || new ResourceLocation("questown", "big_bedroom").equals(q.getWantedId())
        );
    }

    @Test
    void whenRawFoodLootNotComplete_phase2_5Skipped() {
        TownQuests quests = questsAfterHunterRawLootOutstanding();

        quests.postOnboardingBatchesIfDue(facts(quests, 3).build());

        assertFalse(
                hasCookJobChange(quests),
                "the cook batch waits for the raw food to be produced"
        );
    }

    @ParameterizedTest(name = "{0} villagers: {3}")
    @CsvSource({
            "1, false, 1, the cook batch waits for a second villager",
            "2, true, 2, a second villager can take the cook job",
            "3, true, 2, more villagers than the batch needs"
    })
    void withTheHunterDone_theCookBatchPosts_onceASecondVillagerCanTakeIt(
            int villagers,
            boolean expectsCook,
            int expectedJobChanges,
            String reason
    ) {
        TownQuests quests = questsAtPhase2_5();

        quests.postOnboardingBatchesIfDue(facts(quests, villagers).build());

        assertEquals(expectsCook, hasCookJobChange(quests), reason);
        assertEquals(expectedJobChanges, jobChangeCount(quests), reason);
    }

    // ===== Phase 2.5 → Phase 4 (Phase 3 is skipped when tutorial quests have null owners) =====

    @Test
    void withNoOnboardingFile_aNewFlagGetsNoQuests_sinceItHoldsTheStarters() {
        TownQuests quests = new TownQuests(Optional::empty);

        quests.postOnboardingStarters(TestTutorialTownView.builder().build());

        assertTrue(quests.questBatches.isEmpty());
    }

    @Test
    void whenMinerBeatDone_itIsNotPostedAgain() {
        // The miner lesson posts once.
        TownQuests quests = questsWithTwoJobChangesDone();
        TestTutorialTownView view = facts(quests, 3).build();

        quests.postOnboardingBatchesIfDue(view);
        quests.postOnboardingBatchesIfDue(view);

        ResourceLocation minerJob = JobID.toRL(new JobID("miner", "coal"));
        assertEquals(1, quests.questBatches.getAll().stream()
                .filter(q -> q.getType() == Quest.QuestType.JOB_CHANGE)
                .filter(q -> minerJob.equals(q.getWantedId()))
                .count(), "the miner beat is posted once");
    }

    @Test
    void whenTwoJobChangesDone_crafterQuestsAdded_tutorialCompleteTriggerFired() {
        TownQuests quests = questsWithTwoJobChangesDone();

        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(3)
                .build();

        TownQuests.Tutorial result = quests.addTutorialBatches(view);

        assertEquals(TownQuests.Tutorial.APPLIED, result);
        List<MCQuest> all = quests.questBatches.getAll();
        ResourceLocation crafterStick = JobID.toRL(new JobID("crafter", "stick"));
        ResourceLocation crafterBowl = JobID.toRL(new JobID("crafter", "bowl"));
        ResourceLocation craftingRoom = new ResourceLocation("questown", "crafting_room");

        assertTrue(all.stream().anyMatch(q ->
                crafterStick.equals(q.getWantedId()) && q.getType() == Quest.QuestType.JOB_CHANGE
        ));
        assertTrue(all.stream().anyMatch(q ->
                craftingRoom.equals(q.getWantedId()) && q.getType() == Quest.QuestType.ROOM
        ));
        assertTrue(all.stream().anyMatch(q ->
                crafterBowl.equals(q.getWantedId()) && q.getType() == Quest.QuestType.JOB_CHANGE
        ));
        assertTrue(view.getTriggersFired().contains(TutorialTrigger.Triggers.TutorialComplete));
    }

    @Test
    void beforeTheFork_addTutorialBatchesSkips_sinceOnboardingStillRuns() {
        TownQuests quests = questsAtPhase2_5();

        assertEquals(TownQuests.Tutorial.SKIPPED,
                quests.addTutorialBatches(facts(quests, 3).build()));
    }

    @Test
    void whileTheCookJobChangeIsOpen_theMinerBeatWaits() {
        TownQuests quests = questsAtPhase2_5();
        TestTutorialTownView view = facts(quests, 3).build();
        quests.postOnboardingBatchesIfDue(view);

        quests.postOnboardingBatchesIfDue(view);

        assertFalse(
                hasJobChange(
                        quests, OnboardingFilesOnDisk.onboardingMinerJob()
                ),
                "the cook's job change is still open"
        );
        assertEquals(2, jobChangeCount(quests), "the hunter's and the cook's");
    }

    private static long jobChangeCount(TownQuests quests) {
        return quests.questBatches.getAll().stream()
                .filter(q -> q.getType() == Quest.QuestType.JOB_CHANGE)
                .count();
    }

    // ===== Phase 5: Crafter Bowl → Supply Chain =====

    @Test
    void whenBowlJobDone_supplyChainAdded() {
        TownQuests quests = questsWithCrafterDone();

        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(3)
                .build();

        TownQuests.Tutorial result = quests.addTutorialBatches(view);

        assertEquals(TownQuests.Tutorial.APPLIED, result);
        List<MCQuest> all = quests.questBatches.getAll();
        assertTrue(all.stream().anyMatch(q -> q.getType() == Quest.QuestType.CONCURRENT_JOBS));
        ResourceLocation kitchenSmall = new ResourceLocation("questown", "kitchen_small");
        assertTrue(all.stream().anyMatch(q ->
                kitchenSmall.equals(q.getWantedId()) && q.getType() == Quest.QuestType.ROOM
        ));
    }

    @Test
    void whenBowlJobNotDone_noAdvance() {
        TownQuests quests = questsWithTwoJobChangesDone();

        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(3)
                .build();
        quests.addTutorialBatches(view);

        // Complete only crafter stick, not bowl
        ResourceLocation crafterStick = JobID.toRL(new JobID("crafter", "stick"));
        ResourceLocation craftingRoom = new ResourceLocation("questown", "crafting_room");
        quests.questBatches.markRecipeAsComplete(null, crafterStick);
        quests.questBatches.markRecipeAsComplete(null, craftingRoom);

        TownQuests.Tutorial result = quests.addTutorialBatches(view);
        assertEquals(TownQuests.Tutorial.SKIPPED, result);
    }

    private TownQuests questsAfterSupplyChain() {
        TownQuests quests = questsWithCrafterDone();

        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(3)
                .build();
        quests.addTutorialBatches(view);

        // Complete supply chain quests
        ResourceLocation concurrentJobs = new ResourceLocation("questown", "concurrent_jobs");
        ResourceLocation kitchenSmall = new ResourceLocation("questown", "kitchen_small");
        quests.questBatches.markRecipeAsComplete(null, concurrentJobs);
        quests.questBatches.markRecipeAsComplete(null, kitchenSmall);

        return quests;
    }

    @Test
    void whenSupplyChainDone_tutorialDone_secondJobTypeTriggerFired() {
        TownQuests quests = questsAfterSupplyChain();
        TestTutorialTownView view = TestTutorialTownView.builder()
                .villagerCount(3)
                .build();

        TownQuests.Tutorial result = quests.addTutorialBatches(view);

        assertEquals(TownQuests.Tutorial.DONE, result, "nothing after the supply chain (phase 7 cut)");
        assertTrue(view.getTriggersFired().contains(TutorialTrigger.Triggers.SecondJobType));
        ResourceLocation storeRoomMedium = new ResourceLocation("questown", "store_room_medium");
        assertEquals(1, quests.questBatches.getAll().stream().filter(q ->
                storeRoomMedium.equals(q.getWantedId()) && q.getType() == Quest.QuestType.ROOM
        ).count(), "exactly one Small Storeroom -> Storeroom upgrade quest");
    }

    // ===== Edge cases =====

    @Test
    void whenEmpty_returnsSkipped() {
        TownQuests quests = new TownQuests();
        TestTutorialTownView view = TestTutorialTownView.builder().build();

        TownQuests.Tutorial result = quests.addTutorialBatches(view);
        assertEquals(TownQuests.Tutorial.SKIPPED, result);
    }

    @Test
    void allPhaseNamesAreFromKnownConstants() {
        Set<String> knownPhaseNames = Set.of(
                TutorialTownView.PHASE_PATH,
                TutorialTownView.PHASE_PATH_ARRIVAL,
                TutorialTownView.PHASE_PATH_END,
                TutorialTownView.PHASE_NEW_JOB_ROOM,
                TutorialTownView.PHASE_4A,
                TutorialTownView.PHASE_4B,
                TutorialTownView.PHASE_5
        );

        TownQuests quests = questsAfterHunterGathererDone();
        TestTutorialTownView view = facts(quests, 2).build();
        quests.postOnboardingBatchesIfDue(view);

        List<String> collectedNames = view.getRewardPhaseNames();
        assertFalse(collectedNames.isEmpty(), "Should have collected at least one phase name");
        for (String name : collectedNames) {
            assertTrue(knownPhaseNames.contains(name),
                    "Phase name '" + name + "' is not in the known constants set");
        }
    }

    @Test
    void whenNewQuestsAdded_broadcastSent() {
        TownQuests quests = questsWithDayOneBatches();
        completeBasics(quests);
        TestTutorialTownView view = facts(quests, 2).build();

        quests.postOnboardingBatchesIfDue(view);

        assertFalse(view.getMessagesSent().isEmpty());
        assertTrue(view.getMessagesSent().get(0).contains("New quests"));
    }

    @Test
    void campfireBatch_isNotProceduralBatch() {
        // The campfire batch isn't a procedural batch, so it doesn't count toward the milestones.
        MCQuestBatch campfireBatch = new MCQuestBatch(null, null, new NoOpReward());
        campfireBatch.addNewQuest(null, SpecialQuests.CAMPFIRE);
        assertFalse(TownQuests.isProceduralBatch(campfireBatch));
    }

    private static final ResourceLocation VILLAGER_SNACK = new ResourceLocation("questown", "villager_snack");
    private static final ResourceLocation STORE_ROOM_MEDIUM = new ResourceLocation("questown", "store_room_medium");
    private static final ResourceLocation CRAFTING_ROOM = new ResourceLocation("questown", "crafting_room");

    /** Completes onboarding quests whose recipe a room contains, as {@code roomRecipeCreated} does. */
    private static void applySupersetCompletion(
            TownQuests quests,
            ResourceLocation... matchedRecipeIds
    ) {
        for (Quest quest : quests.getAll()) {
            if (quest.isOnboarding() && !quest.isComplete()) {
                ResourceLocation wanted = (ResourceLocation) quest.getWantedId();
                if (Set.of(matchedRecipeIds).contains(wanted)) {
                    quests.markQuestAsComplete(room(0, 0), wanted);
                }
            }
        }
    }

    private static boolean isComplete(
            TownQuests quests,
            ResourceLocation wanted
    ) {
        return quests.questBatches.getAll().stream()
                .filter(q -> wanted.equals(q.getWantedId()))
                .anyMatch(Quest::isComplete);
    }

    private TownQuests questsWithQuest(MCQuest q) {
        TownQuests quests = newTownQuests();
        MCQuestBatch.Inputs inputs = new MCQuestBatch.Inputs(q.getBatchUUID(), null);
        inputs.addNewQuest(q);
        quests.questBatches.add(inputs.withRewardUponCompletion(new NoOpReward()));
        return quests;
    }

    @Test
    void superset_onboardingSmallStoreroomQuest_completedByHugeStoreroom() {
        MCQuest smallQuest = MCQuest.standalone(null, null, SpecialQuests.STORE_ROOM_SMALL);
        smallQuest.setOnboarding(true);
        TownQuests quests = questsWithQuest(smallQuest);

        // A huge storeroom (many chests) matches small/medium/big/huge at once.
        applySupersetCompletion(quests,
                SpecialQuests.STORE_ROOM_SMALL, STORE_ROOM_MEDIUM,
                new ResourceLocation("questown", "store_room_big"),
                new ResourceLocation("questown", "store_room_huge"));

        assertTrue(isComplete(quests, SpecialQuests.STORE_ROOM_SMALL));
    }

    @Test
    void superset_randomSmallStoreroomQuest_notCompletedByHugeStoreroom() {
        MCQuest randomSmallQuest = MCQuest.standalone(null, null, SpecialQuests.STORE_ROOM_SMALL);
        TownQuests quests = questsWithQuest(randomSmallQuest);

        applySupersetCompletion(quests,
                SpecialQuests.STORE_ROOM_SMALL, STORE_ROOM_MEDIUM,
                new ResourceLocation("questown", "store_room_big"),
                new ResourceLocation("questown", "store_room_huge"));

        assertFalse(isComplete(quests, SpecialQuests.STORE_ROOM_SMALL));
    }

    @Test
    void superset_onboardingMediumUpgradeQuest_completedByHugeStoreroom() {
        MCQuest upgradeQuest = MCQuest.upgrade(null, null, SpecialQuests.STORE_ROOM_SMALL, STORE_ROOM_MEDIUM);
        upgradeQuest.setOnboarding(true);
        TownQuests quests = questsWithQuest(upgradeQuest);

        applySupersetCompletion(quests,
                SpecialQuests.STORE_ROOM_SMALL, STORE_ROOM_MEDIUM,
                new ResourceLocation("questown", "store_room_big"),
                new ResourceLocation("questown", "store_room_huge"));

        assertTrue(isComplete(quests, STORE_ROOM_MEDIUM));
    }

    @Test
    void superset_unmatchedOnboardingQuest_notCompleted() {
        MCQuest craftingQuest = MCQuest.standalone(null, null, CRAFTING_ROOM);
        craftingQuest.setOnboarding(true);
        TownQuests quests = questsWithQuest(craftingQuest);

        // The room is a storeroom; it does not match the crafting room recipe.
        applySupersetCompletion(quests,
                SpecialQuests.STORE_ROOM_SMALL, STORE_ROOM_MEDIUM,
                new ResourceLocation("questown", "store_room_big"),
                new ResourceLocation("questown", "store_room_huge"));

        assertFalse(isComplete(quests, CRAFTING_ROOM));
    }

}
