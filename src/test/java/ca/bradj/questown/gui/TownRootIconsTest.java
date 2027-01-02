package ca.bradj.questown.gui;

import ca.bradj.questown.logic.RoomRecipes;
import ca.bradj.roomrecipes.recipes.RoomRecipe;
import net.minecraft.SharedConstants;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TownRootIconsTest {

    private static final ResourceLocation KITCHEN =
            new ResourceLocation("questown", "kitchen_small");
    private static final ResourceLocation EMPTY_ROOM =
            new ResourceLocation("questown", "empty_room");

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    static Stream<Arguments> rooms() {
        return Stream.of(
                Arguments.of(KITCHEN, Optional.of(Items.FURNACE),
                        "a room shows its recipe's first block"),
                Arguments.of(EMPTY_ROOM, Optional.empty(),
                        "a recipe with no blocks has nothing to show"),
                Arguments.of(
                        new ResourceLocation("questown", "unknown_room"),
                        Optional.empty(),
                        "a room with no recipe has nothing to show"
                )
        );
    }

    @ParameterizedTest(name = "{2}")
    @MethodSource("rooms")
    void firstRoomBlock_isTheRecipesFirstBlockIfAny(
            ResourceLocation room,
            Optional<Item> expected,
            String why
    ) {
        Map<ResourceLocation, RoomRecipe> rooms = Map.of(
                KITCHEN, recipe(KITCHEN, Items.FURNACE, Items.CHEST),
                EMPTY_ROOM, recipe(EMPTY_ROOM)
        );

        assertEquals(
                expected,
                TownRootIcons.firstRoomBlock(room, rooms)
                             .map(icon -> icon.getItems()[0].getItem())
        );
    }

    private static RoomRecipe recipe(ResourceLocation id, Item... blocks) {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        for (Item block : blocks) {
            ingredients.add(Ingredient.of(block));
        }
        return RoomRecipes.standard(id, ingredients);
    }
}
