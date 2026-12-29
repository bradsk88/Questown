package ca.bradj.questown.gui;

import ca.bradj.questown.town.quests.Quest;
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
}
