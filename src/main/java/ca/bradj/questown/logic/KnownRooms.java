package ca.bradj.questown.logic;

import ca.bradj.questown.blocks.RoomBlock;
import ca.bradj.questown.blocks.entity.BlockAsRoomEntity;
import ca.bradj.questown.core.init.items.ItemsInit;
import ca.bradj.questown.town.special.SpecialQuests;
import ca.bradj.roomrecipes.recipes.RecipesInit;
import ca.bradj.roomrecipes.recipes.RoomRecipe;
import com.google.common.collect.ImmutableMap;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Every room recipe a town knows, by id: the special quests, the
 * block-as-room entries and the loaded room recipes. The job board room is
 * shown as the job board block, not the sign in its room recipe.
 */
public final class KnownRooms {

    private KnownRooms() {
    }

    public static ImmutableMap<ResourceLocation, RoomRecipe> byId(
            Level level
    ) {
        Map<ResourceLocation, RoomRecipe> rooms = new LinkedHashMap<>();
        SpecialQuests.SPECIAL_QUESTS.forEach(rooms::put);
        BlockAsRoomEntity.ALL.forEach(v -> {
            RoomBlock block = v.get();
            rooms.put(RoomBlock.getRoomId(block), block.asRecipe());
        });
        level.getRecipeManager().getAllRecipesFor(RecipesInit.ROOM)
             .forEach(v -> rooms.put(v.id(), v.value()));
        rooms.put(SpecialQuests.JOB_BOARD, jobBoardShownAsItsBlock());
        return ImmutableMap.copyOf(rooms);
    }

    private static RoomRecipe jobBoardShownAsItsBlock() {
        return RoomRecipes.standard(
                SpecialQuests.JOB_BOARD,
                NonNullList.withSize(
                        1, Ingredient.of(ItemsInit.JOB_BOARD_BLOCK.get())
                )
        );
    }
}
