package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

class FlagTabsSchoolTest {

    @Test
    void theSchoolListHasOneOpenLecternTab() {
        List<Tab> tabs = FlagTabs.schoolTabs();

        Assertions.assertEquals(
                List.of("tooltips.school"),
                tabs.stream().map(Tab::titleKey).toList()
        );
        Assertions.assertTrue(tabs.get(0).selected());
        Assertions.assertFalse(tabs.get(0).hasNotification());
    }

    @Test
    void clickingTheOnlyTabDoesNothing() {
        Assertions.assertDoesNotThrow(
                () -> FlagTabs.schoolTabs().get(0).onClick().run()
        );
    }

    @ParameterizedTest
    @CsvSource({
            "DEFAULT, FLAG",
            "CHANGE_ROOT, SCHOOL",
    })
    void theLecternListDrawsTheSchoolTabAndTheFlagListItsOwn(
            String preset,
            VillagerListBehaviour.TabStrip expected
    ) {
        VillagerListBehaviour behaviour = preset.equals("DEFAULT")
                ? VillagerListBehaviour.DEFAULT
                : VillagerListBehaviour.CHANGE_ROOT;

        Assertions.assertEquals(expected, behaviour.tabStrip());
    }
}
