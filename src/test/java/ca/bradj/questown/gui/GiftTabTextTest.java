package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import ca.bradj.questown.town.FreeGift;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The gift tab reads in English as the dev wrote it. */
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
            public String getOrDefault(String key) {
                return english.has(key)
                        ? english.get(key).getAsString()
                        : key;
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
                return FormattedCharSequence.EMPTY;
            }
        };
    }

    @AfterAll
    static void restore() {
        Language.inject(before);
    }

    @Test
    void screen_saysWhatTheDevWrote() {
        assertEquals("Starting a village is difficult",
                GiftTabText.title().getString());
        assertEquals("Claim free gift", GiftTabText.claimButton().getString());
    }

    @Test
    void tabTooltip_namesTheGift() {
        assertEquals("Free gift",
                Compat.translatable(FlagTabs.GIFT_TAB_KEY).getString());
    }

    @Test
    void everyClaimMessage_hasEnglish() {
        for (FreeGift.Outcome outcome : FreeGift.Outcome.values()) {
            if (outcome.messageKey() != null) {
                assertTrue(english.has(outcome.messageKey()),
                        outcome.messageKey());
            }
        }
    }
}
