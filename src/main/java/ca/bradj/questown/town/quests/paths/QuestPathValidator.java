package ca.bradj.questown.town.quests.paths;

import net.minecraft.resources.ResourceLocation;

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
        Map<String, QuestPath.Batch> byId = batchesById(path);
        List<String> errors = new ArrayList<>(batchShapeErrors(path));
        if (path.batches().stream().noneMatch(QuestPath.Batch::isStarter)) {
            errors.add(path.id()
                    + ": no starter batch (one with no opens_after)");
        }
        errors.addAll(opensAfterErrors(path, byId));
        for (QuestPath.Batch b : path.batches()) {
            errors.addAll(PathConditionsValidator.errors(path, b, byId));
        }
        return errors;
    }

    /** A duplicate id maps to its last batch. */
    private static Map<String, QuestPath.Batch> batchesById(QuestPath path) {
        Map<String, QuestPath.Batch> byId = new HashMap<>();
        path.batches().forEach(b -> byId.put(b.id(), b));
        return byId;
    }

    private static List<String> batchShapeErrors(QuestPath path) {
        List<String> errors = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (QuestPath.Batch b : path.batches()) {
            if (!seen.add(b.id())) {
                errors.add(path.id() + ": duplicate batch id " + b.id());
            }
            if (b.quests().isEmpty()) {
                errors.add(path.batchTag(b) + ": no quests");
            }
            for (QuestPath.Step s : b.quests()) {
                errors.addAll(stepErrors(path.batchTag(b), s));
            }
        }
        return errors;
    }

    private static List<String> opensAfterErrors(
            QuestPath path,
            Map<String, QuestPath.Batch> byId
    ) {
        List<String> errors = new ArrayList<>();
        for (QuestPath.Batch b : path.batches()) {
            for (String after : b.opensAfter()) {
                if (!byId.containsKey(after)) {
                    errors.add(path.batchTag(b)
                            + ": opens_after names unknown batch " + after);
                }
            }
            if (reachesItself(b.id(), b.id(), byId, new HashSet<>())) {
                errors.add(path.batchTag(b) + ": opens_after cycle");
            }
        }
        return errors;
    }

    private static List<String> stepErrors(String where, QuestPath.Step s) {
        List<String> errors = new ArrayList<>();
        if (s.count() < 1) {
            errors.add(where + ": count must be at least 1 for " + s.id());
        }
        idShapeError(s).ifPresent(e -> errors.add(where + ": " + e));
        fromError(s).ifPresent(e -> errors.add(where + ": " + e));
        if (s.flavorText().filter(String::isBlank).isPresent()) {
            errors.add(where + ": blank flavor_text for " + s.id());
        }
        return errors;
    }

    private static Optional<String> idShapeError(QuestPath.Step s) {
        int parts = s.id().split("/").length;
        String key = QuestPathParser.keyOf(s.kind());
        if (NAMES_A_JOB.contains(s.kind()) && parts != 2) {
            return Optional.of(key + " wants a root/job id, got " + s.id());
        }
        if (s.kind() == QuestPath.Kind.SKILL && parts > 2) {
            return Optional.of(key + " wants a root or root/job id, got "
                    + s.id());
        }
        if (s.kind() == QuestPath.Kind.LEVEL && parts != 1) {
            return Optional.of(key + " wants a job root, got " + s.id());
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
        if (s.from().filter(f -> !ResourceLocation.isValidResourceLocation(f))
                .isPresent()) {
            return Optional.of("upgrade " + s.id() + ": \"from\" is not"
                    + " a room id, got " + s.from().get());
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
