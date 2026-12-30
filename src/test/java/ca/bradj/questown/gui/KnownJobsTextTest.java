package ca.bradj.questown.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KnownJobsTextTest {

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

    private static String shown(int jobCount) {
        return KnownJobsText.lines(jobCount)
                            .stream()
                            .map(Component::getString)
                            .collect(Collectors.joining(" "));
    }

    @Test
    void oneProducerReadsAsTheBracketedCountTemplate() {
        assertEquals("There are (1) known jobs which produce it.", shown(1));
    }

    @Test
    void manyProducersKeepTheSameTemplate() {
        assertEquals("There are (12) known jobs which produce it.", shown(12));
    }
}
