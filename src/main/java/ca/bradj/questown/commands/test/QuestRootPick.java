package ca.bradj.questown.commands.test;

import ca.bradj.questown.jobs.PickableRoots;

import java.util.List;
import java.util.Optional;

/**
 * The root a player picks on the change-profession screen for an open
 * job-change quest: the quest's own root, on whichever tab offers it. Since
 * the free job pick, a Block of Progress spent with no pick rolls a random
 * root, so the village driver picks the way a player does.
 */
final class QuestRootPick {

    private QuestRootPick() {
    }

    /**
     * The first wanted root a change-profession tab offers this villager,
     * by the server's own offer rules (JobRootChangeMessage#isOffered): the
     * villager menu's starter tab while the town shows it, or a school's
     * lectern. Empty when neither offers any of them.
     *
     * @param wantedRoots        the roots of the open job-change quests this
     *                           villager may complete, oldest first
     * @param starterTabHidden   the town hides the villager's
     *                           change-profession tab
     * @param discoveredAtSchool the roots a school offers this villager
     */
    static Optional<String> offered(
            List<String> wantedRoots,
            String currentRoot,
            boolean starterTabHidden,
            List<String> discoveredAtSchool,
            boolean townHasSchool
    ) {
        return wantedRoots.stream()
                .filter(root -> onStarterTab(
                        root, currentRoot, starterTabHidden
                ) || PickableRoots.canPickAtSchool(
                        root, discoveredAtSchool, townHasSchool
                ))
                .findFirst();
    }

    private static boolean onStarterTab(
            String root,
            String currentRoot,
            boolean starterTabHidden
    ) {
        return !starterTabHidden
                && PickableRoots.canPickStarter(root, currentRoot);
    }
}
