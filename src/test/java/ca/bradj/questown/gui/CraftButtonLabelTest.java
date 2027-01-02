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
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CraftButtonLabelTest {

    private static Language before;

    @BeforeAll
    static void loadEnglish() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        String english = Files.readString(Path.of(
                "src/main/resources/assets/questown/lang/en_us.json"
        ));
        before = Language.getInstance();
        Language.inject(languageFrom(
                JsonParser.parseString(english).getAsJsonObject()
        ));
    }

    private static Language languageFrom(JsonObject lang) {
        return new Language() {
            @Override
            public String getOrDefault(String key, String fallback) {
                return lang.has(key) ? lang.get(key).getAsString() : fallback;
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
        };
    }

    @AfterAll
    static void restore() {
        Language.inject(before);
    }

    @ParameterizedTest(name = "{0} Blocks of Progress: nothing to name")
    @ValueSource(ints = {0, -1})
    void freeRecipe_keepsThePlainCraftLabel(int blocksOfProgress) {
        assertEquals(
                "Craft",
                CraftButtonLabel.forBopCost(blocksOfProgress).getString()
        );
    }

    @ParameterizedTest(name = "{0} Blocks of Progress shows ''{1}''")
    @CsvSource({
            "1, Craft (1 BOP)",
            "3, Craft (3 BOP)"
    })
    void costlyRecipe_namesItsBlocksOfProgressOnTheButton(
            int blocksOfProgress,
            String expected
    ) {
        assertEquals(
                expected,
                CraftButtonLabel.forBopCost(blocksOfProgress).getString()
        );
    }
}
