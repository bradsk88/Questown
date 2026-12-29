package ca.bradj.questown.core.init;

import ca.bradj.questown.loader.Holder;
import ca.bradj.questown.loader.HolderRegistry;
import ca.bradj.questown.loader.Loader;
import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.crafting.TownCraftingRecipeSerializer;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

public class TownCraftingInit {

    public static final HolderRegistry<RecipeType<?>> TYPES =
            Loader.registry(Compat.recipeTypeRegistry());
    public static final HolderRegistry<RecipeSerializer<?>> SERIALIZERS =
            Loader.registry(Compat.recipeSerializerRegistry());

    public static final Holder<RecipeType<TownCraftingRecipe>> TYPE =
            TYPES.register("town_crafting", RecipeType::simple);
    public static final Holder<TownCraftingRecipeSerializer> SERIALIZER =
            SERIALIZERS.register(
                    "town_crafting", () -> new TownCraftingRecipeSerializer()
            );

    public static void boot() {}
}
