package ca.bradj.questown.commands.test;

import ca.bradj.questown.jobs.PickableRoots;

import java.util.List;
import java.util.Optional;

/**
 * The root a player picks on the change-profession screen for an open
 * job-change quest: the quest's own root, on whichever tab offers it. A
 * Block of Progress spent with no root picked rolls a random root, so an
 * automated spend picks the quest's root the way a player does.
 */
final class QuestRootPick {

    private QuestRootPick() {
    }

    /**
     * The first wanted root a change-profession tab offers this villager,
     * by the server's own offer rules (JobRootChangeMessage#isOffered and
     * JobRootPickCheck): the villager menu's starter tab while the town
     * shows it, or a school's lectern. Empty when neither offers any of them.
     *
     * @param wantedRoots        the roots of the open job-change quests this
     *                           villager may complete, oldest first
     * @param changeTabHidden    the town hides the villager's
     *                           change-profession tab
     * @param discoveredAtSchool the roots a school offers this villager
     */
    static Optional<String> firstOfferedRoot(
            List<String> wantedRoots,
            String currentRoot,
            boolean changeTabHidden,
            List<String> discoveredAtSchool,
            boolean townHasSchool
    ) {
        return wantedRoots.stream()
                .filter(root -> isOffered(
                        root, currentRoot, changeTabHidden,
                        discoveredAtSchool, townHasSchool
                ))
                .findFirst();
    }

    private static boolean isOffered(
            String root,
            String currentRoot,
            boolean changeTabHidden,
            List<String> discoveredAtSchool,
            boolean townHasSchool
    ) {
        boolean onStarterTab = !changeTabHidden
                && PickableRoots.canPickStarter(root, currentRoot);
        return onStarterTab || PickableRoots.canPickAtSchool(
                root, discoveredAtSchool, townHasSchool
        );
    }
}
