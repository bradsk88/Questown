package ca.bradj.questown.town.quests.paths;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Set;
import java.util.stream.Stream;

/** Reading a path file's values, each by the type it must have. */
class PathJsonTest {

    private static JsonObject json(String text) {
        return new Gson().fromJson(text, JsonObject.class);
    }

    @ParameterizedTest(name = "{0} reads as {1}")
    @CsvSource(delimiter = '|', value = {
            "{}                  | false",
            "{\"arrival\": true}  | true",
            "{\"arrival\": false} | false"
    })
    void isTrue_readsAnAbsentKeyAsFalse_andABooleanAsItself(
            String text,
            boolean expected
    ) {
        Assertions.assertEquals(
                expected, PathJson.isTrue(json(text), "arrival")
        );
    }

    @Test
    void rejectUnknownKeys_acceptsAnObjectOfKnownKeys() {
        Assertions.assertDoesNotThrow(() -> PathJson.rejectUnknownKeys(
                "x/a", "when", json("{\"a\": 1}"), Set.of("a", "b")
        ));
    }

    static Stream<Arguments> valuesOfTheWrongType() {
        return Stream.of(
                Arguments.of("a quoted boolean would read as false",
                        (Executable) () -> PathJson.isTrue(
                                json("{\"arrival\": \"true\"}"), "arrival"
                        )),
                Arguments.of("a number is not a string",
                        (Executable) () -> PathJson.string(
                                json("{\"id\": 3}"), "id"
                        )),
                Arguments.of("a missing string is not empty",
                        (Executable) () -> PathJson.string(
                                json("{}"), "id"
                        )),
                Arguments.of("an object is not an array",
                        (Executable) () -> PathJson.array(
                                json("{\"batches\": {}}"), "batches"
                        )),
                Arguments.of("an array entry that is a string, not an object",
                        (Executable) () -> PathJson.objectIn(
                                "x", "batches", new JsonPrimitive("a")
                        )),
                Arguments.of("an array entry that is a number, not a string",
                        (Executable) () -> PathJson.stringIn(
                                "x/a", "opens_after", new JsonPrimitive(1)
                        )),
                Arguments.of("a misspelt key is not dropped",
                        (Executable) () -> PathJson.rejectUnknownKeys(
                                "x/a", "when", json("{\"c\": 1}"),
                                Set.of("a", "b")
                        ))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("valuesOfTheWrongType")
    void eachRead_failsOnAValueOfTheWrongType(
            String reason,
            Executable read
    ) {
        Assertions.assertThrows(
                IllegalArgumentException.class, read, reason
        );
    }
}
