package ca.bradj.questown.gui;

import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.quests.Quest;
import ca.bradj.questown.town.special.SpecialQuests;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestCardClicksTest {

    static Stream<Arguments> cardTypes() {
        return Stream.of(
                Arguments.of(Quest.QuestType.LOOT, true,
                        "a loot card leads to the jobs that make its item"),
                Arguments.of(Quest.QuestType.ITEM, true,
                        "an item card leads to the jobs that make it"),
                Arguments.of(Quest.QuestType.ROOM, false,
                        "a room card keeps its crafting-tab click"),
                Arguments.of(Quest.QuestType.JOB_CHANGE, false,
                        "a job change card keeps its villagers-tab click"),
                Arguments.of(Quest.QuestType.SKILL_UNLOCK, false,
                        "a skill card keeps its villagers-tab click"),
                Arguments.of(Quest.QuestType.VILLAGER_LEVEL, false,
                        "a level card has no item to look up")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("cardTypes")
    void opensItemJobs_onlyForCardsAboutAnItem(
            Quest.QuestType type,
            boolean opens,
            String why
    ) {
        assertEquals(opens, QuestCardClicks.opensItemJobs(type));
    }

    static Stream<Arguments> clicks() {
        return Stream.of(
                Arguments.of(Quest.QuestType.ITEM, List.of("leather", "rabbit"),
                        Optional.of("leather"),
                        "an item card opens its first item's jobs"),
                Arguments.of(Quest.QuestType.LOOT, List.of(), Optional.empty(),
                        "a card with no items has nothing to open"),
                Arguments.of(Quest.QuestType.ROOM, List.of("bed"),
                        Optional.empty(),
                        "a room card's items are not a job lookup")
        );
    }

    @ParameterizedTest(name = "{3}")
    @MethodSource("clicks")
    void itemJobsTarget_isTheFirstItem_ofACardAboutAnItem(
            Quest.QuestType type,
            List<String> ingredients,
            Optional<String> expected,
            String why
    ) {
        assertEquals(
                expected, QuestCardClicks.itemJobsTarget(type, ingredients)
        );
    }

    private static final ResourceLocation BEDROOM =
            new ResourceLocation("questown", "bedroom");
    private static final ResourceLocation WHEAT =
            new ResourceLocation("minecraft", "wheat");

    static Stream<Arguments> clickHints() {
        return Stream.of(
                Arguments.of(Quest.QuestType.ROOM,
                        TownCraftingRecipe.MINESHAFT_QUEST, false,
                        Optional.of(QuestCardClicks.CRAFTING_HINT),
                        "a mineshaft card opens the crafting tab"),
                Arguments.of(Quest.QuestType.ROOM,
                        SpecialQuests.EMPTY_ROOM, false,
                        Optional.of(QuestCardClicks.CRAFTING_HINT),
                        "an empty room card opens the crafting tab"),
                Arguments.of(Quest.QuestType.ROOM, BEDROOM, true,
                        Optional.empty(),
                        "a built room's card opens nothing"),
                Arguments.of(Quest.QuestType.JOB_CHANGE, BEDROOM, true,
                        Optional.of(QuestCardClicks.VILLAGERS_HINT),
                        "a job change card opens the villagers tab"),
                Arguments.of(Quest.QuestType.SKILL_UNLOCK, BEDROOM, true,
                        Optional.of(QuestCardClicks.VILLAGERS_HINT),
                        "a skill card opens the villagers tab"),
                Arguments.of(Quest.QuestType.JOB_CHANGE, BEDROOM, false,
                        Optional.empty(),
                        "no hint before the villagers tab is shown,"
                                + " since there is nothing to open"),
                Arguments.of(Quest.QuestType.ITEM, WHEAT, false,
                        Optional.of(QuestCardClicks.ITEM_JOBS_HINT),
                        "an item card opens the jobs that make it"),
                Arguments.of(Quest.QuestType.VILLAGER_LEVEL, BEDROOM, true,
                        Optional.empty(),
                        "a level card opens nothing")
        );
    }

    @ParameterizedTest(name = "{4}")
    @MethodSource("clickHints")
    void clickHintKey_namesWhatAClickOnTheCardOpens(
            Quest.QuestType type,
            ResourceLocation wantedId,
            boolean villagersTabShown,
            Optional<String> expected,
            String why
    ) {
        assertEquals(
                expected,
                QuestCardClicks.clickHintKey(
                        type, wantedId, villagersTabShown
                )
        );
    }
}
