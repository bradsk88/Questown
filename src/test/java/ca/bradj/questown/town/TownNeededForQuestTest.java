package ca.bradj.questown.town;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TownNeededForQuestTest {

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    static Stream<Arguments> ingredients() {
        Supplier<Ingredient> planks = () -> Ingredient.of(ItemTags.PLANKS);
        Supplier<Ingredient> leather = () -> Ingredient.of(Items.LEATHER);
        Supplier<Ingredient> either =
                () -> Ingredient.of(Items.LEATHER, Items.STICK);
        return Stream.of(
                Arguments.of(
                        "a tag is keyed by its tag, as economics cards are",
                        planks, Optional.of("#minecraft:planks")
                ),
                Arguments.of(
                        "a single item is keyed by its id",
                        leather, Optional.of("minecraft:leather")
                ),
                Arguments.of(
                        "a list of items has no one card to mark,"
                                + " so it gets no key",
                        either, Optional.empty()
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ingredients")
    void keyOf_matchesTheEconomicsCardKey(
            String why,
            Supplier<Ingredient> ingredient,
            Optional<String> expected
    ) {
        assertEquals(
                expected, TownNeededForQuest.keyOf(ingredient.get()), why
        );
    }
}
