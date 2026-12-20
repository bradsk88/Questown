package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.declarative.nomc.WorkSeekerJob;
import ca.bradj.questown.jobs.production.ProductionStatus;
import com.google.common.collect.ImmutableList;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.SharedConstants;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.FormattedCharSequence;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A villager looking for work with nowhere to put its loot shows the crossed-out chest icon
 * (StatusArt NO_SPACE), so its tooltip says the same thing, not the "busy with their work" fallback.
 */
class WorkSeekerNoSpaceTooltipTest {

    private static final Path LANG = Path.of("src/main/resources/assets/questown/lang/en_us.json");
    private static Language before;

    @BeforeAll
    static void loadEnglish() throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonObject lang = JsonParser.parseString(Files.readString(LANG)).getAsJsonObject();
        before = Language.getInstance();
        Language.inject(new Language() {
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
        });
    }

    @AfterAll
    static void restore() {
        Language.inject(before);
    }

    @Test
    void seekerWithNoSpace_saysItHasNowhereToPutItems() {
        ImmutableList<Component> lines = JobTooltips.buildStandardTooltipKeys(
                ProductionStatus.NO_SPACE, WorkSeekerJob.newIDForRoot("crafter")
        );

        assertEquals(
                List.of(
                        "%s has nowhere to put their items.",
                        "Storage is full or missing: add a chest to a room."
                ),
                lines.stream()
                     .map(c -> Language.getInstance().getOrDefault(((TranslatableContents) c.getContents()).getKey()))
                     .toList()
        );
    }
}
