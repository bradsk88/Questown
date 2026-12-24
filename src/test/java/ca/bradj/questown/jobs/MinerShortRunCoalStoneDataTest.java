package ca.bradj.questown.jobs;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** The short mining run brings back coal two times in three and cobblestone otherwise; longer runs keep the full table. */
class MinerShortRunCoalStoneDataTest {

    private static final Gson GSON = new Gson();
    private static final String JOBS = "data/questown/questown_jobs/";

    @Test
    void shortRunUsesItsOwnTableAndLongerRunsDoNot() throws IOException, URISyntaxException {
        Assertions.assertEquals("jobs/miner_short", prefix("miner_short.json"));
        Assertions.assertEquals("jobs/miner", prefix("miner_half_day.json"));
        Assertions.assertEquals("jobs/miner", prefix("miner_full_day.json"));
    }

    @Test
    void shortRunTableIsTwoCoalToOneCobblestone() throws IOException, URISyntaxException {
        JsonObject pool = read(resource("data/questown/loot_tables/jobs/miner_short/default.json"))
                .getAsJsonArray("pools").get(0).getAsJsonObject();
        Map<String, Integer> weights = new HashMap<>();
        for (JsonElement e : pool.getAsJsonArray("entries")) {
            JsonObject entry = e.getAsJsonObject();
            weights.put(entry.get("name").getAsString(), entry.get("weight").getAsInt());
        }
        Assertions.assertEquals(Map.of("minecraft:coal", 2, "minecraft:cobblestone", 1), weights);
    }

    private static String prefix(String job) throws IOException, URISyntaxException {
        return read(resource(JOBS + job)).getAsJsonObject("result").get("prefix").getAsString();
    }

    private static Path resource(String path) throws URISyntaxException {
        URL url = MinerShortRunCoalStoneDataTest.class.getClassLoader().getResource(path);
        Assertions.assertNotNull(url, path);
        return Path.of(url.toURI());
    }

    private static JsonObject read(Path p) throws IOException {
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, JsonObject.class);
        }
    }
}
