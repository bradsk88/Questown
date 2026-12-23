package ca.bradj.questown.gui;

import com.google.common.collect.ImmutableList;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** At night a relaxing villager's status reads as resting; other lines stay as they are. */
class JobTooltipsNightTest {

    private static String key(Component c) {
        return ((TranslatableContents) c.getContents()).getKey();
    }

    @Test
    void downtimeLine_readsAsRestingAtNight() {
        ImmutableList<Component> lines = ImmutableList.of(
                Component.translatable(JobTooltips.DOWNTIME_KEY, "Hunter"),
                Component.translatable("questown.tooltips.villagers.job_common.click_to_learn")
        );

        ImmutableList<Component> night = JobTooltips.restingAtNight(lines);

        assertEquals(JobTooltips.DOWNTIME_KEY + "_NIGHT", key(night.get(0)));
        assertEquals("Hunter", ((TranslatableContents) night.get(0).getContents()).getArgs()[0]);
        assertEquals("questown.tooltips.villagers.job_common.click_to_learn", key(night.get(1)));
    }

    @Test
    void nightIsTheBedWindow() {
        assertFalse(JobTooltips.isNight(6000));
        assertFalse(JobTooltips.isNight(12541));
        assertTrue(JobTooltips.isNight(12542));
        assertTrue(JobTooltips.isNight(24000 + 18000));
        assertFalse(JobTooltips.isNight(23460));
    }
}
