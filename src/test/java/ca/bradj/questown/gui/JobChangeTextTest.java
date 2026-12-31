package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Optional;

class JobChangeTextTest {

    private static final List<String> MINER_STARTS_NOW = List.of("miner");

    @ParameterizedTest
    @CsvSource({
            "false, menu.unlock_root.insert_bop",
            "true, menu.unlock_root.click_unlock",
    })
    void prompt_asksForABlockOfProgressThenAPick(
            boolean inserted,
            String expectedKey
    ) {
        Assertions.assertEquals(expectedKey, JobChangeText.promptKey(inserted));
    }

    @ParameterizedTest
    @CsvSource({
            "miner, false, menu.unlock_root.pick_root, miner, "
                    + "menu.unlock_root.when_now",
            "baker, false, menu.unlock_root.pick_root, baker, "
                    + "menu.unlock_root.when_morning",
            "baker, true, menu.unlock_root.pick_root, baker, "
                    + "menu.unlock_root.when_now",
            "random, false, menu.unlock_root.pick_random, '', "
                    + "menu.unlock_root.when_morning",
            "random, true, menu.unlock_root.pick_random, '', "
                    + "menu.unlock_root.when_now",
    })
    void pick_namesTheJobAndWhenTheChangeHappens(
            String root,
            boolean creative,
            String expectedKey,
            String expectedRoot,
            String expectedWhen
    ) {
        JobChangeText t = JobChangeText.forPick(
                root, creative, MINER_STARTS_NOW
        );

        Assertions.assertEquals(expectedKey, t.key());
        Assertions.assertEquals(
                expectedRoot.isEmpty()
                        ? Optional.empty()
                        : Optional.of(expectedRoot),
                t.root()
        );
        Assertions.assertEquals(expectedWhen, t.whenKey());
    }
}
