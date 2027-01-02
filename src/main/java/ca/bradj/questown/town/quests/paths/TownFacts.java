package ca.bradj.questown.town.quests.paths;

/** What a path's {@code when} conditions read about a town. */
public interface TownFacts {

    int villagerCount();

    /** Whether a villager's current job is on {@code rootId}. */
    boolean anyVillagerOnRoot(String rootId);

    /**
     * Bedroom quests still to post: the beds the town lacks, less the
     * bedroom quests already open.
     */
    int bedroomQuestsNeeded();

    /** Whether the town has completed {@code ref}'s quest in its batch. */
    boolean questDone(QuestPath.QuestRef ref);
}
