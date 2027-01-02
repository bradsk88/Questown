package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;

import java.util.Optional;

/** A curated quest path: batches of quests opened after onboarding. A batch with no {@code opensAfter} is a starter; any other posts once the batches it names are done. Loaded from {@code data/<ns>/questown_paths/}. */
public record QuestPath(String id, ImmutableList<Batch> batches) {

    public record Batch(String id, ImmutableList<String> opensAfter, boolean arrival, ImmutableList<Step> quests) {
        public boolean isStarter() {
            return opensAfter.isEmpty();
        }
    }

    /**
     * {@code ROOM_FOR_JOB} asks for the room a job ({@code root/job})
     * works in. {@code UPGRADE} asks for a room built up from another
     * ({@link Step#from()}). {@code SKILL} names one skill
     * ({@code root/job}) or any skill on a job root. {@code WORK_REQUEST}
     * asks the player to post the town's first request on the job board;
     * its only id is {@code first}.
     */
    public enum Kind {
        ROOM, ROOM_FOR_JOB, UPGRADE, JOB_CHANGE, ITEM, LOOT, SKILL, LEVEL,
        WORK_REQUEST
    }

    /**
     * One quest: a room recipe, a job ({@code root/job}), an item with a
     * count, or a job root and the level to reach. The flavor text, when
     * given, replaces the quest's default flavor text. {@code from} is the
     * room an upgrade is built up from.
     */
    public record Step(
            Kind kind,
            String id,
            int count,
            Optional<String> flavorText,
            Optional<String> from
    ) {

        Step(Kind kind, String id, int count) {
            this(kind, id, count, Optional.empty(), Optional.empty());
        }

        Step withFlavorText(String text) {
            return new Step(kind, id, count, Optional.of(text), from);
        }

        Step withFrom(String room) {
            return new Step(kind, id, count, flavorText, Optional.of(room));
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
        return id + "/" + batch.id();
    }
}
