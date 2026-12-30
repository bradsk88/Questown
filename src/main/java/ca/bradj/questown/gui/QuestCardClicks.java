package ca.bradj.questown.gui;

import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Optional;

/** What a click on a quest card leads to. */
final class QuestCardClicks {

    static final String CRAFTING_HINT = "menu.quests.roomblock.click_crafting";
    static final String VILLAGERS_HINT =
            "menu.quests.job_change.click_villagers";
    static final String ITEM_JOBS_HINT = "menu.quests.item.click_item_jobs";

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

    /** Quests done at the flag's crafting tab: the card opens it. */
    static boolean opensCrafting(ResourceLocation wantedId) {
        return SpecialQuests.TOWN_GATE.equals(wantedId)
                || SpecialQuests.EMPTY_ROOM.equals(wantedId)
                || SpecialQuests.JOB_BOARD.equals(wantedId)
                || TownCraftingRecipe.MINESHAFT_QUEST.equals(wantedId);
    }

    /** True for a room quest whose block is made in the crafting tab. */
    static boolean isCraftedRoomBlock(
            Quest.QuestType type,
            ResourceLocation wantedId
    ) {
        return type == Quest.QuestType.ROOM && opensCrafting(wantedId);
    }

    /** True for cards about a villager, which open the villagers tab. */
    static boolean opensVillagersTab(Quest.QuestType type) {
        return type == Quest.QuestType.JOB_CHANGE
                || type == Quest.QuestType.SKILL_UNLOCK;
    }

    /**
     * The translation key of the line saying what a click on the card opens.
     * The villagers tab only counts once it is shown.
     */
    static Optional<String> clickHintKey(
            Quest.QuestType type,
            ResourceLocation wantedId,
            boolean villagersTabShown
    ) {
        if (isCraftedRoomBlock(type, wantedId)) {
            return Optional.of(CRAFTING_HINT);
        }
        if (opensVillagersTab(type)) {
            return villagersTabShown
                    ? Optional.of(VILLAGERS_HINT)
                    : Optional.empty();
        }
        if (opensItemJobs(type)) {
            return Optional.of(ITEM_JOBS_HINT);
        }
        return Optional.empty();
    }
}
