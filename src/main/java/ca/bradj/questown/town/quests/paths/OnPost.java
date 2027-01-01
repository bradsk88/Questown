package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;

import java.util.Optional;

/**
 * A path file's {@code on_post}: what happens once, as the batch posts.
 * {@code message} is chat text broadcast to the town as it posts, in
 * place of the "new quests are available" notice; with
 * {@code newQuestsNotice} off, a batch with no message posts silently.
 */
public record OnPost(
        ImmutableList<String> triggers,
        Optional<PathToast> pathToast,
        Optional<String> message,
        int blocksOfProgress,
        boolean newQuestsNotice
) {

    static final OnPost NOTHING = new OnPost(
            ImmutableList.of(), Optional.empty(), Optional.empty(), 0, true
    );

    /** False when the batch has its own message or turns the notice off. */
    public boolean noticeDue() {
        return newQuestsNotice && message.isEmpty();
    }

    /** A "path started" toast: a translation key and an item icon. */
    public record PathToast(String nameKey, String icon) {
    }
}
