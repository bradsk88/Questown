package ca.bradj.questown.jobs.declarative;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Job-specific behaviour belongs in special rule handlers, not in the classes every job runs through. */
class RootJobClassesNameNoJobTest {

    private static final Path DIR = Path.of("src/main/java/ca/bradj/questown/jobs/declarative");

    private static final List<String> ROOT_CLASSES = List.of(
            "AbstractWorldInteraction.java",
            "RealtimeWorldInteraction.java",
            "TimeWarpWorldInteraction.java",
            "AbstractWorkWI.java",
            "DeclarativeJob.java"
    );

    private static final Pattern JOB_CHECK = Pattern.compile(
            "rootId\\(\\)|new JobID\\(\"|\"(hunter|gatherer|farmer|cook|baker|crafter|smelter|miner|fisher|arborist|organizer|explorer|blacksmith)[/\"]"
    );

    @Test
    void rootJobClassesNameNoJob() throws IOException {
        List<String> found = new ArrayList<>();
        for (String name : ROOT_CLASSES) {
            List<String> lines = Files.readAllLines(DIR.resolve(name));
            for (int i = 0; i < lines.size(); i++) {
                if (JOB_CHECK.matcher(lines.get(i)).find()) {
                    found.add(name + ":" + (i + 1) + ": " + lines.get(i).strip());
                }
            }
        }
        Assertions.assertTrue(found.isEmpty(),
                "Job-specific checks in root job classes; move them into a special rule handler:\n"
                        + String.join("\n", found));
    }
}
