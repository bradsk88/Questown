package ca.bradj.questown.town.quests.paths;

import java.util.Optional;

/**
 * A path file's {@code when}: what must hold in the town before a batch
 * posts, or before a quest joins its batch. Every key must hold; an
 * absent key always does.
 */
public record PathConditions(
        int villagersAtLeast,
        Optional<String> villagerOnRoot,
        int bedsShortAtLeast
) {

    static final PathConditions ALWAYS = new PathConditions(
            0, Optional.empty(), 0
    );

    public boolean metBy(TownFacts town) {
        return enoughVillagers(town)
                && villagerOnRootMet(town)
                && enoughBedsShort(town);
    }

    private boolean enoughVillagers(TownFacts town) {
        return villagersAtLeast == 0
                || town.villagerCount() >= villagersAtLeast;
    }

    private boolean villagerOnRootMet(TownFacts town) {
        return villagerOnRoot.map(town::anyVillagerOnRoot).orElse(true);
    }

    private boolean enoughBedsShort(TownFacts town) {
        return bedsShortAtLeast == 0
                || town.bedroomQuestsNeeded() >= bedsShortAtLeast;
    }
}
