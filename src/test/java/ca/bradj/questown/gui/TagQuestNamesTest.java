package ca.bradj.questown.gui;

import ca.bradj.questown.core.init.TagsInit;
import ca.bradj.questown.loader.Loader;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/** Every tag a quest asks for has a "#namespace:path" name in en_us, so its card never shows the path in words. */
class TagQuestNamesTest {

    private static final Path LANG = Path.of("src/main/resources/assets/questown/lang/en_us.json");
    private static final Path PATHS = Path.of("src/main/resources/data/questown/questown_paths");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void everyQuestTag_hasAnEnUsName() throws IOException {
        JsonObject lang = read(LANG);
        Set<String> tags = new TreeSet<>();
        codeTags().forEach(t -> tags.add(t.toString()));
        tags.addAll(pathDataTags());
        Assertions.assertTrue(tags.contains("minecraft:saplings"), "path data should ask for saplings: " + tags);
        List<String> missing = new ArrayList<>();
        for (String tag : tags) {
            if (!lang.has("#" + tag)) {
                missing.add("#" + tag);
            }
        }
        Assertions.assertEquals(List.of(), missing, "add these to en_us.json");
    }

    @Test
    void questTagNames() throws IOException {
        JsonObject lang = read(LANG);
        Assertions.assertEquals("Raw Food", lang.get("#questown:villager_simple_furnace_food_raw").getAsString());
        Assertions.assertEquals("Food", lang.get("#questown:villager_food").getAsString());
        Assertions.assertEquals("Cooked Food", lang.get("#questown:villager_cooked_food").getAsString());
        Assertions.assertEquals("Saplings", lang.get("#minecraft:saplings").getAsString());
    }

    /** The tags TownQuests posts quests for in code. Read after bootstrap: TagsInit needs the registries. */
    private static List<ResourceLocation> codeTags() {
        return List.of(
                TagsInit.Items.VILLAGER_SIMPLE_FURNACE_FOOD_RAW.location(),
                TagsInit.Items.VILLAGER_FOOD.location(),
                TagsInit.Items.VILLAGER_COOKED_FOOD.location()
        );
    }

    /** The "item" and "loot" ids in the path files that are not items. */
    private static Set<String> pathDataTags() throws IOException {
        Set<String> out = new TreeSet<>();
        try (Stream<Path> files = Files.walk(PATHS)) {
            for (Path f : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                collectTags(read(f), out);
            }
        }
        return out;
    }

    private static void collectTags(JsonElement e, Set<String> out) {
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> collectTags(c, out));
            return;
        }
        if (!e.isJsonObject()) {
            return;
        }
        JsonObject o = e.getAsJsonObject();
        for (String key : List.of("item", "loot")) {
            if (o.has(key) && o.get(key).isJsonPrimitive()) {
                String id = o.get(key).getAsString();
                Item item = Loader.itemFromId(new ResourceLocation(id));
                if (item == null || item == Items.AIR) {
                    out.add(id);
                }
            }
        }
        o.entrySet().forEach(en -> collectTags(en.getValue(), out));
    }

    private static JsonObject read(Path p) throws IOException {
        return new Gson().fromJson(Files.readString(p, StandardCharsets.UTF_8), JsonObject.class);
    }
}
