package ca.bradj.questown.integration.jobs;

import ca.bradj.questown.integration.minecraft.MCHeldItem;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

class ItemCheckReplacerTest {

    @Test
    void replacingEach_forwardsTheReplacementToEveryReplacer() {
        List<String> replaced = new ArrayList<>();
        ReplacesItemChecks<String> first = r -> replaced.add("first");
        ReplacesItemChecks<String> second = r -> replaced.add("second");

        ItemCheckReplacer.replacingEach(List.of(first, second))
                         .replace(before -> refusingAll());

        Assertions.assertEquals(List.of("first", "second"), replaced);
    }

    @Test
    void replacingEach_withNoReplacers_doesNothing() {
        ReplacesItemChecks<String> none =
                ItemCheckReplacer.replacingEach(List.of());

        Assertions.assertDoesNotThrow(() -> none.replace(b -> refusingAll()));
    }

    private static ItemCheck<String> refusingAll() {
        return new ItemCheck<>() {
            @Override
            public boolean isEmpty(Collection<MCHeldItem> heldItems) {
                return true;
            }

            @Override
            public boolean test(Collection<MCHeldItem> heldItems, String s) {
                return false;
            }
        };
    }
}
