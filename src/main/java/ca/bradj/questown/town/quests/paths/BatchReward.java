package ca.bradj.questown.town.quests.paths;

/**
 * A path file's {@code reward}: what completing the batch gives the town,
 * all at once.
 */
public record BatchReward(
        boolean visitorNextMorning,
        int blocksOfProgress,
        boolean campReadyToast,
        boolean proceduralBatch
) {
}
