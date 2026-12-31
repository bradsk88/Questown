package ca.bradj.questown.gui;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KnownJobsTextTest {

    @BeforeAll
    static void loadEnglish() throws IOException {
        EnglishLanguage.install();
    }

    @AfterAll
    static void restore() {
        EnglishLanguage.restore();
    }

    @ParameterizedTest
    @CsvSource({
            "0, There are (0) known jobs which produce it.",
            "1, There are (1) known jobs which produce it.",
            "12, There are (12) known jobs which produce it."
    })
    void everyCountGoesInBracketsBecauseTheTextHasNoPluralForm(
            int jobCount,
            String expected
    ) {
        KnownJobsText text = KnownJobsText.forJobCount(jobCount);
        assertEquals(
                expected,
                text.countLine().getString()
                        + " "
                        + text.produceLine().getString()
        );
    }
}
