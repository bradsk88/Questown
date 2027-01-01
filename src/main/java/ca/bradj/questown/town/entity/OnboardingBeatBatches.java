package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.VillagerUUID;
import ca.bradj.questown.town.interfaces.TownInterface;
import ca.bradj.questown.town.quests.MCDelayedReward;
import ca.bradj.questown.town.quests.MCInstantReward;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCRewardList;
import ca.bradj.questown.town.quests.paths.OnboardingPaths;
import ca.bradj.questown.town.rewards.AddBasicsBatchReward;
import ca.bradj.questown.town.rewards.AddEmptyRoomBatchReward;
import ca.bradj.questown.town.rewards.CampfireReadyReward;
import ca.bradj.questown.town.rewards.GrantBlockOfProgressReward;
import ca.bradj.questown.town.rewards.PostFirstWorkRequestQuestReward;
import ca.bradj.questown.town.rewards.SpawnVisitorReward;
import ca.bradj.questown.town.special.SpecialQuests;

import java.util.UUID;

/**
 * The first day's onboarding beats as Java builds them, each tagged with
 * its onboarding.json batch.
 */
final class OnboardingBeatBatches {

    static final String EMPTY_ROOM_MESSAGE =
            "New quest is available: build a small room and register its"
                    + " door.";
    static final String NEW_QUESTS_NOTICE =
            "New quests are available! Right-click the town flag to see"
                    + " them.";

    private OnboardingBeatBatches() {
    }

    static MCQuestBatch campfire(TownInterface town) {
        MCQuestBatch fireQuest = new MCQuestBatch(
                null, null,
                new MCInstantReward(town, new CampfireReadyReward(town))
        );
        fireQuest.addNewQuest(null, SpecialQuests.CAMPFIRE);
        tag(fireQuest, OnboardingPaths.CAMPFIRE_BATCH);
        return fireQuest;
    }

    static MCQuestBatch gate(TownInterface town) {
        UUID gateUUID = UUID.randomUUID();
        MCQuestBatch.Inputs gate = new MCQuestBatch.Inputs(gateUUID, null);
        MCQuest gateQuest = MCQuest.standalone(
                gateUUID, null, SpecialQuests.TOWN_GATE
        );
        gateQuest.setFlavorText(
                "Craft a welcome mat and place it at your town's gate.");
        gate.addNewQuest(gateQuest);
        MCQuestBatch gateBatch = gate.withRewardUponCompletion(
                gateReward(town)
        );
        TownQuests.markOnboarding(gateBatch);
        tag(gateBatch, OnboardingPaths.GATE_BATCH);
        return gateBatch;
    }

    private static MCRewardList gateReward(TownInterface town) {
        return new MCRewardList(
                town,
                new MCDelayedReward(
                        town, new SpawnVisitorReward(town, VillagerUUID.random())
                ),
                new MCInstantReward(town, new AddEmptyRoomBatchReward(town))
        );
    }

    /**
     * One room quest any room with a registered door completes. Its reward
     * is the basics batch.
     */
    static MCQuestBatch emptyRoom(TownInterface t) {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs q = new MCQuestBatch.Inputs(batchUUID, null);
        MCQuest emptyRoomQuest = MCQuest.standalone(
                batchUUID, null, SpecialQuests.EMPTY_ROOM
        );
        emptyRoomQuest.setFlavorText(
                "Build a room: four walls and a door. Use your town wand to"
                        + " register the door.");
        q.addNewQuest(emptyRoomQuest);
        MCQuestBatch qb = q.withRewardUponCompletion(
                new MCInstantReward(t, new AddBasicsBatchReward(t)));
        TownQuests.markOnboarding(qb);
        tag(qb, OnboardingPaths.EMPTY_ROOM_BATCH);
        return qb;
    }

    /**
     * The job board and the storeroom. Its reward brings the second
     * villager and the next batch.
     */
    static MCQuestBatch basics(TownInterface t, TutorialTownView view) {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs q = new MCQuestBatch.Inputs(batchUUID, null);
        q.addNewQuest(MCQuest.standalone(
                batchUUID, null, SpecialQuests.JOB_BOARD
        ));
        MCQuest storeRoomQuest = MCQuest.standalone(
                batchUUID, null, SpecialQuests.STORE_ROOM_SMALL
        );
        storeRoomQuest.setFlavorText(
                "Place a chest in a room with a wand-registered door.");
        q.addNewQuest(storeRoomQuest);
        MCQuestBatch qb = q.withRewardUponCompletion(basicsReward(t, view));
        TownQuests.markOnboarding(qb);
        tag(qb, OnboardingPaths.BASICS_BATCH);
        return qb;
    }

    /** The kickoff, then day 2's first-work-request quest. */
    private static MCRewardList basicsReward(
            TownInterface t,
            TutorialTownView view
    ) {
        return new MCRewardList(
                t,
                view.makeReward(TutorialTownView.PHASE_KICKOFF),
                new MCInstantReward(t, new PostFirstWorkRequestQuestReward(t))
        );
    }

    /**
     * Day 2's "post your first work request" quest. It completes when the
     * player posts a request; automatic requests don't count. Its reward
     * is a Block of Progress.
     */
    static MCQuestBatch firstWorkRequest(TownInterface t) {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs q = new MCQuestBatch.Inputs(batchUUID, null);
        q.addNewQuest(MCQuest.firstWorkRequest(batchUUID, null));
        MCQuestBatch qb = q.withRewardUponCompletion(
                new MCInstantReward(t, new GrantBlockOfProgressReward(t, 1)));
        tag(qb, OnboardingPaths.FIRST_WORK_REQUEST_BATCH);
        return qb;
    }

    /**
     * Tags every quest of a Java-built beat with its onboarding.json
     * batch, so a beat posted by Java counts as posted and done for the
     * file's {@code opens_after} and {@code quests_done}.
     */
    static void tag(MCQuestBatch batch, String batchId) {
        String batchTag = OnboardingPaths.batchTag(batchId);
        batch.getAll().forEach(q -> q.setPathBatch(batchTag));
    }
}
