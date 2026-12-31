package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

class SchoolTabsTest {

    @Test
    void oneOpenLecternTabWhoseClickDoesNotThrow() {
        List<Tab> tabs = SchoolTabs.tabs();

        Assertions.assertEquals(
                List.of("tooltips.school"),
                tabs.stream().map(Tab::titleKey).toList()
        );
        Assertions.assertTrue(tabs.get(0).selected());
        Assertions.assertFalse(tabs.get(0).hasNotification());
        Assertions.assertDoesNotThrow(() -> tabs.get(0).onClick().run());
    }
}
