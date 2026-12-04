package ca.bradj.questown.town.entity;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PathsComingSoonNoticeTest {

    private static final UUID FIRST_PLAYER = UUID.randomUUID();
    private static final UUID SECOND_PLAYER = UUID.randomUUID();

    @Test
    void eachPlayer_seesItOnce() {
        PathsComingSoonNotice notice = new PathsComingSoonNotice();

        assertEquals(
                List.of(true, false, true, false),
                List.of(
                        notice.firstView(FIRST_PLAYER),
                        notice.firstView(FIRST_PLAYER),
                        notice.firstView(SECOND_PLAYER),
                        notice.firstView(SECOND_PLAYER)
                )
        );
    }

    @Test
    void whoHasSeenIt_survivesASaveAndLoad() {
        PathsComingSoonNotice before = new PathsComingSoonNotice();
        before.firstView(FIRST_PLAYER);
        CompoundTag tag = new CompoundTag();
        before.save(tag);

        PathsComingSoonNotice after = new PathsComingSoonNotice();
        after.load(tag);

        assertEquals(List.of(false, true), List.of(after.firstView(FIRST_PLAYER), after.firstView(SECOND_PLAYER)));
    }

    @Test
    void aFlagSavedWithoutTheList_loadsAsNobodyHasSeenIt() {
        PathsComingSoonNotice notice = new PathsComingSoonNotice();

        notice.load(new CompoundTag());

        assertTrue(notice.firstView(FIRST_PLAYER));
    }
}
