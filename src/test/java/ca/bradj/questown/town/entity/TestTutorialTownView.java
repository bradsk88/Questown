package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.quests.MCReward;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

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
    private java.util.Set<String> villagerRoots;
    private boolean tutorialBopGranted;
    private int bopGranted;
    private final List<String> messagesSent = new ArrayList<>();
    private final List<TutorialTrigger.Triggers> triggersFired = new ArrayList<>();
    private final List<String> rewardPhaseNames = new ArrayList<>();
    private ResourceLocation roomForJob;
    private final List<JobID> revealedSkills = new ArrayList<>();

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
    public boolean anyVillagerOnRoot(String rootId) {
        return villagerRoots.contains(rootId);
    }

    @Override
    public boolean tutorialBopGranted() {
        return tutorialBopGranted;
    }

    @Override
    public void grantBop(int amount) {
        bopGranted += amount;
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
        return new NoOpReward();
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

    static final UUID FIRST_PLAYER = UUID.randomUUID();

    private List<UUID> playersNearFlag = List.of(FIRST_PLAYER);
    private final Set<UUID> comingSoonSeenBy = new HashSet<>();
    private final List<UUID> comingSoonShownTo = new ArrayList<>();

    @Override
    public Collection<UUID> playersNearFlag() {
        return playersNearFlag;
    }

    @Override
    public boolean markPathsComingSoonSeen(UUID player) {
        return comingSoonSeenBy.add(player);
    }

    @Override
    public void showPathsComingSoon(UUID player) {
        comingSoonShownTo.add(player);
    }

    void setPlayersNearFlag(UUID... players) {
        this.playersNearFlag = List.of(players);
    }

    List<UUID> getComingSoonShownTo() {
        return comingSoonShownTo;
    }

    static class Builder {
        private int villagerCount = 1;
        private java.util.Set<String> villagerRoots = java.util.Set.of();
        private boolean tutorialBopGranted = false;
        private ResourceLocation roomForJob = new ResourceLocation("questown", "farm");

        Builder villagerCount(int count) {
            this.villagerCount = count;
            return this;
        }

        Builder villagerRoots(String... roots) {
            this.villagerRoots = java.util.Set.of(roots);
            return this;
        }

        Builder tutorialBopGranted(boolean granted) {
            this.tutorialBopGranted = granted;
            return this;
        }


        Builder roomForJob(ResourceLocation room) {
            this.roomForJob = room;
            return this;
        }

        TestTutorialTownView build() {
            TestTutorialTownView view = new TestTutorialTownView();
            view.villagerCount = villagerCount;
            view.villagerRoots = villagerRoots;
            view.tutorialBopGranted = tutorialBopGranted;
            view.roomForJob = roomForJob;
            return view;
        }
    }
}
