package ca.bradj.questown.gui;

import ca.bradj.questown.town.quests.Quest;
import org.jetbrains.annotations.Nullable;

/**
 * The "(n/m)" on an open item, loot or villager-level quest card. A completed
 * card shows no count: its check mark says it is done.
 */
public final class QuestCardProgress {

    private QuestCardProgress() {
    }

    public static @Nullable Integer shown(
            Quest.QuestType type,
            Quest.QuestStatus status,
            @Nullable Integer live
    ) {
        if (status == Quest.QuestStatus.COMPLETED || !hasCount(type)) {
            return null;
        }
        return live;
    }

    private static boolean hasCount(Quest.QuestType type) {
        return type == Quest.QuestType.ITEM
                || type == Quest.QuestType.LOOT
                || type == Quest.QuestType.VILLAGER_LEVEL;
    }
}
