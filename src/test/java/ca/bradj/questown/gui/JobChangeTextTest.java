package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static ca.bradj.questown.RootsCsv.root;
import static ca.bradj.questown.RootsCsv.roots;

class JobChangeTextTest {

    @ParameterizedTest
    @CsvSource({
            "false, menu.unlock_root.insert_bop",
            "true, menu.unlock_root.click_unlock",
    })
    void prompt_asksForABlockOfProgressThenAPick(
            boolean hasBlockOfProgress,
            String expectedKey
    ) {
        Assertions.assertEquals(
                expectedKey, JobChangeText.promptKey(hasBlockOfProgress)
        );
    }

    @ParameterizedTest(name = "{0}, creative={1}, now={2}: {6}")
    @CsvSource({
            "miner, false, miner, menu.unlock_root.pick_root, miner, "
                    + "menu.unlock_root.when_now, a quest's root starts now",
            "baker, false, miner, menu.unlock_root.pick_root, baker, "
                    + "menu.unlock_root.when_morning, other roots wait",
            "baker, true, miner, menu.unlock_root.pick_root, baker, "
                    + "menu.unlock_root.when_now, creative starts now",
            "random, false, miner, menu.unlock_root.pick_random, '', "
                    + "menu.unlock_root.when_morning, random waits",
            "random, true, miner, menu.unlock_root.pick_random, '', "
                    + "menu.unlock_root.when_now, random in creative",
            "miner, false, '', menu.unlock_root.pick_root, miner, "
                    + "menu.unlock_root.when_morning, no quest: miner waits",
    })
    void pick_namesTheJobAndWhenTheChangeHappens(
            String root,
            boolean creative,
            String startingNow,
            String expectedKey,
            String expectedRoot,
            String expectedWhen,
            String reason
    ) {
        JobChangeText t = JobChangeText.forPick(
                root, creative, roots(startingNow)
        );

        Assertions.assertEquals(expectedKey, t.key(), reason);
        Assertions.assertEquals(root(expectedRoot), t.root(), reason);
        Assertions.assertEquals(expectedWhen, t.whenKey(), reason);
    }
}
