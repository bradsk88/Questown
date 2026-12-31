package ca.bradj.questown.town.crafting;

import net.minecraft.SharedConstants;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * {@link TownCraftingRecipe#shows} for rows with a quest gate and with one or
 * both town-progress gates.
 */
class TownCraftingRecipeTest {

    private static final ResourceLocation QUEST =
            new ResourceLocation("questown", "some_quest");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static TownCraftingRecipe stoneRow(
            @Nullable ResourceLocation unlockedByQuest,
            boolean pastOnboardingOnly,
            boolean waitsForARoomThatNeedsIt
    ) {
        return new TownCraftingRecipe(
                new ResourceLocation("questown", "test_row"),
                0,
                Ingredient.EMPTY,
                0,
                new ItemStack(Items.STONE),
                unlockedByQuest,
                waitsForARoomThatNeedsIt,
                pastOnboardingOnly,
                null,
                null
        );
    }

    private static Map<ResourceLocation, Collection<Ingredient>> postedRooms(
            boolean aPostedRoomNeedsIt
    ) {
        if (aPostedRoomNeedsIt) {
            return Map.of(
                    new ResourceLocation("questown", "room_needing_stone"),
                    List.of(
                            Ingredient.of(Items.LECTERN),
                            Ingredient.of(Items.STONE)
                    )
            );
        }
        return Map.of(
                new ResourceLocation("questown", "room_without_stone"),
                List.of(Ingredient.of(Items.LECTERN))
        );
    }

    @ParameterizedTest(name = "{4}")
    @CsvSource({
            "false, false, false, false, hidden during onboarding",
            "false, true, false, true, shown once past onboarding",
            "true, true, false, false, its quest gate still hides it",
            "true, true, true, true, shown with its quest posted",
    })
    void shows_pastOnboardingRow_waitsForOnboardingAndItsQuest(
            boolean questGated,
            boolean pastOnboarding,
            boolean questPosted,
            boolean want,
            String reason
    ) {
        TownCraftingRecipe row = stoneRow(
                questGated ? QUEST : null, true, false
        );
        List<ResourceLocation> posted =
                questPosted ? List.of(QUEST) : List.of();
        Assertions.assertEquals(
                want, row.shows(posted, Map.of(), pastOnboarding), reason
        );
    }

    @ParameterizedTest(name = "{5}")
    @CsvSource({
            "true, true, true, false, true, both: past onboarding, no room",
            "true, true, false, true, true, both: onboarding, a room needs it",
            "true, true, false, false, false, both: onboarding, no room",
            "true, false, false, true, false, onboarding gate: room ignored",
            "true, false, true, false, true, onboarding gate: past onboarding",
            "false, true, true, false, false, room gate: no room needs it",
            "false, true, false, true, true, room gate: a room needs it",
    })
    void shows_rowWithBothGatesOpensOnEither_rowWithOneGateWaitsForIt(
            boolean pastOnboardingOnly,
            boolean waitsForARoomThatNeedsIt,
            boolean pastOnboarding,
            boolean aPostedRoomNeedsIt,
            boolean want,
            String reason
    ) {
        TownCraftingRecipe row = stoneRow(
                null, pastOnboardingOnly, waitsForARoomThatNeedsIt
        );
        Assertions.assertEquals(
                want,
                row.shows(
                        List.of(),
                        postedRooms(aPostedRoomNeedsIt),
                        pastOnboarding
                ),
                reason
        );
    }
}
