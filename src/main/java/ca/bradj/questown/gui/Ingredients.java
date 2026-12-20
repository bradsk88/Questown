package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.requests.WorkRequest;
import ca.bradj.questown.mc.Compat;
import com.google.common.collect.ImmutableList;
import com.google.gson.JsonElement;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import ca.bradj.questown.loader.Loader;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class Ingredients {
    private static com.google.gson.JsonElement toJson(Ingredient item) {
        // 1.20.6 can't encode an empty ingredient; write it as {"items":[]}.
        if (item.isEmpty()) {
            com.google.gson.JsonObject empty = new com.google.gson.JsonObject();
            empty.add("items", new com.google.gson.JsonArray());
            return empty;
        }
        return ca.bradj.questown.mc.Compat.ingredientToJson(item);
    }

    public static Component getName(Ingredient item) {
        JsonElement j = toJson(item);
        String tag = getTag(j);
        if (tag != null) {
            return tagName(tag);
        }
        if (j.isJsonObject() && j.getAsJsonObject().has("item")) {
            String tKey = j.getAsJsonObject().get("item").getAsString();
            Item i = Loader.itemFromId(new ResourceLocation(tKey));
            if (i != null) {
                return i.getName(i.getDefaultInstance());
            }
        }
        return Compat.translatable("this");
    }

    /** A tag's name: its "#namespace:path" lang entry, or its path in words. */
    public static MutableComponent tagName(String tag) {
        return Compat.translatableWithFallback("#" + tag, tagFallbackName(tag));
    }

    /** A tag's name when the lang file has none: its path in words, never the raw id. */
    static String tagFallbackName(String tag) {
        String path = tag.substring(tag.indexOf(':') + 1);
        path = path.substring(path.lastIndexOf('/') + 1);
        StringBuilder b = new StringBuilder();
        for (String word : path.split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!b.isEmpty()) {
                b.append(' ');
            }
            b.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return b.toString();
    }

    public static WorkRequest asWorkRequest(Ingredient item) {
        JsonElement j = toJson(item);
        String tag = getTag(j);
        if (tag != null) {
            return WorkRequest.of(Compat.itemTag(new ResourceLocation(tag)));
        }
        if (j.isJsonObject() && j.getAsJsonObject().has("item")) {
            String tKey = j.getAsJsonObject().get("item").getAsString();
            Item i = Loader.itemFromId(new ResourceLocation(tKey));
            if (i != null) {
                return WorkRequest.of(i);
            }
        }
        throw new IllegalArgumentException("Ingredient has no item or tag");
    }

    public static Ingredient fromString(String block) {
        if (block.startsWith("#")) {
            return Ingredient.of(Compat.itemTag(new ResourceLocation(block.replace("#", ""))));
        }
        return Ingredient.of(Loader.itemFromId(new ResourceLocation(block)));
    }

    public static String toString(Ingredient item) {
        JsonElement j = toJson(item);
        String tag = getTag(j);
        if (tag != null) {
            String tKey = "#" + tag;
            return tKey;
        }
        if (j.isJsonObject() && j.getAsJsonObject().has("item")) {
            String tKey = j.getAsJsonObject().get("item").getAsString();
            return tKey;
        }
        throw new IllegalArgumentException("Ingredient must have tag or item");
    }

    public static @Nullable String getTag(Ingredient ing) {
        JsonElement j = toJson(ing);
        return getTag(j);
    }

    private static @Nullable String getTag(JsonElement j) {
        if (!j.isJsonObject()) {
            return null;
        }
        if (!j.getAsJsonObject().has("tag")) {
            return null;
        }
        return j.getAsJsonObject().get("tag").getAsString();
    }

    /** An item for the ingredient, changing once a second, or null if nothing matches. */
    public static @Nullable ItemStack representativeItemStack(Ingredient ing) {
        ItemStack[] matchingStacks = ing.getItems();
        if (matchingStacks.length == 0) {
            return null;
        }
        int curSeconds = (int) (System.currentTimeMillis() / 1000);
        return matchingStacks[curSeconds % matchingStacks.length];
    }

    public static @Nullable ItemStack render(
            RenderContext ctx,
            Ingredient ing,
            int iconX,
            int y
    ) {
        ItemStack itemStack = representativeItemStack(ing);
        if (itemStack == null) {
            return null;
        }
        Compat.renderItemAndDecorations(ctx.gui(), itemStack, iconX, y + 1);
        return itemStack;
    }

    // This one is better than Minecraft's, because it preserves the tag ID
    public static Ingredient fromNetwork(FriendlyByteBuf buffer) {
        return fromString(buffer.readUtf());
    }

    // This one is better than Minecraft's, because it preserves the tag ID
    public static void toNetwork(
            // TODO: Lint against usage of Minecraft functions
            Ingredient requested,
            FriendlyByteBuf buffer
    ) {
        buffer.writeUtf(toString(requested));
    }

    public static Ingredient fromRL(ResourceLocation value) {
        @Nullable Item l = Loader.itemFromId(value);
        return Ingredient.of(l);
    }

    /** The item with this id, or else the tag; an unknown id matches nothing. */
    public static Ingredient asIngredient(ResourceLocation value) {
        Item asItem = Loader.itemFromId(value);
        if (asItem != null) {
            return Ingredient.of(asItem);
        }
        return Ingredient.of(Compat.itemTag(value));
    }

    public static List<Ingredient> fromItems(ImmutableList<ItemStack> result) {
        return result.stream().filter(v -> !v.isEmpty()).map(Ingredient::of).toList();
    }

    public static boolean equal(
            Ingredient z,
            Ingredient requestedItem
    ) {
        return toString(z).equals(toString(requestedItem));
    }

    public static boolean isTag(Ingredient requestedItem) {
        return getTag(requestedItem) != null;
    }
}
