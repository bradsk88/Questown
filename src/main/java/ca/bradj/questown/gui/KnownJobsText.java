package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The work-request confirm screen's two lines saying how many known jobs
 * produce the requested item.
 */
public final class KnownJobsText {

    private KnownJobsText() {
    }

    public static List<Component> lines(int jobCount) {
        return List.of(
                Compat.translatable(
                        "menu.work_add_confirm.there_are_n_known_jobs",
                        jobCount
                ),
                Compat.translatable(
                        "menu.work_add_confirm.which_produce_this_item"
                )
        );
    }
}
