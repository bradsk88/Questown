package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.profiling.InactiveProfiler;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

class PathFileListenerTest {

    private static List<String> loadedIds(String fileJson) {
        List<ImmutableList<QuestPath>> handedOn = new ArrayList<>();
        PathFileListener listener = new PathFileListener(
                "questown_test", handedOn::add
        );
        Map<ResourceLocation, JsonElement> files = Map.of(
                new ResourceLocation("questown", "test"),
                JsonParser.parseString(fileJson)
        );

        listener.apply(files, null, InactiveProfiler.INSTANCE);

        return handedOn.get(0).stream().map(QuestPath::id).toList();
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
            "a valid file is handed on | true"
                    + " | {\"id\": \"questown:test\", \"batches\": [{\"id\":"
                    + " \"a\", \"quests\": [{\"room\": \"questown:farm\"}]}]}",
            "a file that fails validation is skipped | false"
                    + " | {\"id\": \"questown:test\", \"batches\": [{\"id\":"
                    + " \"a\", \"quests\": []}]}",
            "a file that fails to parse is skipped | false"
                    + " | [\"not an object\"]",
    })
    void apply_handsOnOnlyTheFilesThatLoad_soABadFileCostsOnlyItself(
            String reason,
            boolean handedOn,
            String fileJson
    ) {
        List<String> expected = handedOn
                ? List.of("questown:test")
                : List.of();

        Assertions.assertEquals(expected, loadedIds(fileJson), reason);
    }
}
