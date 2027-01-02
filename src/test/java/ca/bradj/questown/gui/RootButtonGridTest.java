package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RootButtonGridTest {

    @ParameterizedTest(name = "{4}")
    @CsvSource({
            "0, 3, 100, 56, one row starts at the left on the button line",
            "2, 3, 144, 56, each button is one step right of the last",
            "6, 7, 232, 56, seven buttons still fit one row",
            "0, 8, 100, 34, with 8 the first row sits one step above",
            "6, 8, 232, 34, the 7th button ends the upper row",
            "7, 8, 100, 56, the 8th button wraps to the button line",
            "11, 12, 188, 56, the last row stays on the button line",
    })
    void rowsFillLeftToRightAndEndOnTheButtonLine(
            int index,
            int count,
            int expectedX,
            int expectedY,
            String why
    ) {
        Assertions.assertEquals(
                expectedX, RootButtonGrid.x(100, index), why
        );
        Assertions.assertEquals(
                expectedY, RootButtonGrid.y(56, index, count), why
        );
    }
}
