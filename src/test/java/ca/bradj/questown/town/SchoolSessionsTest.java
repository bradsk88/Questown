package ca.bradj.questown.town;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.UUID;
import java.util.stream.Stream;

class SchoolSessionsTest {

    private static final long VISIT_START = 0;

    private final UUID player = UUID.randomUUID();
    private final UUID lecternTown = UUID.randomUUID();
    private final UUID otherTown = UUID.randomUUID();

    static Stream<Arguments> ticksAfterTheVisit() {
        return Stream.of(
                Arguments.of("at the visit", VISIT_START, true),
                Arguments.of(
                        "one tick before it lapses",
                        VISIT_START + SchoolSessions.LASTS - 1,
                        true
                ),
                Arguments.of(
                        "the tick it lapses",
                        VISIT_START + SchoolSessions.LASTS,
                        false
                ),
                Arguments.of(
                        "long after it lapses",
                        VISIT_START + SchoolSessions.LASTS + 100,
                        false
                )
        );
    }

    @ParameterizedTest(name = "{0}: active={2}")
    @MethodSource("ticksAfterTheVisit")
    void aLecternVisit_countsForItsTown_untilItLapses(
            String when,
            long askedAt,
            boolean expected
    ) {
        SchoolSessions.start(player, lecternTown, VISIT_START);

        Assertions.assertEquals(
                expected,
                SchoolSessions.active(player, lecternTown, askedAt)
        );
    }

    @Test
    void aLecternVisit_doesNotCountForAnotherTown() {
        SchoolSessions.start(player, lecternTown, VISIT_START);

        Assertions.assertFalse(
                SchoolSessions.active(player, otherTown, VISIT_START)
        );
    }

    @Test
    void aNewerVisitAtAnotherTown_replacesTheFirst() {
        SchoolSessions.start(player, lecternTown, VISIT_START);
        SchoolSessions.start(player, otherTown, VISIT_START);

        Assertions.assertFalse(
                SchoolSessions.active(player, lecternTown, VISIT_START)
        );
    }

    @Test
    void aPlayerWithNoVisit_isNotActive() {
        Assertions.assertFalse(
                SchoolSessions.active(player, lecternTown, VISIT_START)
        );
    }

    @Test
    void anEndedVisit_isNotActive() {
        SchoolSessions.start(player, lecternTown, VISIT_START);
        SchoolSessions.end(player);

        Assertions.assertFalse(
                SchoolSessions.active(player, lecternTown, VISIT_START)
        );
    }
}
