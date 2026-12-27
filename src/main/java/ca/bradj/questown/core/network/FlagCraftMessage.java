package ca.bradj.questown.core.network;

import ca.bradj.questown.QT;
import ca.bradj.questown.loader.Channel;
import ca.bradj.questown.mc.RecipeRef;
import ca.bradj.questown.town.crafting.TownCraftingRecipe;
import ca.bradj.questown.town.entity.TownFlagBlockEntity;
import ca.bradj.roomrecipes.recipes.RecipesInit;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record FlagCraftMessage(BlockPos flagPos, ResourceLocation recipeId) {

    public static void encode(FlagCraftMessage msg, FriendlyByteBuf buffer) {
        buffer.writeBlockPos(msg.flagPos);
        buffer.writeResourceLocation(msg.recipeId);
    }

    public static FlagCraftMessage decode(FriendlyByteBuf buffer) {
        return new FlagCraftMessage(buffer.readBlockPos(), buffer.readResourceLocation());
    }

    public void handle(Channel.Context ctx) {
        ctx.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) ctx.sender();
            if (sender == null) {
                return;
            }
            RecipeManager rm = sender.getLevel().getRecipeManager();
            Optional<TownCraftingRecipe> found = TownCraftingRecipe.byId(rm, recipeId);
            if (found.isEmpty()) {
                QT.GUI_LOGGER.error("Unknown town crafting recipe: {}", recipeId);
                return;
            }
            TownCraftingRecipe recipe = found.get();
            if (recipe.hasGate() && sender.getLevel().getBlockEntity(flagPos) instanceof TownFlagBlockEntity flag) {
                List<ResourceLocation> posted = flag.getQuestHandle().getAllQuestsWithRewards().stream()
                        .map(e -> e.getKey().getWantedId())
                        .toList();
                if (!recipe.shows(posted, postedRoomIngredients(rm, posted))) {
                    QT.GUI_LOGGER.warn("Town crafting {} refused: no posted quest unlocks it", recipeId);
                    return;
                }
            }
            recipe.craft(sender, flagPos);
        });
    }

    private static Map<ResourceLocation, List<Ingredient>> postedRoomIngredients(RecipeManager rm, List<ResourceLocation> posted) {
        Map<ResourceLocation, List<Ingredient>> rooms = new LinkedHashMap<>();
        for (ResourceLocation id : posted) {
            if (id == null || rooms.containsKey(id)) {
                continue;
            }
            RecipeRef.recipeById(rm, RecipesInit.ROOM, id).ifPresent(room -> rooms.put(id, room.getIngredients()));
        }
        return rooms;
    }
}
