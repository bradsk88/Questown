package ca.bradj.questown.jobs;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.jobs.declarative.TestTagResolver;
import com.google.gson.Gson;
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

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The cook's furnace template makes one job per item in its raw-food tag. */
class CookTemplateRecipesTest {

    private static final String TEMPLATE =
            "data/questown/questown_jobs/cook_simple_furnace_food.json";
    private static final String RAW_FOOD_TAG =
            "#questown:villager_simple_furnace_food_raw";

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @BeforeEach
    void bindRawFoodTagFromItsDataFile() {
        List<Holder<Item>> members = TestTagResolver.members(RAW_FOOD_TAG)
                .stream()
                .map(CookTemplateRecipesTest::itemHolder)
                .toList();
        Registry.ITEM.bindTags(Map.of(
                TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW,
                members
        ));
    }

    @Test
    void codAndSalmon_eachGetACookJob() {
        Set<JobID> jobs = loadTemplateJobs();

        JobID cod = new JobID("cook", "cod");
        JobID salmon = new JobID("cook", "salmon");
        Assertions.assertTrue(jobs.contains(cod), jobs::toString);
        Assertions.assertTrue(jobs.contains(salmon), jobs::toString);
    }

    @Test
    void tropicalFish_getsNoCookJob() {
        Set<JobID> jobs = loadTemplateJobs();

        JobID tropicalFish = new JobID("cook", "tropical_fish");
        JobID anyFish = new JobID("cook", "fish");
        Assertions.assertFalse(jobs.contains(tropicalFish), jobs::toString);
        Assertions.assertFalse(jobs.contains(anyFish), jobs::toString);
    }

    private static Set<JobID> loadTemplateJobs() {
        ResourceJobLoader.ReloadListener listener = ResourceJobLoader.LISTENER;
        Map<ResourceLocation, JsonElement> files = Map.of(
                new ResourceLocation("questown_jobs/cook_simple_furnace_food"),
                readJson(TEMPLATE)
        );
        listener.apply(files, null, InactiveProfiler.INSTANCE);
        return listener.getJobs().keySet();
    }

    private static Holder<Item> itemHolder(String itemId) {
        ResourceLocation id = new ResourceLocation(itemId);
        return Registry.ITEM.getHolderOrThrow(
                ResourceKey.create(Registry.ITEM_REGISTRY, id)
        );
    }

    private static JsonObject readJson(String resourcePath) {
        ClassLoader loader = CookTemplateRecipesTest.class.getClassLoader();
        try (InputStream is = loader.getResourceAsStream(resourcePath)) {
            Assertions.assertNotNull(is, "resource not found: " + resourcePath);
            InputStreamReader reader =
                    new InputStreamReader(is, StandardCharsets.UTF_8);
            return new Gson().fromJson(reader, JsonObject.class);
        } catch (IOException e) {
            throw new RuntimeException("Failed to read " + resourcePath, e);
        }
    }
}
