package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;

import java.util.Optional;

/** A curated quest path: batches of quests opened after onboarding. A batch with no {@code opensAfter} is a starter; any other posts once the batches it names are done. Loaded from {@code data/<ns>/questown_paths/}. */
public record QuestPath(String id, ImmutableList<Batch> batches) {

    /**
     * A batch posts once the batches it opens after are done and its
     * {@code when} holds.
     */
    public record Batch(
            String id,
            ImmutableList<String> opensAfter,
            boolean arrival,
            PathConditions when,
            Optional<BatchReward> reward,
            OnPost onPost,
            ImmutableList<Step> quests
    ) {
        public boolean isStarter() {
            return opensAfter.isEmpty();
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

    /**
     * {@code ROOM_FOR_JOB} asks for the room a job ({@code root/job})
     * works in. {@code UPGRADE} asks for a room built up from another
     * ({@link Step#from()}). {@code SKILL} names one skill
     * ({@code root/job}) or any skill on a job root. {@code WORK_REQUEST}
     * asks the player to post a request on the job board.
     */
    public enum Kind {
        ROOM, ROOM_FOR_JOB, UPGRADE, JOB_CHANGE, ITEM, LOOT, SKILL, LEVEL,
        WORK_REQUEST
    }

    /**
     * One quest: a room recipe, a job ({@code root/job}), an item with a
     * count, or a job root and the level to reach. The flavor text, when
     * given, replaces the quest's default flavor text. A quest whose
     * {@code when} does not hold as its batch posts is left out of it.
     */
    public record Step(
            Kind kind,
            String id,
            int count,
            Optional<String> flavorText,
            Optional<String> from,
            PathConditions when
    ) {

        Step(Kind kind, String id, int count) {
            this(
                    kind, id, count, Optional.empty(), Optional.empty(),
                    PathConditions.ALWAYS
            );
        }

        Step withFlavorText(String text) {
            return new Step(kind, id, count, Optional.of(text), from, when);
        }

        Step withFrom(String room) {
            return new Step(
                    kind, id, count, flavorText, Optional.of(room), when
            );
        }

        Step withWhen(PathConditions conditions) {
            return new Step(kind, id, count, flavorText, from, conditions);
        }

        /** A skill quest that names its skill, rather than any on a root. */
        public boolean namesOneSkill() {
            return kind == Kind.SKILL && id.contains("/");
        }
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
