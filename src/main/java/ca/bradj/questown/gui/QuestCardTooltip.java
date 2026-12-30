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

    /**
     * A quest's own flavor text replaces the text its Quest.QuestType gives
     * the card. The click hint lines follow whichever text is shown; null
     * type text with no flavor text means the card has no tooltip.
     */
    static <T> @Nullable List<T> cardLines(
            List<T> flavorLines,
            @Nullable List<T> typeLines,
            List<T> clickHintLines
    ) {
        List<T> text = flavorLines.isEmpty() ? typeLines : flavorLines;
        if (text == null) {
            return null;
        }
        return ImmutableList.<T>builder()
                .addAll(text)
                .addAll(clickHintLines)
                .build();
    }

    /** A locked card keeps its flavor text hidden until it unlocks. */
    static boolean showsFlavorText(UIQuest quest) {
        String text = quest.getFlavorText();
        boolean hasText = text != null && !text.isEmpty();
        return hasText && quest.getLockedUntilLevel() == null;
    }
}
