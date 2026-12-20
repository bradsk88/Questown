package ca.bradj.questown.town.entity;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

class HeldLinesTest {

    @Test
    void aHeldLineGoesOutAfterTheHold() {
        List<String> sent = new ArrayList<>();
        HeldLines<String, String> h = new HeldLines<>(200);

        h.hold("door", "destroyed", 0);
        h.release(199, sent::add);
        Assertions.assertEquals(List.of(), sent);
        h.release(200, sent::add);
        Assertions.assertEquals(List.of("destroyed"), sent);
        h.release(400, sent::add);
        Assertions.assertEquals(List.of("destroyed"), sent);
    }

    /** A wall broken and put back while building: nothing is said. */
    @Test
    void aCancelledLineNeverGoesOut() {
        List<String> sent = new ArrayList<>();
        HeldLines<String, String> h = new HeldLines<>(200);

        h.hold("door", "destroyed", 0);
        Assertions.assertEquals(Optional.of("destroyed"), h.cancel("door"));
        h.release(500, sent::add);
        Assertions.assertEquals(List.of(), sent);
    }

    @Test
    void cancellingOneDoorKeepsTheOthers() {
        List<String> sent = new ArrayList<>();
        HeldLines<String, String> h = new HeldLines<>(200);

        h.hold("a", "a destroyed", 0);
        h.hold("b", "b destroyed", 10);
        h.cancel("a");
        h.release(210, sent::add);
        Assertions.assertEquals(List.of("b destroyed"), sent);
        Assertions.assertEquals(Optional.empty(), h.cancel("c"));
    }

    /** Two reports of one destroyed room hold one line, timed from the first. */
    @Test
    void aSecondHoldForTheSameDoorKeepsTheFirst() {
        List<String> sent = new ArrayList<>();
        HeldLines<String, String> h = new HeldLines<>(200);

        h.hold("door", "first", 0);
        h.hold("door", "second", 150);
        h.release(200, sent::add);
        Assertions.assertEquals(List.of("first"), sent);
    }
}
