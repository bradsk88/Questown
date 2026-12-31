package ca.bradj.questown.jobs;

import ca.bradj.questown.logic.RoomRecipes;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Stock jobs put items into the chest of a stocked room. An ender chest
 * holds no items of its own, so the jobs and the rooms they stock take
 * only chests that do: Forge's wooden chests.
 */
class StockedRoomChestsTest {

    private static final Path JOBS =
            Path.of("src/main/resources/data/questown/questown_jobs");
    private static final Path RECIPES =
            Path.of("src/main/resources/data/questown/recipes");
    private static final String WOODEN_CHESTS = "forge:chests/wooden";
    private static final String ALL_CHESTS = "forge:chests";
    private static final String FILLS_CONTAINER = "add_item_to_container";
    private static final String STOCKED_SUFFIX = "_stocked";
    private static final String ITEMS = "items";
    private static final String BLOCKS = "blocks";
    private static final BlockPos POS = new BlockPos(0, 64, 0);
    private static final Gson GSON = new Gson();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void bindForgeChestTags() {
        Map<net.minecraft.tags.TagKey<Item>, List<Holder<Item>>> items =
                new LinkedHashMap<>();
        Map<net.minecraft.tags.TagKey<Block>, List<Holder<Block>>> blocks =
                new LinkedHashMap<>();
        for (String tag : List.of(WOODEN_CHESTS, ALL_CHESTS)) {
            ResourceLocation id = new ResourceLocation(tag);
            items.put(ItemTags.create(id), holders(Registry.ITEM, ITEMS, tag));
            blocks.put(
                    BlockTags.create(id), holders(Registry.BLOCK, BLOCKS, tag));
        }
        Registry.ITEM.bindTags(items);
        Registry.BLOCK.bindTags(blocks);
    }

    @Test
    void forgeWoodenChests_holdChestAndTrappedChestOnly() {
        Assertions.assertEquals(
                Set.of("minecraft:chest", "minecraft:trapped_chest"),
                forgeTag(ITEMS, WOODEN_CHESTS)
        );
        Assertions.assertTrue(
                forgeTag(ITEMS, ALL_CHESTS).contains("minecraft:ender_chest"));
    }

    @Test
    void everyJobThatFillsAChest_takesOnlyWoodenChests() throws IOException {
        Map<String, JsonObject> fillers = jobsThatFillAContainer();
        Assertions.assertTrue(
                fillers.keySet().containsAll(List.of(
                        "baker_stock_wheat", "baker_stock_coal",
                        "cook_stock_fuel", "cook_stock_ingredients"
                )),
                fillers.keySet().toString()
        );
        fillers.forEach((file, job) -> Assertions.assertEquals(
                "#" + WOODEN_CHESTS,
                job.getAsJsonObject("block").get("id").getAsString(),
                file
        ));
    }

    @Test
    void loadedStockJobs_refuseAnEnderChestAsTheirBlock() throws IOException {
        Map<ResourceLocation, JsonElement> files = new LinkedHashMap<>();
        jobsThatFillAContainer().forEach((file, job) -> files.put(
                new ResourceLocation("questown_jobs/" + file), job));
        ResourceJobLoader.ReloadListener listener = ResourceJobLoader.LISTENER;
        listener.apply(files, null, InactiveProfiler.INSTANCE);

        for (String file : List.of("baker_stock_wheat", "cook_stock_fuel")) {
            String[] id = jobsThatFillAContainer().get(file).get("id")
                                                  .getAsString().split("/");
            Work job = listener.getJobs().get(new JobID(id[0], id[1]));
            Assertions.assertNotNull(job, file);
            Assertions.assertFalse(isJobBlock(job, Blocks.ENDER_CHEST), file);
            Assertions.assertTrue(isJobBlock(job, Blocks.CHEST), file);
            Assertions.assertTrue(isJobBlock(job, Blocks.TRAPPED_CHEST), file);
        }
    }

    @Test
    void stockedRoomsAndTheirUpgrades_refuseAnEnderChest() throws IOException {
        Set<String> rooms = stockedRoomsWithUpgrades();
        Assertions.assertTrue(rooms.containsAll(List.of(
                "breadmaker_stocked", "bakery_stocked",
                "kitchen_stocked", "essential_cabin",
                "smithy_stocked", "weapon_display", "grand_smithy"
        )), rooms.toString());
        for (String room : rooms) {
            Ingredient chest = chestIngredient(readRecipe(room));
            Assertions.assertFalse(
                    chest.test(new ItemStack(Items.ENDER_CHEST)), room);
            Assertions.assertTrue(chest.test(new ItemStack(Items.CHEST)), room);
        }
    }

    private static boolean isJobBlock(Work job, Block block) {
        return job.isJobBlockAt(
                ServerJobsRegistry.blockInfo(block.defaultBlockState(), null),
                POS
        );
    }

    /** Stock job rooms, recipes named stocked, and rooms upgrading them. */
    private static Set<String> stockedRoomsWithUpgrades() throws IOException {
        Set<String> bases = new LinkedHashSet<>();
        for (JsonObject job : jobsThatFillAContainer().values()) {
            bases.add(new ResourceLocation(job.get("room").getAsString())
                              .getPath());
        }
        Map<String, List<List<String>>> all = new LinkedHashMap<>();
        for (Path f : listJson(RECIPES)) {
            String name = f.getFileName().toString().replace(".json", "");
            JsonObject recipe = readJson(f);
            if (!recipe.has("ingredients")) {
                continue;
            }
            all.put(name, itemKeyStrings(recipe));
            if (name.endsWith(STOCKED_SUFFIX) && chestEntry(recipe) != null) {
                bases.add(name);
            }
        }
        Set<String> out = new LinkedHashSet<>(bases);
        for (String base : bases) {
            out.addAll(RoomRecipes.upgradeCandidates(all.get(base), all));
        }
        return out;
    }

    /** Each ingredient as item ids, Forge chest tags spelled out as in game. */
    private static List<List<String>> itemKeyStrings(JsonObject recipe) {
        List<List<String>> out = new ArrayList<>();
        for (JsonElement e : recipe.getAsJsonArray("ingredients")) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("item")) {
                out.add(List.of(o.get("item").getAsString()));
                continue;
            }
            String tag = o.get("tag").getAsString();
            if (tag.startsWith("forge:chests")) {
                out.add(List.copyOf(forgeTag(ITEMS, tag)));
                continue;
            }
            out.add(List.of("#" + tag));
        }
        return out;
    }

    private static Ingredient chestIngredient(JsonObject recipe) {
        JsonObject chest = chestEntry(recipe);
        Assertions.assertNotNull(chest, recipe.toString());
        String tag = chest.get("tag").getAsString();
        return Ingredient.of(ItemTags.create(new ResourceLocation(tag)));
    }

    private static JsonObject chestEntry(JsonObject recipe) {
        for (JsonElement e : recipe.getAsJsonArray("ingredients")) {
            JsonObject o = e.getAsJsonObject();
            String tag = o.has("tag") ? o.get("tag").getAsString() : "";
            if (tag.startsWith(ALL_CHESTS)) {
                return o;
            }
        }
        return null;
    }

    private static Map<String, JsonObject> jobsThatFillAContainer()
            throws IOException {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        for (Path f : listJson(JOBS)) {
            JsonObject job = readJson(f);
            if (job.has("special") && hasRule(job.getAsJsonArray("special"))) {
                out.put(f.getFileName().toString().replace(".json", ""), job);
            }
        }
        return out;
    }

    private static boolean hasRule(JsonArray special) {
        for (JsonElement s : special) {
            JsonArray rules = s.getAsJsonObject().getAsJsonArray("rules");
            for (JsonElement r : rules) {
                if (FILLS_CONTAINER.equals(r.getAsString())) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Forge's tag members in one registry, following the tags it names. */
    private static Set<String> forgeTag(String registry, String tag) {
        ResourceLocation id = new ResourceLocation(tag);
        String path = "data/" + id.getNamespace() + "/tags/" + registry + "/"
                + id.getPath() + ".json";
        Set<String> out = new LinkedHashSet<>();
        for (JsonElement v : readResource(path).getAsJsonArray("values")) {
            String member = v.getAsString();
            if (member.startsWith("#")) {
                out.addAll(forgeTag(registry, member.substring(1)));
                continue;
            }
            out.add(member);
        }
        return out;
    }

    private static <T> List<Holder<T>> holders(
            Registry<T> registry,
            String registryFolder,
            String tag
    ) {
        List<Holder<T>> out = new ArrayList<>();
        for (String member : forgeTag(registryFolder, tag)) {
            ResourceKey<T> key = ResourceKey.create(
                    registry.key(), new ResourceLocation(member));
            out.add(registry.getHolderOrThrow(key));
        }
        return out;
    }

    private static List<Path> listJson(Path dir) throws IOException {
        try (var files = Files.list(dir)) {
            return files.filter(p -> p.toString().endsWith(".json"))
                        .sorted()
                        .toList();
        }
    }

    private static JsonObject readRecipe(String name) throws IOException {
        return readJson(RECIPES.resolve(name + ".json"));
    }

    private static JsonObject readJson(Path file) throws IOException {
        String json = Files.readString(file, StandardCharsets.UTF_8);
        return GSON.fromJson(json, JsonObject.class);
    }

    private static JsonObject readResource(String path) {
        ClassLoader loader = StockedRoomChestsTest.class.getClassLoader();
        try (InputStream is = loader.getResourceAsStream(path)) {
            Assertions.assertNotNull(is, "resource not found: " + path);
            return GSON.fromJson(
                    new InputStreamReader(is, StandardCharsets.UTF_8),
                    JsonObject.class
            );
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + path, e);
        }
    }
}
