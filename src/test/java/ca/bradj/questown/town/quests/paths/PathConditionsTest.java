package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/** A path file's {@code when}: read, checked and evaluated. */
class PathConditionsTest {

    private static final QuestPath.QuestRef COOK_JOB_CHANGE =
            new QuestPath.QuestRef(
                    "x",
                    "cook",
                    new QuestPath.Step(
                            QuestPath.Kind.JOB_CHANGE, "cook/extract", 1
                    )
            );

    private static final TestTownFacts TWO_VILLAGERS_NO_COOK =
            new TestTownFacts(2, Set.of(), 1, Set.of());

    private static PathConditions when(
            int villagers,
            Optional<String> root,
            List<QuestPath.QuestRef> done,
            int bedsShort
    ) {
        return new PathConditions(
                villagers, root, ImmutableList.copyOf(done), bedsShort
        );
    }

    static Stream<Arguments> conditionsAgainstTwoVillagersNoCook() {
        return Stream.of(
                Arguments.of("no key holds always",
                        PathConditions.ALWAYS, true),
                Arguments.of("two villagers are enough for two",
                        when(2, Optional.empty(), List.of(), 0), true),
                Arguments.of("two villagers are too few for three",
                        when(3, Optional.empty(), List.of(), 0), false),
                Arguments.of("nobody works the cook root yet",
                        when(0, Optional.of("cook"), List.of(), 0), false),
                Arguments.of("the cook's job change is not done",
                        when(0, Optional.empty(), List.of(COOK_JOB_CHANGE),
                                0), false),
                Arguments.of("one bed short meets one",
                        when(0, Optional.empty(), List.of(), 1), true),
                Arguments.of("one bed short is not two",
                        when(0, Optional.empty(), List.of(), 2), false),
                Arguments.of("every key must hold, not just one",
                        when(2, Optional.of("cook"), List.of(), 0), false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("conditionsAgainstTwoVillagersNoCook")
    void metBy_holdsOnlyWhenEveryKeyHolds(
            String reason,
            PathConditions when,
            boolean expected
    ) {
        Assertions.assertEquals(
                expected, when.metBy(TWO_VILLAGERS_NO_COOK), reason
        );
    }

    @Test
    void metBy_readsTheTownsRootsAndDoneQuests_soTheyCanOpenABatch() {
        TestTownFacts cookWorking = new TestTownFacts(
                2, Set.of("cook"), 0, Set.of(COOK_JOB_CHANGE)
        );

        Assertions.assertTrue(when(
                0, Optional.of("cook"), List.of(COOK_JOB_CHANGE), 0
        ).metBy(cookWorking));
    }

    private static QuestPath parse(String json) {
        return QuestPathParser.parse(
                new Gson().fromJson(json, JsonObject.class)
        );
    }

    @Test
    void parse_readsABatchsWhen_everyKey() {
        QuestPath p = parse("""
                {"id": "x", "batches": [
                  {"id": "cook", "quests": [{"job_change": "cook/extract"}]},
                  {"id": "next", "when": {
                     "villagers_at_least": 2,
                     "villager_on_root": "cook",
                     "quests_done": [{"batch": "cook",
                                      "job_change": "cook/extract"}],
                     "beds_short_at_least": 1},
                   "quests": [{"room": "questown:bedroom"}]}]}""");

        Assertions.assertEquals(
                when(2, Optional.of("cook"), List.of(COOK_JOB_CHANGE), 1),
                p.batches().get(1).when()
        );
    }

    @Test
    void parse_readsAQuestsWhen_apartFromItsBatchs() {
        QuestPath p = parse("""
                {"id": "x", "batches": [{"id": "a", "quests": [
                  {"room": "questown:farm"},
                  {"room": "questown:bedroom",
                   "when": {"beds_short_at_least": 1}}]}]}""");
        QuestPath.Batch a = p.batches().get(0);

        Assertions.assertEquals(PathConditions.ALWAYS, a.when());
        Assertions.assertEquals(
                PathConditions.ALWAYS, a.quests().get(0).when()
        );
        Assertions.assertEquals(
                when(0, Optional.empty(), List.of(), 1),
                a.quests().get(1).when()
        );
    }

    @Test
    void parse_rejectsAnUnknownWhenKey_soATypoCannotPostABatchEarly() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> parse("""
                {"id": "x", "batches": [{"id": "a",
                  "when": {"villagers_at_lest": 2},
                  "quests": [{"room": "questown:farm"}]}]}"""));
    }

    static Stream<Arguments> invalidWhens() {
        return Stream.of(
                Arguments.of(
                        // a negative count would always hold
                        "\"when\": {\"villagers_at_least\": -1}",
                        "below 0"
                ),
                Arguments.of(
                        // villagers work jobs on a root, not a root/job
                        "\"when\": {\"villager_on_root\": \"cook/extract\"}",
                        "wants a job root"
                ),
                Arguments.of(
                        // this batch is never posted while it waits
                        "\"when\": {\"quests_done\": [{\"batch\": \"b\","
                                + " \"room\": \"questown:farm\"}]}",
                        "its own batch"
                ),
                Arguments.of(
                        // no such batch to wait for
                        "\"when\": {\"quests_done\": [{\"batch\": \"zzz\","
                                + " \"room\": \"questown:farm\"}]}",
                        "unknown batch zzz"
                ),
                Arguments.of(
                        // batch a holds a farm, not a kitchen
                        "\"when\": {\"quests_done\": [{\"batch\": \"a\","
                                + " \"room\": \"questown:kitchen\"}]}",
                        "has no ROOM questown:kitchen"
                )
        );
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("invalidWhens")
    void validator_flagsAWhenThatCouldNeverHoldOrAlwaysHolds(
            String whenJson,
            String expectedError
    ) {
        QuestPath p = parse("""
                {"id": "x", "batches": [
                  {"id": "a", "quests": [{"room": "questown:farm"}]},
                  {"id": "b", "opens_after": ["a"], %s,
                   "quests": [{"room": "questown:farm"}]}]}"""
                .formatted(whenJson));

        List<String> errors = QuestPathValidator.errors(p);

        Assertions.assertTrue(
                errors.stream().anyMatch(e -> e.contains(expectedError)),
                errors.toString()
        );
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

    @Test
    void validator_acceptsAWhenOnAnotherBatchsQuest() {
        QuestPath p = parse("""
                {"id": "x", "batches": [
                  {"id": "a", "quests": [{"room": "questown:farm"}]},
                  {"id": "b", "when": {"villagers_at_least": 2,
                     "quests_done": [{"batch": "a",
                                      "room": "questown:farm"}]},
                   "quests": [{"room": "questown:bedroom"}]}]}""");

        Assertions.assertEquals(List.of(), QuestPathValidator.errors(p));
    }
}
