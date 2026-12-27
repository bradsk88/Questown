package ca.bradj.questown.gui;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/** Counts the town's Blocks of Progress by the job root that earned them, for the "Earned by" line. */
public final class BopEarnedBy {

    /** Key for the untagged ones: quest and tutorial rewards carry no job root. */
    public static final String QUEST_REWARDS = "";

    private BopEarnedBy() {
    }

    /** Job roots in first-seen order, then {@link #QUEST_REWARDS} last if any; the counts add up to {@code roots.size()}. */
    public static Map<String, Integer> count(Collection<String> roots) {
        Map<String, Integer> byRoot = new LinkedHashMap<>();
        int untagged = 0;
        for (String root : roots) {
            if (root == null || root.isEmpty()) {
                untagged++;
            } else {
                byRoot.merge(root, 1, Integer::sum);
            }
        }
        if (untagged > 0) {
            byRoot.put(QUEST_REWARDS, untagged);
        }
        return byRoot;
    }
}
