package ca.bradj.questown.gui;

import com.google.common.collect.ImmutableList;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Supplier;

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
     * A quest's own flavor text replaces the text its kind gives the card.
     * The grey click hint stays under either.
     */
    static <T> @Nullable List<T> cardLines(
            List<T> flavorLines,
            Supplier<@Nullable List<T>> kindLines,
            @Nullable T clickHint
    ) {
        List<T> text = flavorLines.isEmpty() ? kindLines.get() : flavorLines;
        if (text == null) {
            return null;
        }
        if (clickHint == null) {
            return text;
        }
        return ImmutableList.<T>builder().addAll(text).add(clickHint).build();
    }

    /** A locked card keeps its flavor text hidden until it unlocks. */
    static boolean showsFlavorText(UIQuest quest) {
        String text = quest.getFlavorText();
        boolean hasText = text != null && !text.isEmpty();
        return hasText && quest.getLockedUntilLevel() == null;
    }
}
