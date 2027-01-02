package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;

import java.util.Locale;
import java.util.Optional;

/** A curated quest path: batches of quests opened after onboarding. A batch with no {@code opensAfter} is a starter; any other posts once the batches it names are done. Loaded from {@code data/<ns>/questown_paths/}. */
public record QuestPath(String id, ImmutableList<Batch> batches) {

    /**
     * A batch posts once the batches it opens after are done and its
     * {@code when} holds. Its quests are onboarding quests unless
     * {@code onboardingFlag} is off: they complete on any room holding the
     * wanted recipe, and picking a job-change quest's root starts that job
     * at the spend. {@code campNightsUntil} names the batch whose
     * completion ends the camp-ready nights this batch's completion starts.
     */
    public record Batch(
            String id,
            ImmutableList<String> opensAfter,
            boolean arrival,
            boolean onboardingFlag,
            Optional<String> campNightsUntil,
            PathConditions when,
            Optional<BatchReward> reward,
            OnPost onPost,
            ImmutableList<Step> quests
    ) {
        public boolean isStarter() {
            return opensAfter.isEmpty();
        }

        /** The batch's job-change quests in file order. */
        public ImmutableList<Step> jobChanges() {
            return quests.stream()
                    .filter(s -> s.kind() == Kind.JOB_CHANGE)
                    .collect(ImmutableList.toImmutableList());
        }
    }

    /**
     * One quest of a batch, by its kind and id, for a {@code when} that
     * waits on that quest rather than on the whole batch.
     */
    public record QuestRef(String pathId, String batchId, Step quest) {
        public String batchTag() {
            return tag(pathId, batchId);
        }
    }

    public enum Kind {
        ROOM,
        /** The room a job ({@code root/job}) works in. */
        ROOM_FOR_JOB,
        /** A room built up from another ({@link Step#from()}). */
        UPGRADE,
        JOB_CHANGE,
        ITEM,
        LOOT,
        /** One skill ({@code root/job}), or any skill on a job root. */
        SKILL,
        LEVEL,
        /**
         * The town's first request on the job board; its only id is
         * {@code first}.
         */
        WORK_REQUEST;

        /** True when the quest's id is a {@code root/job}. */
        boolean namesAJob() {
            return switch (this) {
                case ROOM_FOR_JOB, JOB_CHANGE -> true;
                case ROOM, UPGRADE, ITEM, LOOT, SKILL, LEVEL, WORK_REQUEST ->
                        false;
            };
        }

        /** The key that names this kind in a path file. */
        String jsonKey() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * A mark on a quest for a town check that reads it.
     * {@code HOLDS_ARRIVALS} marks the quest the arrival of villagers after
     * the first waits on. {@code ENDS_BOARD_BUBBLE} marks the quest whose
     * completion ends the job board's "no requests" bubble.
     */
    public enum StepFlag {
        HOLDS_ARRIVALS, ENDS_BOARD_BUBBLE
    }

    /**
     * One quest of a {@link Kind}. The id is a room recipe, an item, a
     * {@code root/job} or a job root; the count is how many items, or the
     * level to reach. The flavor text, when given, replaces the quest's
     * default. {@code from} is the room an upgrade is built up from. A
     * quest whose {@code when} does not hold as its batch posts is left
     * out of it.
     */
    public record Step(
            Kind kind,
            String id,
            int count,
            Optional<String> flavorText,
            Optional<String> from,
            PathConditions when,
            ImmutableSet<StepFlag> flags
    ) {

        Step(Kind kind, String id, int count) {
            this(
                    kind, id, count, Optional.empty(), Optional.empty(),
                    PathConditions.ALWAYS, ImmutableSet.of()
            );
        }

        Step withFlavorText(String text) {
            return new Step(
                    kind, id, count, Optional.of(text), from, when, flags
            );
        }

        Step withFrom(String room) {
            return new Step(
                    kind, id, count, flavorText, Optional.of(room), when, flags
            );
        }

        Step withWhen(PathConditions conditions) {
            return new Step(
                    kind, id, count, flavorText, from, conditions, flags
            );
        }

        Step withFlags(ImmutableSet<StepFlag> stepFlags) {
            return new Step(
                    kind, id, count, flavorText, from, when, stepFlags
            );
        }

        boolean has(StepFlag flag) {
            return flags.contains(flag);
        }

        /** A skill quest that names its skill, rather than any on a root. */
        public boolean namesOneSkill() {
            return kind == Kind.SKILL && id.contains("/");
        }
    }

    public Optional<Batch> batch(String batchId) {
        return batches.stream().filter(b -> b.id().equals(batchId)).findFirst();
    }

    /** The path's last batch in file order. Path files list their final batch last, the one that opens after every other. */
    public boolean isLast(Batch batch) {
        return !batches.isEmpty() && batches.get(batches.size() - 1).equals(batch);
    }

    /** The tag a posted batch's quests carry: {@code <path id>/<batch id>}. */
    public String batchTag(Batch batch) {
        return tag(id, batch.id());
    }

    /** Whether {@code batchTag} is tagged under this path's id. */
    boolean ownsBatchTag(String batchTag) {
        return batchIdIn(batchTag).isPresent();
    }

    /**
     * The batch id {@code batchTag} holds under this path's id, if it is
     * tagged under it. The id is not checked against this path's batches.
     */
    public Optional<String> batchIdIn(String batchTag) {
        String prefix = tag(id, "");
        if (!batchTag.startsWith(prefix)) {
            return Optional.empty();
        }
        return Optional.of(batchTag.substring(prefix.length()));
    }

    static String tag(String pathId, String batchId) {
        return pathId + "/" + batchId;
    }
}
