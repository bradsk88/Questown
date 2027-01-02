package ca.bradj.questown.jobs;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.declarative.TestTagResolver;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.profiling.InactiveProfiler;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The cook template expands to one job per raw food; only the one in {@code starter_recipes} joins a new cook's starting jobs. */
class CookTemplateTest {

    private static final String JOBS_PATH = "data/questown/questown_jobs/";
    private static final String TEMPLATE_NAME = "cook_simple_furnace_food";
    private static final Gson GSON = new Gson();

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void bindRawFoodTagFromItsDataFile() {
        List<Holder<Item>> members = TestTagResolver
                .members("#questown:villager_simple_furnace_food_raw")
                .stream()
                .map(CookTemplateTest::itemHolder)
                .toList();
        net.minecraft.core.registries.BuiltInRegistries.ITEM.bindTags(Map.of(
                TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW,
                members
        ));
    }

    /** The template file lists mutton, and only mutton, as the starter. */
    @Test
    void template_listsMuttonInStarterRecipes() {
        JsonObject raw = readJson(JOBS_PATH + "cook_simple_furnace_food.json");
        JsonArray starters = raw.getAsJsonArray("starter_recipes");
        List<String> starterNames = java.util.stream.StreamSupport.stream(starters.spliterator(), false).map(JsonElement::getAsString).toList();
        Assertions.assertNotNull(starters,
                "cook_simple_furnace_food.json must carry a starter_recipes list: every cook needs a starter recipe");
        Assertions.assertTrue(starterNames.size() >= 1, "starter_recipes must be non-empty");
        Assertions.assertTrue(starterNames.contains("mutton"),
                "mutton is the starter recipe (the first hunter's guaranteed simple-furnace food)");
        Assertions.assertFalse(starterNames.contains("beef"),
                "beef stays progression-gated; a blanket starter list is the rejected bulk grant");
    }

    @Test
    void codAndSalmon_eachGetACookJob_becauseTheyAreInTheRawFoodTag() {
        Set<JobID> jobs = loadTemplateJobs();

        JobID cod = new JobID("cook", "cod");
        JobID salmon = new JobID("cook", "salmon");
        Assertions.assertTrue(jobs.contains(cod), jobs::toString);
        Assertions.assertTrue(jobs.contains(salmon), jobs::toString);
    }

    @Test
    void tropicalFish_getsNoCookJob_becauseItHasNoPlaceInTheRawFoodTag() {
        Set<JobID> jobs = loadTemplateJobs();

        JobID tropicalFish = new JobID("cook", "tropical_fish");
        Assertions.assertFalse(jobs.contains(tropicalFish), jobs::toString);
    }

    @Test
    void template_makesNoCookFishJob_becauseFishIsSplitIntoCodAndSalmon() {
        Set<JobID> jobs = loadTemplateJobs();

        JobID anyFish = new JobID("cook", "fish");
        Assertions.assertFalse(jobs.contains(anyFish), jobs::toString);
    }

    private static Set<JobID> loadTemplateJobs() {
        ResourceJobLoader.ReloadListener listener = ResourceJobLoader.LISTENER;
        Map<ResourceLocation, JsonElement> files = Map.of(
                new ResourceLocation("questown_jobs/" + TEMPLATE_NAME),
                readJson(JOBS_PATH + TEMPLATE_NAME + ".json")
        );
        listener.apply(files, null, InactiveProfiler.INSTANCE);
        return listener.getJobs().keySet();
    }

    private static Holder<Item> itemHolder(String itemId) {
        ResourceLocation id = new ResourceLocation(itemId);
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getHolderOrThrow(
                ResourceKey.create(net.minecraft.core.registries.Registries.ITEM, id)
        );
    }

    private static JsonObject readJson(String resourcePath) {
        ClassLoader loader = CookTemplateTest.class.getClassLoader();
        try (InputStream is = loader.getResourceAsStream(resourcePath)) {
            Assertions.assertNotNull(is, "resource not found: " + resourcePath);
            return GSON.fromJson(new InputStreamReader(is, StandardCharsets.UTF_8), JsonObject.class);
        } catch (java.io.IOException e) {
            throw new RuntimeException("Failed to read " + resourcePath, e);
        }
    }
}
