package ca.bradj.questown.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A recipe that spends Blocks of Progress names the cost on its button. */
class CraftButtonLabelTest {

    private static final Path LANG = Path.of(
            "src/main/resources/assets/questown/lang/en_us.json"
    );
    private static Language before;

    @BeforeAll
    static void loadEnglish() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonObject lang = JsonParser.parseString(Files.readString(LANG))
                .getAsJsonObject();
        before = Language.getInstance();
        Language.inject(new Language() {
            @Override
            public String getOrDefault(String key) {
                return lang.has(key) ? lang.get(key).getAsString() : key;
            }

            @Override
            public boolean has(String key) {
                return lang.has(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText text) {
                return FormattedCharSequence.EMPTY;
            }
        });
    }

    @AfterAll
    static void restore() {
        Language.inject(before);
    }

    @ParameterizedTest
    @CsvSource({
            "0, Craft",
            "1, Craft (1 BOP)",
            "3, Craft (3 BOP)"
    })
    void labelNamesTheBopCost(int blocksOfProgress, String expected) {
        assertEquals(
                expected,
                CraftButtonLabel.forBopCost(blocksOfProgress).getString()
        );
    }
}
