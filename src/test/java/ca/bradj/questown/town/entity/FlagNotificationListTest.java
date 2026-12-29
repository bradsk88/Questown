package ca.bradj.questown.town.entity;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FlagNotificationListTest {

    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();
    private static final UUID C = UUID.randomUUID();

    static Stream<Arguments> uses() {
        return Stream.of(
                Arguments.of(
                        "a repeat moves to the front",
                        List.of(A, B, A), 5, 5, List.of(A, B)
                ),
                Arguments.of(
                        "the oldest drops off past the limit",
                        List.of(A, B, C), 2, 2, List.of(C, B)
                ),
                Arguments.of(
                        "a config lowered since the list filled sends to the"
                                + " most recent only",
                        List.of(A, B, C), 5, 1, List.of(C)
                )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("uses")
    void recipients_areTheMostRecentUsers_upToTheLimitReadNow(
            String why,
            List<UUID> usedInOrder,
            int limitWhenUsed,
            int limitWhenRead,
            List<UUID> expected
    ) {
        FlagNotificationList l = new FlagNotificationList();
        usedInOrder.forEach(p -> l.interacted(p, limitWhenUsed));

        assertEquals(expected, l.recipients(limitWhenRead));
    }

    @Test
    void optingOut_removesThePlayer_andUsingTheFlagAgainDoesNotReAddThem() {
        FlagNotificationList l = new FlagNotificationList();
        l.interacted(A, 2);
        l.interacted(B, 2);
        l.optOut(B);
        l.interacted(B, 2);
        l.interacted(C, 2);

        assertEquals(List.of(C, A), l.recipients(2));
    }

    @Test
    void optingBackIn_joinsAtTheFront_becauseTurningNotificationsOnIsAUse() {
        FlagNotificationList l = new FlagNotificationList();
        l.interacted(A, 5);
        l.optOut(A);
        l.interacted(B, 5);
        l.optIn(A, 5);

        assertEquals(List.of(A, B), l.recipients(5));
    }

    @Test
    void optingIn_withoutHavingOptedOut_leavesTheOrder_sinceNothingChanged() {
        FlagNotificationList l = new FlagNotificationList();
        l.interacted(A, 5);
        l.interacted(B, 5);
        l.optIn(A, 5);

        assertEquals(List.of(B, A), l.recipients(5));
    }

    @Test
    void online_skipsListedPlayersWhoAreOffline_andKeepsTheOrder() {
        FlagNotificationList l = new FlagNotificationList();
        l.interacted(A, 5);
        l.interacted(B, 5);
        l.interacted(C, 5);

        List<String> online = l.online(
                5, id -> id.equals(B) ? Optional.empty() : Optional.of(name(id))
        );

        assertEquals(List.of("C", "A"), online);
    }

    @Test
    void listAndOptOuts_surviveASaveAndLoad() {
        FlagNotificationList before = new FlagNotificationList();
        before.interacted(A, 5);
        before.interacted(B, 5);
        before.optOut(C);
        CompoundTag tag = new CompoundTag();
        before.save(tag);

        FlagNotificationList after = new FlagNotificationList();
        after.load(tag);

        assertEquals(List.of(B, A), after.recipients(5));
        assertTrue(after.isOptedOut(C));
    }

    @Test
    void aFlagSavedBeforeTheList_loadsWithNobodyListed_insteadOfFailing() {
        FlagNotificationList l = new FlagNotificationList();

        l.load(new CompoundTag());

        assertEquals(List.of(), l.recipients(5));
    }

    private static String name(UUID id) {
        if (id.equals(A)) {
            return "A";
        }
        if (id.equals(B)) {
            return "B";
        }
        return "C";
    }
}
