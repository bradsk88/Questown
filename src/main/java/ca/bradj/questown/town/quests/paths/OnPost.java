package ca.bradj.questown.town.quests.paths;

import com.google.common.collect.ImmutableList;

import java.util.Optional;

/**
 * A path file's {@code on_post}: what happens once, as the batch posts.
 * {@code message} is chat text broadcast to the town as it posts.
 */
public record OnPost(
        ImmutableList<String> triggers,
        Optional<PathToast> pathToast,
        Optional<String> message,
        int blocksOfProgress
) {

    static final OnPost NOTHING = new OnPost(
            ImmutableList.of(), Optional.empty(), Optional.empty(), 0
    );

    /** A "path started" toast: a translation key and an item icon. */
    public record PathToast(String nameKey, String icon) {
    }
}
