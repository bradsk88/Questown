package ca.bradj.questown.gui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Installs the mod's en_us.json as the game's {@link Language}, so tests can
 * read translated text, and puts the previous language back afterwards.
 */
final class EnglishLanguage {

    private static Language before;

    private EnglishLanguage() {
    }

    static void install() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of(
                "src/main/resources/assets/questown/lang/en_us.json"
        ))).getAsJsonObject();
        before = Language.getInstance();
        Language.inject(backedBy(lang));
    }

    static void restore() {
        Language.inject(before);
    }

    private static Language backedBy(JsonObject lang) {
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
                return FormattedCharSequence.forward(
                        text.getString(),
                        Style.EMPTY
                );
            }
        };
    }
}
