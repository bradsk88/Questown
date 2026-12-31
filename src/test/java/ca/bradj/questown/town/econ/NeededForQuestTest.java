package ca.bradj.questown.town.econ;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NeededForQuestTest {

    private static final String WOODEN_SWORD = "minecraft:wooden_sword";
    private static final String PLANKS = "#minecraft:planks";
    private static final String STICK = "minecraft:stick";
    private static final String LOGS = "#minecraft:logs";
    private static final String LEATHER = "minecraft:leather";

    private static final String SWORD_CRAFTER = "crafter/wooden_sword";
    private static final String PLANKS_CRAFTER = "crafter/planks";
    private static final String STICK_CRAFTER = "crafter/stick";
    private static final String HALF_DAY_HUNTER = "hunter/sword_half_day";

    private static final Map<String, List<String>> PRODUCERS = Map.of(
            WOODEN_SWORD, List.of(SWORD_CRAFTER),
            PLANKS, List.of(PLANKS_CRAFTER),
            STICK, List.of(STICK_CRAFTER),
            LEATHER, List.of(HALF_DAY_HUNTER)
    );

    private static final Map<String, List<String>> INPUTS = Map.of(
            SWORD_CRAFTER, List.of(STICK, PLANKS),
            PLANKS_CRAFTER, List.of(LOGS),
            STICK_CRAFTER, List.of(PLANKS)
    );

    static Stream<Arguments> towns() {
        return Stream.of(
                Arguments.of(
                        "nothing in town makes the quest's item,"
                                + " so the player must supply or unlock it",
                        List.of(LEATHER),
                        Set.of(SWORD_CRAFTER),
                        Set.of(LEATHER)
                ),
                Arguments.of(
                        "the quest's item has an unlocked producer, so the"
                                + " gap is its input that nothing makes",
                        List.of(WOODEN_SWORD),
                        Set.of(SWORD_CRAFTER, STICK_CRAFTER),
                        Set.of(PLANKS)
                ),
                Arguments.of(
                        "a locked skill makes nothing yet,"
                                + " so it is no producer",
                        List.of(LEATHER),
                        Set.of(),
                        Set.of(LEATHER)
                ),
                Arguments.of(
                        "a producer short of inputs still makes the item,"
                                + " so only its missing input is marked",
                        List.of(WOODEN_SWORD),
                        Set.of(SWORD_CRAFTER),
                        Set.of(STICK, PLANKS)
                ),
                Arguments.of(
                        "once the input's skill is unlocked it has a"
                                + " producer, and its own input is one level"
                                + " too deep to mark",
                        List.of(WOODEN_SWORD),
                        Set.of(SWORD_CRAFTER, STICK_CRAFTER, PLANKS_CRAFTER),
                        Set.of()
                ),
                Arguments.of(
                        "each quest is checked, so both gaps show",
                        List.of(WOODEN_SWORD, LEATHER),
                        Set.of(SWORD_CRAFTER, STICK_CRAFTER),
                        Set.of(PLANKS, LEATHER)
                ),
                Arguments.of(
                        "no open quests, so nothing is needed for one",
                        List.of(),
                        Set.of(SWORD_CRAFTER),
                        Set.of()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("towns")
    void marksWhatNoUnlockedSkillMakes(
            String why,
            List<String> questItems,
            Set<String> unlockedSkills,
            Set<String> expected
    ) {
        Set<String> needed = NeededForQuest.items(
                questItems,
                item -> PRODUCERS.getOrDefault(item, List.of()),
                unlockedSkills::contains,
                job -> INPUTS.getOrDefault(job, List.of())
        );

        assertEquals(expected, needed, why);
    }
}
