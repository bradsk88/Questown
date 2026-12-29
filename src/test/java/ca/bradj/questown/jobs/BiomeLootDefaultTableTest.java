package ca.bradj.questown.jobs;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

class BiomeLootDefaultTableTest {

    private static final Path DATA =
            Path.of("src/main/resources/data/questown");

    @Test
    void everyBiomeLootJob_hasItsDefaultTable_elseTripsBringForage()
            throws IOException {
        Assertions.assertEquals(List.of(), jobsMissingTheirDefaultTable());
    }

    private static List<String> jobsMissingTheirDefaultTable()
            throws IOException {
        List<String> missing = new ArrayList<>();
        try (var files = Files.list(DATA.resolve("questown_jobs"))) {
            for (Path job : files.toList()) {
                defaultTableIfBiomeLoot(job)
                        .filter(table -> !tableExists(table))
                        .ifPresent(table -> missing.add(
                                job.getFileName() + " -> " + table));
            }
        }
        return missing;
    }

    private static Optional<String> defaultTableIfBiomeLoot(Path job)
            throws IOException {
        JsonObject result = read(job).getAsJsonObject("result");
        if (!"biome_loot".equals(result.get("type").getAsString())) {
            return Optional.empty();
        }
        return Optional.of(result.get("default").getAsString());
    }

    private static boolean tableExists(String table) {
        Path tables = DATA.resolve("loot_tables");
        return Files.exists(tables.resolve(table + ".json"));
    }

    private static JsonObject read(Path f) throws IOException {
        String json = Files.readString(f, StandardCharsets.UTF_8);
        return new Gson().fromJson(json, JsonObject.class);
    }
}
