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

class BiomeLootDefaultTableTest {

    private static final Path DATA =
            Path.of("src/main/resources/data/questown");
    private static final Path JOBS = DATA.resolve("questown_jobs");
    private static final Path LOOT_TABLES = DATA.resolve("loot_tables");

    @Test
    void everyBiomeLootJob_hasItsDefaultTable_elseTripsBringForage()
            throws IOException {
        List<String> missing = new ArrayList<>();
        try (var files = Files.list(JOBS)) {
            for (Path f : files.toList()) {
                JsonObject result = read(f).getAsJsonObject("result");
                if (!"biome_loot".equals(result.get("type").getAsString())) {
                    continue;
                }
                String table = result.get("default").getAsString();
                if (!Files.exists(LOOT_TABLES.resolve(table + ".json"))) {
                    missing.add(f.getFileName() + " -> " + table);
                }
            }
        }
        Assertions.assertEquals(List.of(), missing);
    }

    private static JsonObject read(Path f) throws IOException {
        String json = Files.readString(f, StandardCharsets.UTF_8);
        return new Gson().fromJson(json, JsonObject.class);
    }
}
