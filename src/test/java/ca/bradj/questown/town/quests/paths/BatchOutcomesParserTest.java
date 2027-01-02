package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.stream.Stream;

/** Reading a path batch's {@code reward} and {@code on_post}. */
class BatchOutcomesParserTest {

    static QuestPath.Batch onlyBatch(String batchKeys) {
        return QuestPathParser.parse(new Gson().fromJson("""
                {"id": "x", "batches": [{"id": "a", %s
                  "quests": [{"room": "questown:farm"}]}]}"""
                .formatted(batchKeys), JsonObject.class)).batches().get(0);
    }

    static Stream<Arguments> rewards() {
        return Stream.of(
                Arguments.of("every key, so one batch can give several",
                        """
                        "reward": {"visitor": "next_morning", "grant_bop": 1,
                                   "camp_ready_toast": true,
                                   "procedural_batch": true},""",
                        Optional.of(new BatchReward(true, 1, true, true))),
                Arguments.of("no key, so the poster's default applies",
                        "",
                        Optional.empty()),
                Arguments.of("an empty reward, as a gift of nothing",
                        "\"reward\": {},",
                        Optional.of(new BatchReward(false, 0, false, false)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("rewards")
    void parse_readsTheRewardAsWritten(
            String reason,
            String batchKeys,
            Optional<BatchReward> expected
    ) {
        Assertions.assertEquals(
                expected, onlyBatch(batchKeys).reward(), reason
        );
    }

    static Stream<Arguments> onPosts() {
        return Stream.of(
                Arguments.of("every key, so one post can toast, say and grant",
                        """
                        "on_post": {
                          "triggers": ["first_room_upgrade", "chapter_2"],
                          "path_toast": {
                            "name": "questown.path.feeding_the_village",
                            "icon": "minecraft:cooked_mutton"},
                          "message": "Build a room.", "grant_bop": 3,
                          "new_quests_notice": false},""",
                        new OnPost(
                                ImmutableList.of(
                                        "first_room_upgrade", "chapter_2"
                                ),
                                Optional.of(new OnPost.PathToast(
                                        "questown.path.feeding_the_village",
                                        "minecraft:cooked_mutton"
                                )),
                                Optional.of("Build a room."),
                                3,
                                false
                        )),
                Arguments.of("no new_quests_notice key, so the notice is due",
                        "\"on_post\": {\"grant_bop\": 1},",
                        new OnPost(
                                ImmutableList.of(),
                                Optional.empty(),
                                Optional.empty(),
                                1,
                                true
                        )),
                Arguments.of("no key, so older path files post silently",
                        "",
                        OnPost.NOTHING)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("onPosts")
    void parse_readsOnPostAsWritten(
            String reason,
            String batchKeys,
            OnPost expected
    ) {
        Assertions.assertEquals(
                expected, onlyBatch(batchKeys).onPost(), reason
        );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "a misspelt reward key | \"reward\": {\"grant_bops\": 1},",
            "a misspelt on_post key | \"on_post\": {\"mesage\": \"Hi\"},",
            "an arrival time other than the next morning"
                    + " | \"reward\": {\"visitor\": \"tonight\"},",
            "a flag that is not a boolean would read as false"
                    + " | \"reward\": {\"camp_ready_toast\": 1},",
            "a trigger that is not an id"
                    + " | \"on_post\": {\"triggers\": [{}]},",
            "a reward that is not an object | \"reward\": true,",
            "a notice flag that is not a boolean would read as false"
                    + " | \"on_post\": {\"new_quests_notice\": 1},"
    })
    void parse_rejectsAKeyOrValueItCannotHonour(
            String reason,
            String batchKeys
    ) {
        Assertions.assertThrows(
                RuntimeException.class,
                () -> onlyBatch(batchKeys),
                reason
        );
    }
}
