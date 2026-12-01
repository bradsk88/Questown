package ca.bradj.questown.commands;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A command must not complete a quest or grant progress the villagers didn't earn: a stuck playtest
 * would use it instead of finding the bug. Autotest fixtures ({@code commands/test}) set up their
 * scenarios this way on purpose.
 */
class DevCommandsFakeNoProgressTest {

    private static final Path DIR = Path.of("src/main/java/ca/bradj/questown/commands");

    private static final Pattern FAKES_PROGRESS = Pattern.compile(
            "processLootQuests\\(|markRecipeAsComplete\\(|grantBlockOfProgress\\(|setFirstHunterLootGuaranteeFired\\("
    );

    @Test
    void commandsFakeNoProgress() throws IOException {
        List<String> found = new ArrayList<>();
        try (Stream<Path> files = Files.list(DIR)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".java")).toList()) {
                List<String> lines = Files.readAllLines(f);
                for (int i = 0; i < lines.size(); i++) {
                    if (FAKES_PROGRESS.matcher(lines.get(i)).find()) {
                        found.add(f.getFileName() + ":" + (i + 1) + ": " + lines.get(i).strip());
                    }
                }
            }
        }
        Assertions.assertTrue(found.isEmpty(), "Commands that fake progress:\n" + String.join("\n", found));
    }
}
