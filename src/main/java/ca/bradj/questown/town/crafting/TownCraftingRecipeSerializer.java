package ca.bradj.questown.town.crafting;

import ca.bradj.questown.core.advancements.RoomTrigger;
import ca.bradj.questown.mc.Compat;
import com.google.gson.JsonObject;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import org.jetbrains.annotations.Nullable;

public final class TownCraftingRecipeSerializer
        implements RecipeSerializer<TownCraftingRecipe> {

    @Override
    public TownCraftingRecipe fromJson(ResourceLocation id, JsonObject json) {
        JsonObject result = GsonHelper.getAsJsonObject(json, "result");
        return new TownCraftingRecipe(
                id,
                GsonHelper.getAsInt(json, "order", 0),
                ingredientOrEmpty(json),
                GsonHelper.getAsInt(json, "blocks_of_progress", 0),
                ShapedRecipe.itemStackFromJson(result),
                locationOrNull(json, "unlocked_by_quest"),
                GsonHelper.getAsBoolean(
                        json, "waits_for_a_room_that_needs_it", false
                ),
                GsonHelper.getAsBoolean(json, "past_onboarding_only", false),
                GsonHelper.getAsString(json, "hint", null),
                advancementOrNull(json)
        );
    }

    @Override
    public TownCraftingRecipe fromNetwork(
            ResourceLocation id,
            FriendlyByteBuf buf
    ) {
        return new TownCraftingRecipe(
                id,
                buf.readInt(),
                Ingredient.fromNetwork(buf),
                buf.readInt(),
                Compat.readItem(buf),
                buf.readNullable(FriendlyByteBuf::readResourceLocation),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readNullable(FriendlyByteBuf::readUtf),
                buf.readNullable(b -> b.readEnum(RoomTrigger.Triggers.class))
        );
    }

    @Override
    public void toNetwork(FriendlyByteBuf buf, TownCraftingRecipe r) {
        buf.writeInt(r.order());
        r.ingredient().toNetwork(buf);
        buf.writeInt(r.blocksOfProgress());
        Compat.writeItem(buf, r.getResultItem());
        buf.writeNullable(
                r.unlockedByQuest(), FriendlyByteBuf::writeResourceLocation
        );
        buf.writeBoolean(r.waitsForARoomThatNeedsIt());
        buf.writeBoolean(r.pastOnboardingOnly());
        buf.writeNullable(r.hintKey(), FriendlyByteBuf::writeUtf);
        buf.writeNullable(r.advancement(), FriendlyByteBuf::writeEnum);
    }

    private static Ingredient ingredientOrEmpty(JsonObject json) {
        if (!json.has("ingredient")) {
            return Ingredient.EMPTY;
        }
        return Ingredient.fromJson(json.get("ingredient"));
    }

    private static @Nullable ResourceLocation locationOrNull(
            JsonObject json,
            String key
    ) {
        String value = GsonHelper.getAsString(json, key, null);
        return value == null ? null : new ResourceLocation(value);
    }

    private static @Nullable RoomTrigger.Triggers advancementOrNull(
            JsonObject json
    ) {
        String name = GsonHelper.getAsString(json, "advancement", null);
        return name == null ? null : RoomTrigger.Triggers.valueOf(name);
    }
}
