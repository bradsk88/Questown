package ca.bradj.questown.gui;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RootButtonGridTest {

    private static final int LEFT = 100;
    private static final int BUTTON_LINE = 56;

    @ParameterizedTest
    @CsvSource({
            "0, 3, 100, 56",
            "2, 3, 144, 56",
            "6, 7, 232, 56",
            "0, 8, 100, 34",
            "6, 8, 232, 34",
            "7, 8, 100, 56",
            "11, 12, 188, 56",
    })
    void rowsFillLeftToRightAndEndOnTheButtonLine(
            int index,
            int count,
            int expectedX,
            int expectedY
    ) {
        Assertions.assertEquals(expectedX, RootButtonGrid.x(LEFT, index));
        Assertions.assertEquals(
                expectedY, RootButtonGrid.y(BUTTON_LINE, index, count)
        );
    }
}
