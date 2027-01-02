package ca.bradj.questown.town.quests.paths;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The rules a path file's {@code when} conditions must pass. */
final class PathConditionsValidator {

    private PathConditionsValidator() {
    }

    static List<String> errors(
            QuestPath path,
            QuestPath.Batch batch,
            Map<String, QuestPath.Batch> byId
    ) {
        List<String> errors = new ArrayList<>(
                conditionErrors(path, batch, batch.when(), byId)
        );
        for (QuestPath.Step s : batch.quests()) {
            errors.addAll(conditionErrors(path, batch, s.when(), byId));
        }
        couldPostEmptyError(path, batch).ifPresent(errors::add);
        return errors;
    }

    private static Optional<String> couldPostEmptyError(
            QuestPath path,
            QuestPath.Batch batch
    ) {
        boolean everyQuestConditional = batch.quests().stream()
                .noneMatch(s -> PathConditions.ALWAYS.equals(s.when()));
        if (batch.quests().isEmpty() || !everyQuestConditional) {
            return Optional.empty();
        }
        return Optional.of(path.batchTag(batch) + ": every quest has a"
                + " \"when\", so the batch could post with no quests");
    }

    private static List<String> conditionErrors(
            QuestPath path,
            QuestPath.Batch own,
            PathConditions when,
            Map<String, QuestPath.Batch> byId
    ) {
        String where = path.batchTag(own);
        List<String> errors = new ArrayList<>();
        if (when.villagersAtLeast() < 0) {
            errors.add(where + ": villagers_at_least is below 0");
        }
        if (when.bedsShortAtLeast() < 0) {
            errors.add(where + ": beds_short_at_least is below 0");
        }
        when.villagerOnRoot()
                .filter(r -> r.isBlank() || r.contains("/"))
                .ifPresent(r -> errors.add(where + ": villager_on_root"
                        + " wants a job root, got " + r));
        for (QuestPath.QuestRef ref : when.questsDone()) {
            questRefError(path, own, ref, byId)
                    .ifPresent(e -> errors.add(where + ": " + e));
        }
        return errors;
    }

    /**
     * A quest waited on must be in another batch of the same path, or the
     * wait could never end.
     */
    private static Optional<String> questRefError(
            QuestPath path,
            QuestPath.Batch own,
            QuestPath.QuestRef ref,
            Map<String, QuestPath.Batch> byId
    ) {
        if (!path.id().equals(ref.pathId())) {
            return Optional.of("quests_done names path " + ref.pathId());
        }
        if (own.id().equals(ref.batchId())) {
            return Optional.of("quests_done names its own batch");
        }
        QuestPath.Batch named = byId.get(ref.batchId());
        if (named == null) {
            return Optional.of(
                    "quests_done names unknown batch " + ref.batchId()
            );
        }
        return missingQuestError(named, ref);
    }

    private static Optional<String> missingQuestError(
            QuestPath.Batch named,
            QuestPath.QuestRef ref
    ) {
        if (named.quests().stream().anyMatch(s -> asksTheSame(s, ref))) {
            return Optional.empty();
        }
        QuestPath.Step q = ref.quest();
        return Optional.of("quests_done: batch " + ref.batchId()
                + " has no " + QuestPathParser.keyOf(q.kind()) + " " + q.id()
                + " with the count, level and from this entry names");
    }

    /**
     * A ref names its quest as the batch asks for it: the count holds a
     * level quest's level, and an upgrade is known by where it starts.
     */
    private static boolean asksTheSame(
            QuestPath.Step s,
            QuestPath.QuestRef ref
    ) {
        QuestPath.Step q = ref.quest();
        return s.kind() == q.kind()
                && s.id().equals(q.id())
                && s.count() == q.count()
                && s.from().equals(q.from());
    }
}
