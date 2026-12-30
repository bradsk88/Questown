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
        BlockPos flagPos = buffer.readBlockPos();
        return new FlagCraftMessage(flagPos, buffer.readResourceLocation());
    }

    public void handle(Channel.Context ctx) {
        ctx.enqueueWork(() -> {
            ServerPlayer sender = (ServerPlayer) ctx.sender();
            if (sender != null) {
                craftFor(sender);
            }
        });
    }

    private void craftFor(ServerPlayer sender) {
        RecipeManager rm = sender.serverLevel().getRecipeManager();
        Optional<TownCraftingRecipe> recipe =
                TownCraftingRecipe.byId(rm, recipeId);
        if (recipe.isEmpty()) {
            QT.GUI_LOGGER.error(
                    "No town crafting recipe {}, though the client"
                            + " listed it: the data packs differ",
                    recipeId
            );
            return;
        }
        if (!(sender.serverLevel().getBlockEntity(flagPos)
                instanceof TownFlagBlockEntity flag)) {
            QT.GUI_LOGGER.warn(
                    "Town crafting {} refused: no town flag at {}, so the"
                            + " client sent a stale or forged craft",
                    recipeId, flagPos
            );
            return;
        }
        if (isHiddenFromTown(flag, rm, recipe.get())) {
            QT.GUI_LOGGER.warn(
                    "Town crafting {} refused: its row is hidden for"
                            + " this town, so the client sent a stale"
                            + " or forged craft",
                    recipeId
            );
            return;
        }
        recipe.get().craft(sender, flagPos);
    }

    private static boolean isHiddenFromTown(
            TownFlagBlockEntity flag,
            RecipeManager rm,
            TownCraftingRecipe recipe
    ) {
        if (!recipe.hasGate()) {
            return false;
        }
        List<ResourceLocation> posted = flag.getQuestHandle()
                .getAllQuestsWithRewards()
                .stream()
                .map(e -> e.getKey().getWantedId())
                .toList();
        return !recipe.shows(
                posted, postedRoomIngredients(rm, posted), flag.pastOnboarding()
        );
    }

    private static Map<ResourceLocation, List<Ingredient>>
    postedRoomIngredients(
            RecipeManager rm,
            List<ResourceLocation> posted
    ) {
        Map<ResourceLocation, List<Ingredient>> rooms = new LinkedHashMap<>();
        for (ResourceLocation id : posted) {
            if (id == null || rooms.containsKey(id)) {
                continue;
            }
            RecipeRef.recipeById(rm, RecipesInit.ROOM, id).ifPresent(
                    room -> rooms.put(id, room.getIngredients())
            );
        }
        return rooms;
    }
}
