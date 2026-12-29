package ca.bradj.questown.gui;

import com.google.common.collect.ImmutableList;
import org.jetbrains.annotations.Nullable;

import java.util.List;

final class QuestCardTooltip {

    private QuestCardTooltip() {
    }

    /**
     * A cut-off title shows whole on hover, above the card's instructions, so
     * hovering the title doesn't hide them.
     */
    static <T> List<T> withFullTitle(T fullTitle, @Nullable List<T> cardTooltip) {
        ImmutableList.Builder<T> lines = ImmutableList.builder();
        lines.add(fullTitle);
        if (cardTooltip != null) {
            lines.addAll(cardTooltip);
        }
        return lines.build();
    }

    static boolean hasFlavorText(UIQuest quest) {
        String text = quest.getFlavorText();
        return text != null && !text.isEmpty();
    }
}
