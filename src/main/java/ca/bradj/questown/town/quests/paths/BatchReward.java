package ca.bradj.questown.town.quests.paths;

/**
 * A path file's {@code reward}: what completing the batch gives the town,
 * all at once. A batch with no {@code reward} gets the curated paths'
 * default instead.
 */
public record BatchReward(
        boolean visitorNextMorning,
        int blocksOfProgress,
        boolean campReadyToast,
        boolean proceduralBatch
) {
}
