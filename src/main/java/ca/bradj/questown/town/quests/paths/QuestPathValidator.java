package ca.bradj.questown.town.quests.paths;

import ca.bradj.questown.core.advancements.TutorialTrigger;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The structural rules a path file must pass before it loads. */
public final class QuestPathValidator {

    private static final Set<QuestPath.Kind> NAMES_A_JOB = EnumSet.of(
            QuestPath.Kind.JOB_CHANGE,
            QuestPath.Kind.ROOM_FOR_JOB
    );

    /** The one work request onboarding asks for: the town's first. */
    private static final String FIRST_WORK_REQUEST = "first";

    private QuestPathValidator() {
    }

    public static List<String> errors(QuestPath path) {
        List<String> errors = new ArrayList<>();
        Map<String, QuestPath.Batch> byId = new HashMap<>();
        for (QuestPath.Batch b : path.batches()) {
            if (byId.put(b.id(), b) != null) {
                errors.add(path.id() + ": duplicate batch id " + b.id());
            }
            if (b.quests().isEmpty()) {
                errors.add(path.batchTag(b) + ": no quests");
            }
            for (QuestPath.Step s : b.quests()) {
                errors.addAll(stepErrors(path.batchTag(b), s));
            }
        }
        if (path.batches().stream().noneMatch(QuestPath.Batch::isStarter)) {
            errors.add(path.id() + ": no starter batch (one with no opens_after)");
        }
        for (QuestPath.Batch b : path.batches()) {
            for (String after : b.opensAfter()) {
                if (!byId.containsKey(after)) {
                    errors.add(path.batchTag(b) + ": opens_after names unknown batch " + after);
                }
            }
        }
        for (QuestPath.Batch b : path.batches()) {
            if (reachesItself(b.id(), b.id(), byId, new HashSet<>())) {
                errors.add(path.batchTag(b) + ": opens_after cycle");
            }
        }
        for (QuestPath.Batch b : path.batches()) {
            errors.addAll(batchConditionErrors(path.batchTag(b), b, byId));
            errors.addAll(outcomeErrors(path.batchTag(b), b));
        }
        return errors;
    }

    private static List<String> outcomeErrors(
            String where,
            QuestPath.Batch batch
    ) {
        List<String> errors = new ArrayList<>(
                rewardErrors(where, batch)
        );
        OnPost onPost = batch.onPost();
        if (onPost.blocksOfProgress() < 0) {
            errors.add(where + ": on_post grant_bop is below 0");
        }
        onPost.triggers().stream()
                .filter(id -> TutorialTrigger.Triggers.fromId(id).isEmpty())
                .forEach(id -> errors.add(where + ": unknown trigger " + id));
        onPost.message().filter(String::isBlank)
                .ifPresent(m -> errors.add(where + ": blank on_post message"));
        onPost.pathToast().filter(t -> !t.icon().contains(":"))
                .ifPresent(t -> errors.add(where + ": path_toast icon wants"
                        + " a namespaced item id, got " + t.icon()));
        return errors;
    }

    /** An arrival's own reward must bring the villager it provisions. */
    private static List<String> rewardErrors(
            String where,
            QuestPath.Batch batch
    ) {
        if (batch.reward().isEmpty()) {
            return List.of();
        }
        BatchReward reward = batch.reward().get();
        List<String> errors = new ArrayList<>();
        if (reward.blocksOfProgress() < 0) {
            errors.add(where + ": reward grant_bop is below 0");
        }
        if (batch.arrival() && !reward.visitorNextMorning()) {
            errors.add(where + ": an arrival's reward needs a visitor");
        }
        return errors;
    }

    private static List<String> batchConditionErrors(
            String where,
            QuestPath.Batch batch,
            Map<String, QuestPath.Batch> byId
    ) {
        List<String> errors = new ArrayList<>(
                conditionErrors(where, batch, batch.when(), byId)
        );
        for (QuestPath.Step s : batch.quests()) {
            errors.addAll(conditionErrors(where, batch, s.when(), byId));
        }
        boolean everyQuestConditional = batch.quests().stream()
                .noneMatch(s -> PathConditions.ALWAYS.equals(s.when()));
        if (!batch.quests().isEmpty() && everyQuestConditional) {
            errors.add(where + ": every quest has a \"when\", so the"
                    + " batch could post with no quests");
        }
        return errors;
    }

    private static List<String> conditionErrors(
            String where,
            QuestPath.Batch own,
            PathConditions when,
            Map<String, QuestPath.Batch> byId
    ) {
        List<String> errors = new ArrayList<>();
        if (when.villagersAtLeast() < 0 || when.bedsShortAtLeast() < 0) {
            errors.add(where + ": a \"when\" count is below 0");
        }
        when.villagerOnRoot()
                .filter(r -> r.isBlank() || r.contains("/"))
                .ifPresent(r -> errors.add(where + ": villager_on_root"
                        + " wants a job root, got " + r));
        for (QuestPath.QuestRef ref : when.questsDone()) {
            questRefError(own, ref, byId)
                    .ifPresent(e -> errors.add(where + ": " + e));
        }
        return errors;
    }

    /**
     * A quest waited on must be in another batch of the path, or the
     * wait could never end.
     */
    private static Optional<String> questRefError(
            QuestPath.Batch own,
            QuestPath.QuestRef ref,
            Map<String, QuestPath.Batch> byId
    ) {
        if (own.id().equals(ref.batch())) {
            return Optional.of("quests_done names its own batch");
        }
        QuestPath.Batch named = byId.get(ref.batch());
        if (named == null) {
            return Optional.of("quests_done names unknown batch "
                    + ref.batch());
        }
        if (named.quests().stream().noneMatch(s -> sameQuest(s, ref))) {
            return Optional.of("quests_done: batch " + ref.batch()
                    + " has no " + ref.quest().kind() + " "
                    + ref.quest().id());
        }
        return Optional.empty();
    }

    private static boolean sameQuest(QuestPath.Step s, QuestPath.QuestRef r) {
        return s.kind() == r.quest().kind() && s.id().equals(r.quest().id());
    }

    private static List<String> stepErrors(String where, QuestPath.Step s) {
        List<String> errors = new ArrayList<>();
        if (s.count() < 1) {
            errors.add(where + ": count must be at least 1 for " + s.id());
        }
        jobIdError(s).ifPresent(e -> errors.add(where + ": " + e));
        fromError(s).ifPresent(e -> errors.add(where + ": " + e));
        if (s.flavorText().filter(String::isBlank).isPresent()) {
            errors.add(where + ": blank flavor_text for " + s.id());
        }
        return errors;
    }

    private static Optional<String> jobIdError(QuestPath.Step s) {
        int parts = s.id().split("/").length;
        if (NAMES_A_JOB.contains(s.kind()) && parts != 2) {
            return Optional.of(s.kind() + " wants a root/job id, got "
                    + s.id());
        }
        if (s.kind() == QuestPath.Kind.SKILL && parts > 2) {
            return Optional.of("SKILL wants a root or root/job id, got "
                    + s.id());
        }
        if (s.kind() == QuestPath.Kind.LEVEL && parts != 1) {
            return Optional.of("LEVEL wants a job root, got " + s.id());
        }
        if (s.kind() == QuestPath.Kind.WORK_REQUEST
                && !FIRST_WORK_REQUEST.equals(s.id())) {
            return Optional.of("work_request wants \"" + FIRST_WORK_REQUEST
                    + "\", got " + s.id());
        }
        return Optional.empty();
    }

    /** Only an upgrade names the room it is built up from. */
    private static Optional<String> fromError(QuestPath.Step s) {
        boolean upgrade = s.kind() == QuestPath.Kind.UPGRADE;
        if (upgrade && s.from().isEmpty()) {
            return Optional.of("upgrade " + s.id() + " needs \"from\"");
        }
        if (!upgrade && s.from().isPresent()) {
            return Optional.of("\"from\" is only for an upgrade, on "
                    + s.id());
        }
        return Optional.empty();
    }

    private static boolean reachesItself(String start, String at, Map<String, QuestPath.Batch> byId, Set<String> seen) {
        QuestPath.Batch b = byId.get(at);
        if (b == null || !seen.add(at)) {
            return false;
        }
        for (String after : b.opensAfter()) {
            if (after.equals(start) || reachesItself(start, after, byId, seen)) {
                return true;
            }
        }
        return false;
    }
}
