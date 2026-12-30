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

import java.util.List;
import java.util.Map;

/** {@link TownCraftingRecipe#shows} for a past-onboarding-only row. */
class TownCraftingRecipePastOnboardingTest {

    private static final ResourceLocation QUEST =
            new ResourceLocation("questown", "some_quest");

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static TownCraftingRecipe pastOnboardingRow(
            @Nullable ResourceLocation unlockedByQuest
    ) {
        return new TownCraftingRecipe(
                new ResourceLocation("questown", "test_row"),
                0,
                Ingredient.EMPTY,
                0,
                new ItemStack(Items.STONE),
                unlockedByQuest,
                false,
                true,
                null,
                null
        );
    }

    @ParameterizedTest(name = "{4}")
    @CsvSource({
            "false, false, false, false, hidden during onboarding",
            "false, true, false, true, shown once past onboarding",
            "true, true, false, false, its quest gate still hides it",
            "true, true, true, true, shown with its quest posted",
    })
    void shows(
            boolean questGated,
            boolean pastOnboarding,
            boolean questPosted,
            boolean want,
            String reason
    ) {
        TownCraftingRecipe row = pastOnboardingRow(questGated ? QUEST : null);
        List<ResourceLocation> posted =
                questPosted ? List.of(QUEST) : List.of();
        Assertions.assertEquals(
                want, row.shows(posted, Map.of(), pastOnboarding), reason
        );
    }
}
