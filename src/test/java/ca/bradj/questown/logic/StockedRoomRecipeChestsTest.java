package ca.bradj.questown.logic;

import ca.bradj.questown.ForgeChestTags;
import ca.bradj.questown.jobs.StockJobFiles;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

/**
 * A stocked room's chest is where its stock jobs put items, so the room
 * takes only chests with items of their own. A room that upgrades it takes
 * the same chests, or it would stop counting as its upgrade.
 */
class StockedRoomRecipeChestsTest {

    private static final Path RECIPES =
            Path.of("src/main/resources/data/questown/recipes");
    private static final Gson GSON = new Gson();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void bindForgeChestTags() {
        ForgeChestTags.bind();
    }

    static Stream<String> stockedRoomsAndUpgrades() {
        Map<String, List<List<String>>> recipes = recipeItemIds();
        Set<String> out = new LinkedHashSet<>(stockedRooms());
        for (String base : stockedRooms()) {
            List<List<String>> ingredients = recipes.get(base);
            out.addAll(RoomRecipes.upgradeCandidates(ingredients, recipes));
        }
        return out.stream();
    }

    @Test
    void stockedRoomsAndUpgrades_includeEveryKnownOne_soTheCasesAreNotEmpty() {
        Assertions.assertTrue(
                stockedRoomsAndUpgrades().toList().containsAll(List.of(
                        "breadmaker_stocked", "bakery_stocked",
                        "kitchen_stocked", "essential_cabin",
                        "smithy_stocked", "weapon_display", "grand_smithy"
                )),
                stockedRoomsAndUpgrades().toList().toString()
        );
    }

    @ParameterizedTest
    @MethodSource("stockedRoomsAndUpgrades")
    void stockedRoom_takesAChestNotAnEnderChest_soItsStockJobsHaveOneToFill(
            String room
    ) {
        JsonObject chest = chestEntry(read(RECIPES.resolve(room + ".json")))
                .orElseThrow(() -> new AssertionError(room + " has no chest"));
        String tag = chest.get("tag").getAsString();
        Ingredient chests = Ingredient.of(
                ItemTags.create(new ResourceLocation(tag)));
        Assertions.assertFalse(chests.test(new ItemStack(Items.ENDER_CHEST)));
        Assertions.assertTrue(chests.test(new ItemStack(Items.CHEST)));
    }

    /** Stock job rooms, and the recipes named stocked that hold a chest. */
    private static Set<String> stockedRooms() {
        Set<String> out = new LinkedHashSet<>();
        for (JsonObject job : StockJobFiles.fillingAContainer().values()) {
            String room = job.get("room").getAsString();
            out.add(new ResourceLocation(room).getPath());
        }
        for (Path f : recipeFiles()) {
            String name = recipeName(f);
            if (name.endsWith("_stocked") && chestEntry(read(f)).isPresent()) {
                out.add(name);
            }
        }
        return out;
    }

    /** Recipe name to its ingredients as item ids, as TownQuests sees them. */
    private static Map<String, List<List<String>>> recipeItemIds() {
        Map<String, List<List<String>>> out = new LinkedHashMap<>();
        for (Path f : recipeFiles()) {
            JsonObject recipe = read(f);
            if (recipe.has("ingredients")) {
                out.put(recipeName(f), ingredientItemIds(recipe));
            }
        }
        return out;
    }

    private static List<List<String>> ingredientItemIds(JsonObject recipe) {
        List<List<String>> out = new ArrayList<>();
        for (JsonElement e : recipe.getAsJsonArray("ingredients")) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("item")) {
                out.add(List.of(o.get("item").getAsString()));
                continue;
            }
            String tag = o.get("tag").getAsString();
            if (tag.startsWith(ForgeChestTags.ALL)) {
                out.add(List.copyOf(ForgeChestTags.itemIds(tag)));
                continue;
            }
            out.add(List.of("#" + tag));
        }
        return out;
    }

    private static Optional<JsonObject> chestEntry(JsonObject recipe) {
        if (!recipe.has("ingredients")) {
            return Optional.empty();
        }
        for (JsonElement e : recipe.getAsJsonArray("ingredients")) {
            JsonObject o = e.getAsJsonObject();
            String tag = o.has("tag") ? o.get("tag").getAsString() : "";
            if (tag.startsWith(ForgeChestTags.ALL)) {
                return Optional.of(o);
            }
        }
        return Optional.empty();
    }

    private static String recipeName(Path file) {
        return file.getFileName().toString().replace(".json", "");
    }

    private static List<Path> recipeFiles() {
        try (var files = Files.list(RECIPES)) {
            return files.filter(p -> p.toString().endsWith(".json"))
                        .sorted()
                        .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to list " + RECIPES, e);
        }
    }

    private static JsonObject read(Path file) {
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            return GSON.fromJson(json, JsonObject.class);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read " + file, e);
        }
    }
}
