package ca.bradj.questown.gui;

import ca.bradj.questown.mc.Compat;
import net.minecraft.network.chat.Component;

/**
 * How many known jobs produce a requested item, as two lines: the count line,
 * then the "which produce it" line.
 */
record KnownJobsText(Component countLine, Component produceLine) {

    static KnownJobsText forJobCount(int jobCount) {
        return new KnownJobsText(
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
