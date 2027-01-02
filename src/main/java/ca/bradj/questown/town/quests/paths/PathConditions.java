package ca.bradj.questown.town.quests.paths;

/**
 * A path file's {@code when}: what must hold in the town before a batch
 * posts. All specified conditions must hold.
 */
public record PathConditions(int villagersAtLeast) {

    static final PathConditions ALWAYS = new PathConditions(0);

    public boolean metBy(TownFacts town) {
        return villagersAtLeast == 0
                || town.villagerCount() >= villagersAtLeast;
    }
}
