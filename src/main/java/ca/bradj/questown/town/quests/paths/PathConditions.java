package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;

import java.util.Optional;

/**
 * A path file's {@code when}: what must hold in the town before a batch
 * posts, or before a quest joins its batch. Every key must hold; an
 * absent key always does.
 */
public record PathConditions(
        int villagersAtLeast,
        Optional<String> villagerOnRoot,
        ImmutableList<QuestPath.QuestRef> questsDone,
        int bedsShortAtLeast
) {

    static final PathConditions ALWAYS = new PathConditions(
            0, Optional.empty(), ImmutableList.of(), 0
    );

    public boolean metBy(TownFacts town) {
        return enoughVillagers(town)
                && villagerOnRootMet(town)
                && questsDoneMet(town)
                && enoughBedsShort(town);
    }

    private boolean enoughVillagers(TownFacts town) {
        return villagersAtLeast == 0
                || town.villagerCount() >= villagersAtLeast;
    }

    private boolean villagerOnRootMet(TownFacts town) {
        return villagerOnRoot.map(town::anyVillagerOnRoot).orElse(true);
    }

    private boolean questsDoneMet(TownFacts town) {
        return questsDone.stream().allMatch(town::questDone);
    }

    private boolean enoughBedsShort(TownFacts town) {
        return bedsShortAtLeast == 0
                || town.bedroomQuestsNeeded() >= bedsShortAtLeast;
    }
}
