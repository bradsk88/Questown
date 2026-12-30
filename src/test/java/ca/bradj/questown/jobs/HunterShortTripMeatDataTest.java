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
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

/** The short hunt only brings back meat; the half and full day hunts keep the full tables. */
class HunterShortTripMeatDataTest {

    private static final Gson GSON = new Gson();
    private static final String JOBS = "data/questown/questown_jobs/";

    @Test
    void shortHuntUsesTheMeatTablesAndLongerHuntsDoNot() throws IOException, URISyntaxException {
        Assertions.assertEquals("jobs/hunter_sword_meat", prefix("hunter_unmapped_sword_short.json"));
        Assertions.assertEquals("jobs/hunter_sword", prefix("hunter_unmapped_sword_med.json"));
        Assertions.assertEquals("jobs/hunter_sword", prefix("hunter_unmapped_sword_full.json"));
    }

    @Test
    void everyMeatTableDropsOnlyRawFoodAndMatchesAFullTable() throws IOException, URISyntaxException {
        Set<String> rawFood = new HashSet<>();
        for (JsonElement e : read(resource("data/questown/tags/items/villager_raw_food.json")).getAsJsonArray("values")) {
            rawFood.add(e.getAsString());
        }
        Path meatDir = resource("data/questown/loot_tables/jobs/hunter_sword_meat");
        Path fullDir = resource("data/questown/loot_tables/jobs/hunter_sword");
        List<Path> tables;
        try (Stream<Path> files = Files.walk(meatDir)) {
            tables = files.filter(f -> f.toString().endsWith(".json")).toList();
        }
        Assertions.assertTrue(tables.size() >= 9, "meat tables found: " + tables.size());
        for (Path p : tables) {
            Assertions.assertTrue(Files.exists(fullDir.resolve(meatDir.relativize(p))), "no full table for " + p);
            JsonObject pool = read(p).getAsJsonArray("pools").get(0).getAsJsonObject();
            Assertions.assertFalse(pool.getAsJsonArray("entries").isEmpty(), p.getFileName() + " has no entries");
            for (JsonElement e : pool.getAsJsonArray("entries")) {
                String name = e.getAsJsonObject().get("name").getAsString();
                Assertions.assertTrue(rawFood.contains(name), p.getFileName() + " drops " + name);
            }
        }
    }

    private static String prefix(String job) throws IOException, URISyntaxException {
        return read(resource(JOBS + job)).getAsJsonObject("result").get("prefix").getAsString();
    }

    private static Path resource(String path) throws URISyntaxException {
        URL url = HunterShortTripMeatDataTest.class.getClassLoader().getResource(path);
        Assertions.assertNotNull(url, path);
        return Path.of(url.toURI());
    }

    private static JsonObject read(Path p) throws IOException {
        try (Reader r = Files.newBufferedReader(p, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, JsonObject.class);
        }
    }
}
