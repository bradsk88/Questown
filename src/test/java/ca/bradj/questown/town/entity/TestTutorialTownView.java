package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCQuestBatches;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.paths.BatchReward;
import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

class TestTutorialTownView implements TutorialTownView {

    // Tutorial tests leave batches as built; ArrivalProvisionsTest covers the provisioning.
    @Override
    public void provisionArrival(
            ca.bradj.questown.town.quests.MCReward reward,
            java.util.Collection<net.minecraft.resources.ResourceLocation> wanted,
            java.util.function.Consumer<net.minecraft.resources.ResourceLocation> addRoomQuest
    ) {
    }

    private int villagerCount;
    private int bedroomQuestsNeeded;
    private java.util.Set<String> villagerRoots;
    private java.util.Set<QuestPath.QuestRef> questsDone;
    /** Answers {@link #questDone} from a town's own quests too. */
    private boolean tutorialBopGranted;
    private Predicate<QuestPath.QuestRef> questsDoneInTown = ref -> false;
    private int bopGranted;
    private final List<String> messagesSent = new ArrayList<>();
    private final List<TutorialTrigger.Triggers> triggersFired = new ArrayList<>();
    private final List<String> rewardPhaseNames = new ArrayList<>();
    private final List<BatchReward> batchRewards = new ArrayList<>();
    private ResourceLocation roomForJob;
    private final List<JobID> revealedSkills = new ArrayList<>();
    private RewardSource rewards = NO_OP_REWARDS;

    /** Where a test view's rewards come from. */
    private interface RewardSource {
        MCReward forPhase(String phaseName);

        MCReward forBatch(BatchReward reward);
    }

    private static final RewardSource NO_OP_REWARDS = new RewardSource() {
        @Override
        public MCReward forPhase(String phaseName) {
            return new NoOpReward();
        }

        @Override
        public MCReward forBatch(BatchReward reward) {
            return new NoOpReward();
        }
    };

    /** The game's rewards, made by {@code game}. */
    private static RewardSource gameRewards(TutorialTownView game) {
        return new RewardSource() {
            @Override
            public MCReward forPhase(String phaseName) {
                return game.makeReward(phaseName);
            }

            @Override
            public MCReward forBatch(BatchReward reward) {
                return game.makeReward(reward);
            }
        };
    }

    @Override
    public void revealSkill(JobID skill) {
        revealedSkills.add(skill);
    }

    List<JobID> getRevealedSkills() {
        return revealedSkills;
    }

    private TestTutorialTownView() {
    }

    static Builder builder() {
        return new Builder();
    }

    @Override
    public int villagerCount() {
        return villagerCount;
    }

    @Override
    public int bedroomQuestsNeeded() {
        return bedroomQuestsNeeded;
    }

    @Override
    public boolean anyVillagerOnRoot(String rootId) {
        return villagerRoots.contains(rootId);
    }

    @Override
    public boolean questDone(QuestPath.QuestRef ref) {
        if (questsDone.contains(ref)) {
            return true;
        }
        return questsDoneInTown.test(ref);
    }

    @Override
    public void grantBop(int amount) {
        bopGranted += amount;
    }

    @Override
    public boolean tutorialBopGranted() {
        return tutorialBopGranted;
    }

    @Override
    public void markTutorialBopGranted() {
        tutorialBopGranted = true;
    }

    @Override
    public void broadcastMessage(String message) {
        messagesSent.add(message);
    }

    @Override
    public void broadcastTutorialToast(String titleKey, String descriptionKey) {
        messagesSent.add(titleKey + ":" + descriptionKey);
    }

    @Override
    public void broadcastPathStartedToast(String nameKey, ResourceLocation iconItem) {
        messagesSent.add("path_started:" + nameKey + ":" + iconItem);
    }

    @Override
    public void fireTutorialTrigger(TutorialTrigger.Triggers trigger) {
        triggersFired.add(trigger);
    }


    @Override
    public ResourceLocation getRoomForJob(JobID job) {
        return roomForJob;
    }

    @Override
    public MCReward makeReward(String phaseName) {
        rewardPhaseNames.add(phaseName);
        return rewards.forPhase(phaseName);
    }

    @Override
    public MCReward makeReward(BatchReward reward) {
        batchRewards.add(reward);
        return rewards.forBatch(reward);
    }

    List<BatchReward> getBatchRewards() {
        return List.copyOf(batchRewards);
    }

    List<String> getMessagesSent() {
        return messagesSent;
    }

    List<TutorialTrigger.Triggers> getTriggersFired() {
        return triggersFired;
    }

    int getBopGranted() {
        return bopGranted;
    }

    List<String> getRewardPhaseNames() {
        return rewardPhaseNames;
    }

    private int comingSoonOffers;

    @Override
    public void showPathsComingSoonToNewPlayers() {
        comingSoonOffers++;
    }

    int getComingSoonOffers() {
        return comingSoonOffers;
    }

    static class Builder {
        private int villagerCount = 1;
        private int bedroomQuestsNeeded = 1;
        private java.util.Set<String> villagerRoots = java.util.Set.of();
        private java.util.Set<QuestPath.QuestRef> questsDone =
                java.util.Set.of();
        private boolean tutorialBopGranted = false;
        private Optional<TownQuests> questsDoneIn = Optional.empty();
        private ResourceLocation roomForJob = new ResourceLocation("questown", "farm");
        private boolean realRewards = false;

        Builder villagerCount(int count) {
            this.villagerCount = count;
            return this;
        }

        Builder bedroomQuestsNeeded(int needed) {
            this.bedroomQuestsNeeded = needed;
            return this;
        }

        Builder villagerRoots(String... roots) {
            this.villagerRoots = java.util.Set.of(roots);
            return this;
        }

        Builder questsDone(QuestPath.QuestRef... refs) {
            this.questsDone = java.util.Set.of(refs);
            return this;
        }

        Builder tutorialBopGranted(boolean granted) {
            this.tutorialBopGranted = granted;
            return this;
        }

        /** Answers {@code quests_done} from {@code town}'s quests too. */
        Builder questsDoneIn(TownQuests town) {
            this.questsDoneIn = Optional.of(town);
            return this;
        }


        /** The game's rewards, built with no town behind them. */
        Builder realRewards() {
            this.realRewards = true;
            return this;
        }

        Builder roomForJob(ResourceLocation room) {
            this.roomForJob = room;
            return this;
        }

        TestTutorialTownView build() {
            TestTutorialTownView view = new TestTutorialTownView();
            view.villagerCount = villagerCount;
            view.bedroomQuestsNeeded = bedroomQuestsNeeded;
            view.villagerRoots = villagerRoots;
            view.questsDone = questsDone;
            view.tutorialBopGranted = tutorialBopGranted;
            questsDoneIn.ifPresent(town -> view.questsDoneInTown =
                    ref -> PathBatches.isDone(
                            view::getRoomForJob, town.questBatches.getAll(), ref
                    ));
            view.roomForJob = roomForJob;
            if (realRewards) {
                view.rewards = gameRewards(TownFlagTutorialAdapter.from(
                        null, new MCQuestBatches(MCQuestBatch::new)
                ));
            }
            return view;
        }
    }
}
