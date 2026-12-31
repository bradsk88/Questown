package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** A path batch's {@code reward} and {@code on_post}: read and checked. */
class BatchOutcomesTest {

    private static QuestPath.Batch onlyBatch(String batchKeys) {
        return QuestPathParser.parse(new Gson().fromJson("""
                {"id": "x", "batches": [{"id": "a", %s
                  "quests": [{"room": "questown:farm"}]}]}"""
                .formatted(batchKeys), JsonObject.class)).batches().get(0);
    }

    @Test
    void parse_readsEveryRewardKey_soOneBatchCanGiveSeveral() {
        QuestPath.Batch a = onlyBatch("""
                "reward": {"visitor": "next_morning", "grant_bop": 1,
                           "camp_ready_toast": true,
                           "procedural_batch": true},""");

        Assertions.assertEquals(
                Optional.of(new BatchReward(true, 1, true, true)),
                a.reward()
        );
    }

    @Test
    void parse_leavesTheRewardEmptyWithoutTheKey_soTheCuratedDefaultApplies() {
        Assertions.assertEquals(Optional.empty(), onlyBatch("").reward());
    }

    @Test
    void parse_readsAnEmptyReward_asAGiftOfNothing() {
        Assertions.assertEquals(
                Optional.of(new BatchReward(false, 0, false, false)),
                onlyBatch("\"reward\": {},").reward()
        );
    }

    @Test
    void parse_readsEveryOnPostKey() {
        QuestPath.Batch a = onlyBatch("""
                "on_post": {"triggers": ["first_room_upgrade", "chapter_2"],
                  "path_toast": {"name": "questown.path.feeding_the_village",
                                 "icon": "minecraft:cooked_mutton"},
                  "message": "Build a room.", "grant_bop": 3},""");

        Assertions.assertEquals(new OnPost(
                ImmutableList.of("first_room_upgrade", "chapter_2"),
                Optional.of(new OnPost.PathToast(
                        "questown.path.feeding_the_village",
                        "minecraft:cooked_mutton"
                )),
                Optional.of("Build a room."),
                3
        ), a.onPost());
    }

    @Test
    void parse_givesNothingOnPostWithoutTheKey() {
        Assertions.assertEquals(OnPost.NOTHING, onlyBatch("").onPost());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            // a misspelt reward key would give nothing without a word
            "\"reward\": {\"grant_bops\": 1},",
            "\"on_post\": {\"mesage\": \"Hi\"},",
            // the only arrival time a reward offers is the next morning
            "\"reward\": {\"visitor\": \"tonight\"},"
    })
    void parse_rejectsAKeyOrValueItCannotHonour(String batchKeys) {
        Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> onlyBatch(batchKeys)
        );
    }

    static Stream<Arguments> invalidOutcomes() {
        return Stream.of(
                Arguments.of("\"reward\": {\"grant_bop\": -1},",
                        "reward grant_bop is below 0"),
                Arguments.of("\"on_post\": {\"grant_bop\": -1},",
                        "on_post grant_bop is below 0"),
                // provisioning beds for an arrival nobody makes
                Arguments.of("\"arrival\": true, \"reward\": {},",
                        "needs a visitor"),
                Arguments.of("\"on_post\": {\"triggers\": [\"chapter_9\"]},",
                        "unknown trigger chapter_9"),
                Arguments.of("\"on_post\": {\"message\": \" \"},",
                        "blank on_post message"),
                Arguments.of("\"on_post\": {\"path_toast\": {\"name\": \"k\","
                                + " \"icon\": \"cooked_mutton\"}},",
                        "namespaced item id")
        );
    }

    @ParameterizedTest(name = "{1}")
    @MethodSource("invalidOutcomes")
    void validator_flagsAnOutcomeThatCannotHappenAsWritten(
            String batchKeys,
            String expectedError
    ) {
        QuestPath p = new QuestPath("x", ImmutableList.of(
                onlyBatch(batchKeys)
        ));

        List<String> errors = QuestPathValidator.errors(p);

        Assertions.assertTrue(
                errors.stream().anyMatch(e -> e.contains(expectedError)),
                errors.toString()
        );
    }

    @Test
    void validator_acceptsAnArrivalWhoseRewardBringsTheVisitor() {
        QuestPath p = new QuestPath("x", ImmutableList.of(onlyBatch("""
                "arrival": true,
                "reward": {"visitor": "next_morning"},
                "on_post": {"triggers": ["chapter_2"]},""")));

        Assertions.assertEquals(List.of(), QuestPathValidator.errors(p));
    }
}
