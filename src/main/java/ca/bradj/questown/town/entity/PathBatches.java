package ca.bradj.questown.town.entity;

import ca.bradj.questown.core.advancements.TutorialTrigger;
import ca.bradj.questown.jobs.JobID;
import ca.bradj.questown.town.SchoolQuests;
import ca.bradj.questown.town.quests.MCQuest;
import ca.bradj.questown.town.quests.MCQuestBatch;
import ca.bradj.questown.town.quests.MCReward;
import ca.bradj.questown.town.quests.paths.OnPost;
import ca.bradj.questown.town.quests.paths.QuestPath;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Turns a path-format batch (a curated path's or an onboarding beat's)
 * into a quest batch.
 */
final class PathBatches {

    private PathBatches() {
    }

    /**
     * The batch's quests in file order, each job change led by its school
     * quest unless the town already has one.
     */
    static MCQuestBatch build(
            TutorialTownView view,
            QuestPath.Batch batch,
            MCReward reward,
            boolean schoolQuestPosted
    ) {
        UUID batchUUID = UUID.randomUUID();
        MCQuestBatch.Inputs q = new MCQuestBatch.Inputs(batchUUID, null);
        for (QuestPath.Step s : questsToPost(view, batch)) {
            if (s.kind() == QuestPath.Kind.JOB_CHANGE) {
                SchoolQuests.schoolFirst(batchUUID, job(s), schoolQuestPosted)
                        .ifPresent(q::addNewQuest);
            }
            q.addNewQuest(quest(view, batchUUID, s));
        }
        return q.withRewardUponCompletion(reward);
    }

    private static List<QuestPath.Step> questsToPost(
            TutorialTownView view,
            QuestPath.Batch batch
    ) {
        return batch.quests().stream()
                .filter(s -> s.when().metBy(view))
                .toList();
    }

    /**
     * Whether {@code quests} hold {@code ref}'s quest, complete, in the
     * batch it names.
     */
    static boolean isDone(
            TutorialTownView view,
            Collection<MCQuest> quests,
            QuestPath.QuestRef ref
    ) {
        return quests.stream()
                .filter(q -> q.pathBatch().equals(Optional.of(ref.batchTag())))
                .filter(MCQuest::isComplete)
                .anyMatch(q -> isQuestFor(view, ref.quest(), q));
    }

    private static boolean isQuestFor(
            TutorialTownView view,
            QuestPath.Step s,
            MCQuest quest
    ) {
        MCQuest asked = questWithDefaultFlavorText(
                view, quest.getBatchUUID(), s
        );
        return asked.getType() == quest.getType()
                && asked.getWantedId().equals(quest.getWantedId());
    }

    /**
     * The job of the batch's job change. Empty unless the batch holds
     * exactly one, so no job change is silently dropped.
     */
    static Optional<JobID> onlyJobChangedTo(QuestPath.Batch batch) {
        List<JobID> jobs = batch.quests().stream()
                .filter(s -> s.kind() == QuestPath.Kind.JOB_CHANGE)
                .map(PathBatches::job)
                .toList();
        if (jobs.size() != 1) {
            return Optional.empty();
        }
        return Optional.of(jobs.get(0));
    }

    static void revealSkills(TutorialTownView view, QuestPath.Batch batch) {
        batch.quests().stream()
                .filter(QuestPath.Step::namesOneSkill)
                .forEach(s -> view.revealSkill(job(s)));
    }

    /**
     * The batch's own {@code reward}, else the reward of its place in a
     * curated path ({@link #curatedRewardPhase}).
     */
    static MCReward reward(
            TutorialTownView view,
            QuestPath path,
            QuestPath.Batch batch
    ) {
        return ownRewardOr(view, batch, curatedRewardPhase(path, batch));
    }

    /** The batch's own {@code reward}, else {@code phaseName}'s. */
    static MCReward ownRewardOr(
            TutorialTownView view,
            QuestPath.Batch batch,
            String phaseName
    ) {
        return batch.reward()
                .map(view::makeReward)
                .orElseGet(() -> view.makeReward(phaseName));
    }

    static void runOnPost(TutorialTownView view, OnPost onPost) {
        onPost.triggers().stream()
                .map(PathBatches::validatedTrigger)
                .forEach(view::fireTutorialTrigger);
        onPost.pathToast().ifPresent(t -> view.broadcastPathStartedToast(
                t.nameKey(), new ResourceLocation(t.icon())
        ));
        onPost.message().ifPresent(view::broadcastMessage);
        if (onPost.blocksOfProgress() > 0) {
            view.grantBop(onPost.blocksOfProgress());
        }
    }

    /** A trigger id that QuestPathValidator has already checked. */
    private static TutorialTrigger.Triggers validatedTrigger(String id) {
        return TutorialTrigger.Triggers.fromId(id).orElseThrow(
                () -> new IllegalStateException("unvalidated trigger " + id)
        );
    }

    /**
     * The last batch asks for the next procedural batch, which waits until
     * the path is finished.
     */
    private static String curatedRewardPhase(
            QuestPath path,
            QuestPath.Batch batch
    ) {
        if (path.isLast(batch)) {
            return TutorialTownView.PHASE_PATH_END;
        }
        if (batch.arrival()) {
            return TutorialTownView.PHASE_PATH_ARRIVAL;
        }
        return TutorialTownView.PHASE_PATH;
    }

    private static MCQuest quest(
            TutorialTownView view,
            UUID batchUUID,
            QuestPath.Step s
    ) {
        MCQuest quest = questWithDefaultFlavorText(view, batchUUID, s);
        s.flavorText().ifPresent(quest::setFlavorText);
        return quest;
    }

    private static MCQuest questWithDefaultFlavorText(
            TutorialTownView view,
            UUID batchUUID,
            QuestPath.Step s
    ) {
        return switch (s.kind()) {
            case ROOM -> MCQuest.standalone(batchUUID, null, location(s));
            case ROOM_FOR_JOB -> roomForJob(view, batchUUID, job(s));
            case UPGRADE -> MCQuest.upgrade(
                    batchUUID, null, upgradedFrom(s), location(s)
            );
            case JOB_CHANGE -> jobChange(batchUUID, job(s));
            case ITEM -> MCQuest.item(batchUUID, null, location(s), s.count());
            case LOOT -> MCQuest.loot(batchUUID, null, location(s), s.count());
            case SKILL -> skillUnlock(batchUUID, s);
            case LEVEL -> MCQuest.villagerLevel(
                    batchUUID, null, s.id(), s.count()
            );
            case WORK_REQUEST -> MCQuest.firstWorkRequest(batchUUID, null);
        };
    }

    private static MCQuest skillUnlock(UUID batchUUID, QuestPath.Step s) {
        if (s.namesOneSkill()) {
            return MCQuest.namedSkillUnlock(batchUUID, null, job(s));
        }
        return MCQuest.skillUnlock(batchUUID, null, s.id());
    }

    private static ResourceLocation upgradedFrom(QuestPath.Step s) {
        return new ResourceLocation(s.from().orElseThrow());
    }

    private static MCQuest roomForJob(
            TutorialTownView view,
            UUID batchUUID,
            JobID job
    ) {
        return MCQuest.standalone(batchUUID, null, view.getRoomForJob(job));
    }

    private static MCQuest jobChange(UUID batchUUID, JobID job) {
        MCQuest quest = MCQuest.jobChange(batchUUID, null, job);
        quest.setFlavorText(SchoolQuests.jobChangeFlavorText(job));
        return quest;
    }

    private static ResourceLocation location(QuestPath.Step s) {
        return new ResourceLocation(s.id());
    }

    private static JobID job(QuestPath.Step s) {
        String[] parts = s.id().split("/");
        return new JobID(parts[0], parts[1]);
    }
}
