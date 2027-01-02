package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.PickableRoots;

import java.util.Collection;
import java.util.Optional;

/**
 * A root button's tooltip on the change-job panel: the job it gives and when
 * the change happens.
 *
 * @param root the job's root; empty for {@link PickableRoots#RANDOM}
 */
public record JobChangeText(String key, Optional<String> root, String whenKey) {

    /**
     * The {@link JobChangeConfirmScreen}'s prompt line: insert a Block of
     * Progress, or pick a root.
     */
    static String promptKey(boolean hasBlockOfProgress) {
        if (hasBlockOfProgress) {
            return "menu.unlock_root.click_unlock";
        }
        return "menu.unlock_root.insert_bop";
    }

    /**
     * @param startingNow the roots whose pick applies at the spend; in
     *                    creative every pick does
     */
    static JobChangeText forPick(
            String root,
            boolean creative,
            Collection<String> startingNow
    ) {
        boolean now = creative || startingNow.contains(root);
        String when = now
                ? "menu.unlock_root.when_now"
                : "menu.unlock_root.when_morning";
        if (PickableRoots.RANDOM.equals(root)) {
            return new JobChangeText(
                    "menu.unlock_root.pick_random", Optional.empty(), when
            );
        }
        return new JobChangeText(
                "menu.unlock_root.pick_root", Optional.of(root), when
        );
    }
}
