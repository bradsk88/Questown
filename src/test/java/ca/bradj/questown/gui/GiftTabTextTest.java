package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The gift tab's words, read through the game's lang lookup in English. */
class GiftTabTextTest {

    private static final Path LANG =
            Path.of("src/main/resources/assets/questown/lang/en_us.json");
    private static JsonObject english;
    private static Language before;

    @BeforeAll
    static void loadEnglish() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        english = JsonParser.parseString(Files.readString(LANG))
                .getAsJsonObject();
        before = Language.getInstance();
        Language.inject(englishLanguage());
    }

    private static Language englishLanguage() {
        return new Language() {
            @Override
            public String getOrDefault(String key, String fallback) {
                return english.has(key)
                        ? english.get(key).getAsString()
                        : fallback;
            }

            @Override
            public boolean has(String key) {
                return english.has(key);
            }

            @Override
            public boolean isDefaultRightToLeft() {
                return false;
            }

            @Override
            public FormattedCharSequence getVisualOrder(FormattedText text) {
                return FormattedCharSequence.forward(
                        text.getString(), Style.EMPTY
                );
            }
        };
    }

    @AfterAll
    static void restore() {
        Language.inject(before);
    }

    @Test
    void title_readsStartingAVillageIsDifficult() {
        assertEquals("Starting a village is difficult",
                GiftTabText.title().getString());
    }

    @Test
    void claimButton_readsClaimFreeGift() {
        assertEquals("Claim free gift", GiftTabText.claimButton().getString());
    }

    @Test
    void tabTooltip_readsFreeGift() {
        assertEquals("Free gift",
                Compat.translatable(FlagTabs.GIFT_TAB_KEY).getString());
    }
}
