package ca.bradj.questown;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import org.junit.jupiter.api.Assertions;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Forge's chest tags as the Forge jar on the test classpath defines them.
 * A unit test loads no data packs, so its tags start empty.
 */
public final class ForgeChestTags {

    public static final String WOODEN = "forge:chests/wooden";
    public static final String ALL = "forge:chests";

    private static final Gson GSON = new Gson();

    private ForgeChestTags() {
    }

    /** Binds both chest tags in the item and block registries. */
    public static void bind() {
        Map<TagKey<Item>, List<Holder<Item>>> items = new LinkedHashMap<>();
        Map<TagKey<Block>, List<Holder<Block>>> blocks =
                new LinkedHashMap<>();
        for (String tag : List.of(WOODEN, ALL)) {
            ResourceLocation id = new ResourceLocation(tag);
            List<Holder<Item>> itemHolders =
                    holders(Registry.ITEM, "items", tag);
            items.put(ItemTags.create(id), itemHolders);
            List<Holder<Block>> blockHolders =
                    holders(Registry.BLOCK, "blocks", tag);
            blocks.put(BlockTags.create(id), blockHolders);
        }
        Registry.ITEM.bindTags(items);
        Registry.BLOCK.bindTags(blocks);
    }

    /** The item ids in a Forge item tag, with the tags it names spelled out. */
    public static Set<String> itemIds(String tag) {
        return memberIds("items", tag);
    }

    private static Set<String> memberIds(String registryFolder, String tag) {
        ResourceLocation id = new ResourceLocation(tag);
        String path = "data/" + id.getNamespace() + "/tags/" + registryFolder
                + "/" + id.getPath() + ".json";
        Set<String> out = new LinkedHashSet<>();
        for (JsonElement v : readResource(path).getAsJsonArray("values")) {
            String member = v.getAsString();
            if (member.startsWith("#")) {
                out.addAll(memberIds(registryFolder, member.substring(1)));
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
        for (String member : memberIds(registryFolder, tag)) {
            ResourceKey<T> key = ResourceKey.create(
                    registry.key(), new ResourceLocation(member));
            out.add(registry.getHolderOrThrow(key));
        }
        return out;
    }

    private static JsonObject readResource(String path) {
        ClassLoader loader = ForgeChestTags.class.getClassLoader();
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
