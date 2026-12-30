package ca.bradj.questown.town.crafting;

import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** {@link TownCraftingRecipe#shows} for rows with one or both town-progress gates. */
class TownCraftingRecipeGateCombinationTest {

    private static final ResourceLocation ROOM_NEEDING_THE_BLOCK =
            new ResourceLocation("questown", "room_needing_the_block");
    private static final ResourceLocation ROOM_WITHOUT_THE_BLOCK =
            new ResourceLocation("questown", "room_without_the_block");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static TownCraftingRecipe stoneRow(
            boolean waitsForARoomThatNeedsIt,
            boolean pastOnboardingOnly
    ) {
        return new TownCraftingRecipe(
                new ResourceLocation("questown", "test_row"),
                0,
                Ingredient.EMPTY,
                0,
                new ItemStack(Items.STONE),
                null,
                waitsForARoomThatNeedsIt,
                pastOnboardingOnly,
                null,
                null
        );
    }

    private static Map<ResourceLocation, Collection<Ingredient>> postedRooms(
            boolean aRoomNeedsTheBlock
    ) {
        if (aRoomNeedsTheBlock) {
            return Map.of(
                    ROOM_NEEDING_THE_BLOCK,
                    List.of(Ingredient.of(Items.LECTERN), Ingredient.of(Items.STONE))
            );
        }
        return Map.of(
                ROOM_WITHOUT_THE_BLOCK, List.of(Ingredient.of(Items.LECTERN))
        );
    }

    @ParameterizedTest(name = "{5}")
    @CsvSource({
            "true, true, true, false, true, both gates: shown past onboarding with no room needing it",
            "true, true, false, true, true, both gates: shown during onboarding once a posted room needs it",
            "true, true, false, false, false, both gates: hidden during onboarding with no room needing it",
            "false, true, false, true, false, past-onboarding gate alone: a room needing it does not open it",
            "false, true, true, false, true, past-onboarding gate alone: shown past onboarding",
            "true, false, true, false, false, room gate alone: hidden past onboarding with no room needing it",
            "true, false, false, true, true, room gate alone: shown during onboarding once a room needs it",
    })
    void shows(
            boolean waitsForARoomThatNeedsIt,
            boolean pastOnboardingOnly,
            boolean pastOnboarding,
            boolean aRoomNeedsTheBlock,
            boolean want,
            String reason
    ) {
        TownCraftingRecipe row = stoneRow(
                waitsForARoomThatNeedsIt, pastOnboardingOnly
        );
        Assertions.assertEquals(
                want,
                row.shows(
                        List.of(),
                        postedRooms(aRoomNeedsTheBlock),
                        pastOnboarding
                ),
                reason
        );
    }
}
