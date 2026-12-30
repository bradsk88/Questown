package ca.bradj.questown.town.crafting;

import ca.bradj.questown.core.advancements.RoomTrigger;
import ca.bradj.questown.mc.Compat;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.Optional;

public final class TownCraftingRecipeSerializer
        implements RecipeSerializer<TownCraftingRecipe> {

    private static final Codec<RoomTrigger.Triggers> ADVANCEMENT_CODEC =
            Codec.STRING.xmap(RoomTrigger.Triggers::valueOf, Enum::name);

    private static final MapCodec<TownCraftingRecipe> CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(
                    Codec.INT.optionalFieldOf("order", 0)
                             .forGetter(TownCraftingRecipe::order),
                    Ingredient.CODEC_NONEMPTY.optionalFieldOf("ingredient", Ingredient.EMPTY)
                                             .forGetter(TownCraftingRecipe::ingredient),
                    Codec.INT.optionalFieldOf("blocks_of_progress", 0)
                             .forGetter(TownCraftingRecipe::blocksOfProgress),
                    ItemStack.STRICT_CODEC.fieldOf("result")
                                          .forGetter(TownCraftingRecipe::result),
                    ResourceLocation.CODEC.optionalFieldOf("unlocked_by_quest")
                                          .forGetter(r -> Optional.ofNullable(r.unlockedByQuest())),
                    Codec.BOOL.optionalFieldOf("waits_for_a_room_that_needs_it", false)
                              .forGetter(TownCraftingRecipe::waitsForARoomThatNeedsIt),
                    Codec.BOOL.optionalFieldOf("past_onboarding_only", false)
                              .forGetter(TownCraftingRecipe::pastOnboardingOnly),
                    Codec.STRING.optionalFieldOf("hint")
                                .forGetter(r -> Optional.ofNullable(r.hintKey())),
                    ADVANCEMENT_CODEC.optionalFieldOf("advancement")
                                     .forGetter(r -> Optional.ofNullable(r.advancement()))
            ).apply(i, (order, ingredient, bops, result, quest, waits, pastOnboardingOnly, hint, advancement) ->
                    new TownCraftingRecipe(
                            null,
                            order,
                            ingredient,
                            bops,
                            result,
                            quest.orElse(null),
                            waits,
                            pastOnboardingOnly,
                            hint.orElse(null),
                            advancement.orElse(null)
                    ))
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, TownCraftingRecipe> STREAM_CODEC =
            StreamCodec.of(TownCraftingRecipeSerializer::toNetwork, TownCraftingRecipeSerializer::fromNetwork);

    @Override
    public MapCodec<TownCraftingRecipe> codec() {
        return CODEC;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, TownCraftingRecipe> streamCodec() {
        return STREAM_CODEC;
    }

    private static TownCraftingRecipe fromNetwork(RegistryFriendlyByteBuf buf) {
        return new TownCraftingRecipe(
                null,
                buf.readInt(),
                Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
                buf.readInt(),
                Compat.readItem(buf),
                buf.readNullable(FriendlyByteBuf::readResourceLocation),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readNullable(FriendlyByteBuf::readUtf),
                buf.readNullable(b -> b.readEnum(RoomTrigger.Triggers.class))
        );
    }

    private static void toNetwork(RegistryFriendlyByteBuf buf, TownCraftingRecipe r) {
        buf.writeInt(r.order());
        Ingredient.CONTENTS_STREAM_CODEC.encode(buf, r.ingredient());
        buf.writeInt(r.blocksOfProgress());
        Compat.writeItem(buf, r.result());
        buf.writeNullable(
                r.unlockedByQuest(), FriendlyByteBuf::writeResourceLocation
        );
        buf.writeBoolean(r.waitsForARoomThatNeedsIt());
        buf.writeBoolean(r.pastOnboardingOnly());
        buf.writeNullable(r.hintKey(), FriendlyByteBuf::writeUtf);
        buf.writeNullable(r.advancement(), FriendlyByteBuf::writeEnum);
    }
}
