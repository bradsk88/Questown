package ca.bradj.questown.blocks;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class TownCraftingDataTest {

    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path RECIPES =
            RESOURCES.resolve("data/questown/recipes");
    private static final Path TOWN_CRAFTING = RECIPES.resolve("town_crafting");
    private static final Path EN_US =
            RESOURCES.resolve("assets/questown/lang/en_us.json");
    private static final String WAITS = "waits_for_a_room_that_needs_it";
    private static final String PAST_ONBOARDING = "past_onboarding_only";

    @Test
    void everyRoomGatedRow_isInSomeRoom_elseItsRowNeverShows()
            throws IOException {
        Set<String> roomIngredients = roomIngredientItems();
        for (JsonObject row : rows()) {
            if (!row.has(WAITS) || !row.get(WAITS).getAsBoolean()) {
                continue;
            }
            String result = result(row);
            Assertions.assertTrue(
                    roomIngredients.contains(result),
                    result + " is in no room recipe"
            );
        }
    }

    @Test
    void everyPastOnboardingRowARoomNeeds_alsoWaitsForThatRoom_elseOnboardingRoomsCannotBeBuilt()
            throws IOException {
        Set<String> roomIngredients = roomIngredientItems();
        for (JsonObject row : rows()) {
            if (!isSet(row, PAST_ONBOARDING)) {
                continue;
            }
            String result = result(row);
            if (!roomIngredients.contains(result)) {
                continue;
            }
            Assertions.assertTrue(isSet(row, WAITS), result);
        }
    }

    private static boolean isSet(JsonObject row, String flag) {
        return row.has(flag) && row.get(flag).getAsBoolean();
    }

    @Test
    void everyHint_hasAnEnglishLine_soNoRawKeyShows() throws IOException {
        JsonObject lang = read(EN_US);
        for (JsonObject row : rows()) {
            if (!row.has("hint")) {
                continue;
            }
            String key = row.get("hint").getAsString();
            Assertions.assertTrue(lang.has(key), key);
        }
    }

    @Test
    void rowOrders_areUnique_soEachRowHasOneSpotInTheTab()
            throws IOException {
        Set<Integer> seen = new HashSet<>();
        for (JsonObject row : rows()) {
            int order = row.get("order").getAsInt();
            Assertions.assertTrue(seen.add(order), "order " + order);
        }
    }

    static List<String> results() throws IOException {
        List<String> out = new ArrayList<>();
        for (JsonObject row : rows()) {
            out.add(result(row));
        }
        return out;
    }

    private static String result(JsonObject row) {
        return row.getAsJsonObject("result").get("item").getAsString();
    }

    private static List<JsonObject> rows() throws IOException {
        List<JsonObject> out = new ArrayList<>();
        try (var files = Files.list(TOWN_CRAFTING)) {
            for (Path f : files.toList()) {
                JsonObject row = read(f);
                Assertions.assertEquals(
                        "questown:town_crafting",
                        row.get("type").getAsString(),
                        f.getFileName().toString()
                );
                out.add(row);
            }
        }
        Assertions.assertFalse(out.isEmpty());
        return out;
    }

    private static Set<String> roomIngredientItems() throws IOException {
        Set<String> items = new HashSet<>();
        try (var files = Files.list(RECIPES)) {
            for (Path f : files.filter(Files::isRegularFile).toList()) {
                JsonObject recipe = read(f);
                String type = recipe.get("type").getAsString();
                if (!"roomrecipes:room".equals(type)) {
                    continue;
                }
                items.addAll(itemIngredients(recipe));
            }
        }
        return items;
    }

    private static List<String> itemIngredients(JsonObject roomRecipe) {
        List<String> items = new ArrayList<>();
        for (JsonElement e : roomRecipe.getAsJsonArray("ingredients")) {
            JsonObject ingredient = e.getAsJsonObject();
            if (ingredient.has("item")) {
                items.add(ingredient.get("item").getAsString());
            }
        }
        return items;
    }

    private static JsonObject read(Path f) throws IOException {
        String json = Files.readString(f, StandardCharsets.UTF_8);
        return new Gson().fromJson(json, JsonObject.class);
    }
}
