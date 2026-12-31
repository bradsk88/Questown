package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.stream.Stream;

/** The rules a path file's {@code when} must pass before it loads. */
class PathConditionsValidatorTest {

    private static final String FARM = "{\"room\": \"questown:farm\"}";
    private static final String BIG_FARM_UPGRADE = "{\"upgrade\":"
            + " \"questown:big_farm\", \"from\": \"questown:farm\"}";

    private static QuestPath parse(String json) {
        return QuestPathParser.parse(
                new Gson().fromJson(json, JsonObject.class)
        );
    }

    /** Batch {@code a} asks for {@code aQuest}; batch {@code b} waits. */
    private static List<String> errors(String aQuest, String bWhen) {
        return QuestPathValidator.errors(parse("""
                {"id": "x", "batches": [
                  {"id": "a", "quests": [%s]},
                  {"id": "b", "opens_after": ["a"], "when": %s,
                   "quests": [{"room": "questown:bedroom"}]}]}"""
                .formatted(aQuest, bWhen)));
    }

    static Stream<Arguments> whensThatCouldNeverHoldOrAlwaysHold() {
        return Stream.of(
                Arguments.of(FARM,
                        "{\"villagers_at_least\": -1}",
                        "below 0"),
                Arguments.of(FARM,
                        "{\"villager_on_root\": \"cook/extract\"}",
                        "wants a job root"),
                Arguments.of(FARM,
                        "{\"quests_done\": [{\"batch\": \"b\","
                                + " \"room\": \"questown:farm\"}]}",
                        "its own batch"),
                Arguments.of(FARM,
                        "{\"quests_done\": [{\"batch\": \"zzz\","
                                + " \"room\": \"questown:farm\"}]}",
                        "unknown batch zzz"),
                Arguments.of(FARM,
                        "{\"quests_done\": [{\"batch\": \"a\","
                                + " \"room\": \"questown:kitchen\"}]}",
                        "has no room questown:kitchen"),
                Arguments.of("{\"level\": \"cook\", \"at\": 3}",
                        "{\"quests_done\": [{\"batch\": \"a\","
                                + " \"level\": \"cook\", \"at\": 5}]}",
                        "has no level cook"),
                Arguments.of(BIG_FARM_UPGRADE,
                        "{\"quests_done\": [{\"batch\": \"a\","
                                + " \"upgrade\": \"questown:big_farm\"}]}",
                        "has no upgrade questown:big_farm")
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("whensThatCouldNeverHoldOrAlwaysHold")
    void validator_flagsAWhenThatCouldNeverHoldOrAlwaysHolds(
            String aQuest,
            String bWhen,
            String expectedError
    ) {
        List<String> errors = errors(aQuest, bWhen);

        Assertions.assertTrue(
                errors.stream().anyMatch(e -> e.contains(expectedError)),
                errors.toString()
        );
    }

    static Stream<Arguments> refsNamingAnotherBatchsQuest() {
        return Stream.of(
                Arguments.of("a room, by its recipe", FARM,
                        "{\"batch\": \"a\", \"room\": \"questown:farm\"}"),
                Arguments.of("an upgrade, by its recipe and from",
                        BIG_FARM_UPGRADE,
                        "{\"batch\": \"a\", \"upgrade\": \"questown:big_farm\","
                                + " \"from\": \"questown:farm\"}")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("refsNamingAnotherBatchsQuest")
    void validator_acceptsAWhenOnAnotherBatchsQuest_sinceItCanFinishFirst(
            String reason,
            String aQuest,
            String ref
    ) {
        String bWhen = "{\"villagers_at_least\": 2, \"quests_done\": [%s]}"
                .formatted(ref);

        Assertions.assertEquals(List.of(), errors(aQuest, bWhen), reason);
    }

    @Test
    void validator_flagsAllConditionalQuests_sinceTheBatchCouldPostEmpty() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [
                  {"room": "questown:bedroom",
                   "when": {"beds_short_at_least": 1}}]}]}""");

        Assertions.assertTrue(QuestPathValidator.errors(p).stream()
                .anyMatch(e -> e.contains("no quests")));
    }
}
