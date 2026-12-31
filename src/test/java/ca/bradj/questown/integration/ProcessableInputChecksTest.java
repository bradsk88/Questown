package ca.bradj.questown.integration;

import ca.bradj.questown.integration.jobs.ItemCheck;
import ca.bradj.questown.integration.minecraft.MCHeldItem;
import ca.bradj.questown.integration.minecraft.MCTownItem;
import ca.bradj.questown.world.TestWorldAccess;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

class ProcessableInputChecksTest {

    private static final int INPUT_SLOT = 0;
    private static final int FUEL_SLOT = 1;
    private static final Set<Item> INSERTED = Set.of(
            Items.COD, Items.TROPICAL_FISH, Items.WHEAT
    );

    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    static Stream<Arguments> ingredientCases() {
        return Stream.of(
                Arguments.of("no recipe cooks it, it would jam the slot",
                        INPUT_SLOT, Items.TROPICAL_FISH, false),
                Arguments.of("a smelting recipe cooks it",
                        INPUT_SLOT, Items.COD, true),
                Arguments.of("the bread oven bakes it",
                        INPUT_SLOT, Items.WHEAT, true),
                Arguments.of("only the input slot needs a recipe",
                        FUEL_SLOT, Items.TROPICAL_FISH, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("ingredientCases")
    void ingredients_acceptOnlyItemsTheSlotCanProcess(
            String why,
            int slot,
            Item item,
            boolean accepted
    ) {
        ItemCheck<MCHeldItem> check = checks(slot).ingredients(insertedCheck());

        Assertions.assertEquals(
                accepted, check.test(List.of(), MCHeldItem.fromTown(item))
        );
    }

    static Stream<Arguments> toolCases() {
        return Stream.of(
                Arguments.of("the unprocessable input stays in storage",
                        Items.TROPICAL_FISH, false),
                Arguments.of("a smeltable input is still brought",
                        Items.COD, true),
                Arguments.of("a tool that isn't the input is untouched",
                        Items.IRON_SWORD, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toolCases")
    void tools_refuseOnlyTheInputNoBlockCanProcess(
            String why,
            Item item,
            boolean accepted
    ) {
        ItemCheck<MCTownItem> check = checks(INPUT_SLOT).tools(
                acceptingAll(), insertedCheck()
        );

        Assertions.assertEquals(accepted, check.test(List.of(), town(item)));
    }

    private static ProcessableInputChecks checks(int slot) {
        TestWorldAccess world = new TestWorldAccess()
                .withSmeltRecipe(Items.COD, Items.COOKED_COD);
        return new ProcessableInputChecks(slot, () -> world);
    }

    private static ItemCheck<MCHeldItem> insertedCheck() {
        return new ItemCheck<>() {
            @Override
            public boolean isEmpty(Collection<MCHeldItem> heldItems) {
                return false;
            }

            @Override
            public boolean test(
                    Collection<MCHeldItem> heldItems,
                    MCHeldItem item
            ) {
                return INSERTED.contains(item.toItem().get());
            }
        };
    }

    private static ItemCheck<MCTownItem> acceptingAll() {
        return new ItemCheck<>() {
            @Override
            public boolean isEmpty(Collection<MCHeldItem> heldItems) {
                return false;
            }

            @Override
            public boolean test(
                    Collection<MCHeldItem> heldItems,
                    MCTownItem item
            ) {
                return true;
            }
        };
    }

    private static MCTownItem town(Item item) {
        return MCTownItem.fromMCItemStack(item.getDefaultInstance());
    }
}
