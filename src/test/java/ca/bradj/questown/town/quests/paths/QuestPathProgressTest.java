package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Set;

/** Which of a path's batches post, given the town's facts. */
class QuestPathProgressTest {

    private static final QuestPath B_WAITS_FOR_THREE_VILLAGERS =
            QuestPathParser.parse(new Gson().fromJson("""
                    {"id": "x", "batches": [
                      {"id": "a", "quests": [{"room": "questown:farm"}]},
                      {"id": "b", "opens_after": ["a"],
                       "when": {"villagers_at_least": 3},
                       "quests": [{"room": "questown:bedroom"}]}]}""",
                    JsonObject.class));

    private static final Set<String> A_DONE = Set.of("a");

    @ParameterizedTest(name = "{0} villagers post {1}")
    @CsvSource({"2, ''", "3, b"})
    void toPost_holdsABatchUntilItsWhenHolds(int villagers, String posted) {
        List<String> ids = QuestPathProgress.toPost(
                        B_WAITS_FOR_THREE_VILLAGERS, A_DONE, A_DONE,
                        TestTownFacts.withVillagers(villagers)
                ).stream()
                .map(QuestPath.Batch::id)
                .toList();

        Assertions.assertEquals(
                posted.isEmpty() ? List.of() : List.of(posted), ids
        );
    }

    @Test
    void finished_isFalseWhileABatchWaitsOnItsWhen_soThePathStaysOpen() {
        Assertions.assertFalse(QuestPathProgress.finished(
                B_WAITS_FOR_THREE_VILLAGERS, A_DONE, A_DONE
        ));
    }
}
