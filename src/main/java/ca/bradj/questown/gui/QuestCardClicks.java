package ca.bradj.questown.gui;

import ca.bradj.questown.town.quests.Quest;

import java.util.Collection;
import java.util.Optional;

/** What a click on a quest card leads to. */
final class QuestCardClicks {

    private QuestCardClicks() {
    }

    /** True for cards about an item, which can lead to the jobs making it. */
    static boolean opensItemJobs(Quest.QuestType type) {
        return type == Quest.QuestType.ITEM || type == Quest.QuestType.LOOT;
    }

    /** The item whose jobs a click on the card opens, if the card has one. */
    static <I> Optional<I> itemJobsTarget(
            Quest.QuestType type,
            Collection<I> ingredients
    ) {
        if (!opensItemJobs(type)) {
            return Optional.empty();
        }
        return ingredients.stream().findFirst();
    }
}
