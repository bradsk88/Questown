package ca.bradj.questown.gui;

import ca.bradj.questown.jobs.PickableRoots;
import com.google.common.collect.ImmutableList;
import net.minecraft.network.FriendlyByteBuf;

import java.util.ArrayList;
import java.util.List;

/**
 * What a villager's change-root tab needs from its town, sent when the menu
 * opens.
 *
 * @param discoveredAtSchool the roots a school offers this villager; see
 *                           {@link PickableRoots#discoveredAtSchool}
 * @param startingNow        the roots whose pick applies at the spend
 */
public record RootOffers(
        List<String> discoveredAtSchool,
        List<String> startingNow
) {

    public static final RootOffers NONE =
            new RootOffers(List.of(), List.of());

    /** The roots this tab offers a villager of {@code currentRoot}. */
    public List<String> offered(
            RootChoices choices,
            String currentRoot
    ) {
        if (choices == RootChoices.DISCOVERED_OR_RANDOM) {
            return PickableRoots.atSchool(discoveredAtSchool);
        }
        return PickableRoots.starters(currentRoot);
    }

    void write(FriendlyByteBuf buf) {
        buf.writeCollection(discoveredAtSchool, FriendlyByteBuf::writeUtf);
        buf.writeCollection(startingNow, FriendlyByteBuf::writeUtf);
    }

    static RootOffers read(FriendlyByteBuf buf) {
        List<String> discovered = readRoots(buf);
        List<String> startingNow = readRoots(buf);
        return new RootOffers(discovered, startingNow);
    }

    private static List<String> readRoots(FriendlyByteBuf buf) {
        List<String> roots = buf.readCollection(
                ArrayList::new, FriendlyByteBuf::readUtf
        );
        return ImmutableList.copyOf(roots);
    }
}
