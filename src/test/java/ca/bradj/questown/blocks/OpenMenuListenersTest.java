package ca.bradj.questown.blocks;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

class OpenMenuListenersTest {

    private static final OpenMenuListener TOWN = (sp, skipToAdd) -> {
    };
    private static final OpenMenuListener OTHER_TOWN = (sp, skipToAdd) -> {
    };

    private static List<OpenMenuListener> notified(OpenMenuListeners listeners) {
        List<OpenMenuListener> out = new ArrayList<>();
        listeners.forEach(out::add);
        return out;
    }

    @Test
    void aTownWithTwoBoards_isNotifiedOnce() {
        OpenMenuListeners listeners = new OpenMenuListeners();
        listeners.add(TOWN);
        listeners.add(TOWN);

        Assertions.assertEquals(List.of(TOWN), notified(listeners));
    }

    @Test
    void aRemovedTown_isNotNotified() {
        OpenMenuListeners listeners = new OpenMenuListeners();
        listeners.add(TOWN);
        listeners.add(OTHER_TOWN);

        listeners.remove(TOWN);

        Assertions.assertEquals(List.of(OTHER_TOWN), notified(listeners));
    }
}
