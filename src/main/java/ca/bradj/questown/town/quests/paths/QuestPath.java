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
     * works in.
     */
    public enum Kind {
        ROOM, ROOM_FOR_JOB, JOB_CHANGE, ITEM, LOOT, SKILL, LEVEL
    }

    /**
     * One quest: a room recipe, a job ({@code root/job}), an item with a
     * count, or a job root and the level to reach. The flavor text, when
     * given, replaces the quest's default flavor text.
     */
    public record Step(
            Kind kind,
            String id,
            int count,
            Optional<String> flavorText
    ) {

        Step(Kind kind, String id, int count) {
            this(kind, id, count, Optional.empty());
        }

        Step withFlavorText(String text) {
            return new Step(kind, id, count, Optional.of(text));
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
