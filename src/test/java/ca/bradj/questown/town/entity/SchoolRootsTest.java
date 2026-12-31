package ca.bradj.questown.town.entity;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static ca.bradj.questown.RootsCsv.job;
import static ca.bradj.questown.RootsCsv.roots;

class SchoolRootsTest {

    private static final List<String> REGISTERED = List.of(
            "hunter", "gatherer", "cook", "baker", "miner", "crafter"
    );

    @ParameterizedTest(name = "picked {0}, took {1}: {4}")
    @CsvSource({
            "'', miner/coal, true, miner, a random roll is recorded",
            "miner/miner, miner/coal, false, '', a picked root is not a roll",
            "'', '', false, '', a roll with no candidate records nothing",
            "baker/bread, '', false, '', a pick with no job records nothing",
    })
    void recordRoll_keepsOnlyRandomRolls(
            String picked,
            String taken,
            boolean expectedAdded,
            String expectedRolled,
            String reason
    ) {
        SchoolRoots school = new SchoolRoots();

        boolean added = school.recordRoll(job(picked).isEmpty(), job(taken));

        Assertions.assertEquals(expectedAdded, added, reason);
        Assertions.assertEquals(
                roots(expectedRolled), school.rolled().asList(), reason
        );
    }

    @ParameterizedTest(name = "rolled {0}, quests {1}: {4}")
    @CsvSource({
            "baker, miner, gatherer, miner baker, quest roots first",
            "miner, miner, gatherer, miner, a root in both shows once",
            "baker, miner, baker, miner, the current root is left out",
            "'', '', gatherer, '', nothing discovered",
            "hunter, crafter, gatherer, crafter, a rolled starter is left out",
    })
    void discoveredAtSchool_mergesQuestAndRolledRoots(
            String rolled,
            String questRoots,
            String current,
            String expected,
            String reason
    ) {
        SchoolRoots school = new SchoolRoots();
        school.restoreRolled(roots(rolled));

        Assertions.assertEquals(
                roots(expected),
                school.discoveredAtSchool(
                        current, roots(questRoots), REGISTERED
                ),
                reason
        );
    }

    @ParameterizedTest
    @CsvSource({
            "miner/coal miner/coal, miner",
            "miner/coal baker/bread, miner baker",
            "baker/bread miner/coal baker/bread, baker miner",
    })
    void recordRoll_keepsEachRootOnceInTheOrderRolled(
            String rolls,
            String expected
    ) {
        SchoolRoots school = new SchoolRoots();

        roots(rolls).forEach(r -> school.recordRoll(true, job(r)));

        Assertions.assertEquals(roots(expected), school.rolled().asList());
    }
}
