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

    public static final RootOffers NONE = new RootOffers(List.of(), List.of());

    public RootOffers {
        discoveredAtSchool = ImmutableList.copyOf(discoveredAtSchool);
        startingNow = ImmutableList.copyOf(startingNow);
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
        return buf.readCollection(ArrayList::new, FriendlyByteBuf::readUtf);
    }
}
