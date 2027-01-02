package ca.bradj.questown.commands.test;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

class QuestRootPickTest {

    @ParameterizedTest(name = "{6}")
    @CsvSource(delimiter = '|', value = {
            "hunter | gatherer | false | '' | false | hunter"
                    + " | a starter root is picked on the villager's tab",
            "hunter | gatherer | true | '' | false | ''"
                    + " | a hidden starter tab offers no starter root",
            "miner | gatherer | false | miner | true | miner"
                    + " | a discovered root is picked at the school",
            "miner | gatherer | false | miner | false | ''"
                    + " | a discovered root waits for a school",
            "miner | gatherer | true | miner | true | miner"
                    + " | a school offers its roots while the tab is hidden",
            "gatherer | gatherer | false | '' | false | ''"
                    + " | the villager's own root is not on offer",
            "miner hunter | gatherer | false | '' | false | hunter"
                    + " | an unoffered root does not block an offered one",
            "hunter miner | gatherer | false | miner | true | hunter"
                    + " | the oldest quest's root wins when both are offered",
            "miner hunter | gatherer | false | miner | true | miner"
                    + " | the oldest quest's root wins in either order",
            "'' | gatherer | false | miner | true | ''"
                    + " | no open job-change quest offers nothing to pick",
    })
    void picksTheOldestQuestRootATabOffers(
            String wanted,
            String currentRoot,
            boolean changeTabHidden,
            String discovered,
            boolean townHasSchool,
            String expected,
            String why
    ) {
        Assertions.assertEquals(
                Optional.of(expected).filter(r -> !r.isEmpty()),
                QuestRootPick.firstOfferedRoot(
                        words(wanted), currentRoot, changeTabHidden,
                        words(discovered), townHasSchool
                ),
                why
        );
    }

    private static List<String> words(String spaced) {
        return Arrays.stream(spaced.split(" "))
                .filter(w -> !w.isEmpty())
                .toList();
    }
}
