package ca.bradj.questown.jobs;

import ca.bradj.questown.jobs.gatherer.GathererUnmappedShovelWorkFullDay;
import ca.bradj.questown.jobs.gatherer.GathererUnmappedShovelWorkHalfDay;
import ca.bradj.questown.jobs.gatherer.GathererUnmappedShovelWorkQtrDay;
import ca.bradj.questown.jobs.production.ProductionStatus;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

class SnackAndPackedFoodDataTest {

    private static final String JOBS_PATH = "data/questown/questown_jobs/";
    private static final String EAT_RULE = "eat_consumed_food";
    private static final Gson GSON = new Gson();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void snackJob_isACookStarter_soEveryNewCookCanMakeSnacks() {
        JsonObject job = readJson(JOBS_PATH + "cook_snack.json");

        Assertions.assertEquals("cook/snack", job.get("id").getAsString());
        Assertions.assertTrue(job.get("unlocked_with_root_job").getAsBoolean());
        Assertions.assertEquals("cook/extract", job.get("parent").getAsString());
    }

    @Test
    void snackJob_loadsAnyRawMeatIntoTheFurnace_andMarksTheLoadAsSnacks() {
        JsonObject job = readJson(JOBS_PATH + "cook_snack.json");
        JsonObject loadState = job.getAsJsonArray("work_states")
                                  .get(1)
                                  .getAsJsonObject();

        Assertions.assertEquals(
                "#questown:villager_snack_meat",
                loadState.get("ingredients").getAsString()
        );
        Assertions.assertEquals(
                List.of("insert_into_slot_0", "mark_snack_batch"),
                rulesAt(job, "processing_state", "1")
        );
    }

    static Stream<Arguments> designedTags() {
        return Stream.of(
                Arguments.of("villager_snack_meat", List.of(
                        "minecraft:beef",
                        "minecraft:porkchop",
                        "minecraft:mutton",
                        "minecraft:chicken",
                        "minecraft:rabbit"
                )),
                Arguments.of("villager_half_meals", List.of(
                        "questown:villager_snack",
                        "#questown:villager_raw_food"
                ))
        );
    }

    @ParameterizedTest(name = "#questown:{0}")
    @MethodSource("designedTags")
    void tag_holdsExactlyItsDesignedValues(String tag, List<String> expected) {
        Assertions.assertEquals(expected, tagValues(tag));
    }

    @Test
    void snack_isVillagerFood_soHuntersCanPackIt() {
        Assertions.assertTrue(
                tagValues("villager_food").contains("questown:villager_snack")
        );
    }

    @Test
    void everyTripThatPacksFood_eatsItOnReturn_andNoneUsesAFixedHungerFill()
            throws IOException {
        List<JsonObject> packers = jobsPackingFood();

        Assertions.assertEquals(
                10,
                packers.size(),
                "hunter, gatherer and miner half- and full-day trips"
        );
        for (JsonObject job : packers) {
            String id = job.get("id").getAsString();
            Assertions.assertTrue(
                    rulesAt(job, "core_state", "EXTRACTING_PRODUCT").contains(EAT_RULE),
                    id + " eats its packed food on return"
            );
            Assertions.assertFalse(
                    job.toString().contains("hunger_fill"),
                    id + " still names a fixed hunger fill"
            );
        }
    }

    static Stream<Arguments> shovelTrips() {
        return Stream.of(
                Arguments.of("quarter day", GathererUnmappedShovelWorkQtrDay.SPECIAL_RULES),
                Arguments.of("half day", GathererUnmappedShovelWorkHalfDay.SPECIAL_RULES),
                Arguments.of("full day", GathererUnmappedShovelWorkFullDay.SPECIAL_RULES)
        );
    }

    @ParameterizedTest(name = "{0} shovel trip")
    @MethodSource("shovelTrips")
    void everyShovelTrip_eatsItsPackedFoodOnReturn(
            String trip,
            Map<ProductionStatus, Collection<String>> rules
    ) {
        Collection<String> onReturn = rules.get(ProductionStatus.EXTRACTING_PRODUCT);

        Assertions.assertNotNull(onReturn, trip);
        Assertions.assertTrue(onReturn.contains(EAT_RULE), trip);
    }

    private static List<JsonObject> jobsPackingFood() throws IOException {
        try (Stream<Path> files = Files.list(resourceDir(JOBS_PATH))) {
            return files.map(SnackAndPackedFoodDataTest::readJson)
                        .filter(SnackAndPackedFoodDataTest::packsFood)
                        .toList();
        }
    }

    private static boolean packsFood(JsonObject job) {
        if (!job.has("work_states")) {
            return false;
        }
        for (JsonElement state : job.getAsJsonArray("work_states")) {
            JsonElement ingredients = state.getAsJsonObject().get("ingredients");
            if (ingredients == null) {
                continue;
            }
            if ("#questown:villager_food".equals(ingredients.getAsString())) {
                return true;
            }
        }
        return false;
    }

    private static List<String> rulesAt(
            JsonObject job,
            String type,
            String state
    ) {
        for (JsonElement el : job.getAsJsonArray("special")) {
            JsonObject special = el.getAsJsonObject();
            if (!type.equals(special.get("type").getAsString())) {
                continue;
            }
            if (state.equals(special.get("state").getAsString())) {
                return asStrings(special.getAsJsonArray("rules"));
            }
        }
        return List.of();
    }

    private static List<String> tagValues(String tag) {
        String path = "data/questown/tags/items/" + tag + ".json";
        JsonObject tagJson = readJson(path);
        return asStrings(tagJson.getAsJsonArray("values"));
    }

    private static List<String> asStrings(JsonArray elements) {
        List<String> strings = new ArrayList<>();
        elements.forEach(e -> strings.add(e.getAsString()));
        return strings;
    }

    private static Path resourceDir(String path) {
        URL url = SnackAndPackedFoodDataTest.class.getClassLoader().getResource(path);
        Assertions.assertNotNull(url, "resource dir not found: " + path);
        try {
            return Path.of(url.toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static JsonObject readJson(Path file) {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return GSON.fromJson(r, JsonObject.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read " + file, e);
        }
    }

    private static JsonObject readJson(String resourcePath) {
        ClassLoader loader = SnackAndPackedFoodDataTest.class.getClassLoader();
        try (InputStream is = loader.getResourceAsStream(resourcePath)) {
            Assertions.assertNotNull(is, "resource not found: " + resourcePath);
            InputStreamReader reader = new InputStreamReader(is, StandardCharsets.UTF_8);
            return GSON.fromJson(reader, JsonObject.class);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read " + resourcePath, e);
        }
    }
}
