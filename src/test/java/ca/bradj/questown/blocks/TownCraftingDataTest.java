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

    private static final Path RECIPES = Path.of("src/main/resources/data/questown/recipes");
    private static final Path TOWN_CRAFTING = RECIPES.resolve("town_crafting");
    private static final Path EN_US = Path.of("src/main/resources/assets/questown/lang/en_us.json");

    @Test
    void everyRowWaitingForARoom_isAnIngredientOfSomeRoom() throws IOException {
        Set<String> roomIngredients = roomIngredientItems();
        for (JsonObject row : rows()) {
            if (row.has("waits_for_a_room_that_needs_it") && row.get("waits_for_a_room_that_needs_it").getAsBoolean()) {
                String result = result(row);
                Assertions.assertTrue(roomIngredients.contains(result), result + " is in no room recipe, so its row never shows");
            }
        }
    }

    @Test
    void everyHint_hasAnEnglishLine() throws IOException {
        JsonObject lang = read(EN_US);
        for (JsonObject row : rows()) {
            if (row.has("hint")) {
                Assertions.assertTrue(lang.has(row.get("hint").getAsString()), row.get("hint").getAsString());
            }
        }
    }

    @Test
    void rowOrders_areUnique() throws IOException {
        Set<Integer> seen = new HashSet<>();
        for (JsonObject row : rows()) {
            Assertions.assertTrue(seen.add(row.get("order").getAsInt()), "order " + row.get("order") + " repeats");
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
                Assertions.assertEquals("questown:town_crafting", row.get("type").getAsString(), f.getFileName().toString());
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
                if (!"roomrecipes:room".equals(recipe.get("type").getAsString())) {
                    continue;
                }
                for (JsonElement e : recipe.getAsJsonArray("ingredients")) {
                    JsonObject ing = e.getAsJsonObject();
                    if (ing.has("item")) {
                        items.add(ing.get("item").getAsString());
                    }
                }
            }
        }
        return items;
    }

    private static JsonObject read(Path f) throws IOException {
        return new Gson().fromJson(Files.readString(f, StandardCharsets.UTF_8), JsonObject.class);
    }
}
