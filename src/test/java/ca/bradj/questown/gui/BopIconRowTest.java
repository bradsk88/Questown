package ca.bradj.questown.gui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BopIconRowTest {

    @Test
    void upToFive_oneIconEach() {
        assertEquals(List.of(0, 1, 5), List.of(BopIconRow.icons(0), BopIconRow.icons(1), BopIconRow.icons(5)));
        assertEquals(List.of(false, false), List.of(BopIconRow.showsCount(1), BopIconRow.showsCount(5)));
    }

    @Test
    void sixOrMore_aCountAndOneIcon() {
        assertEquals(List.of(1, 1), List.of(BopIconRow.icons(6), BopIconRow.icons(64)));
        assertEquals(List.of(true, true), List.of(BopIconRow.showsCount(6), BopIconRow.showsCount(64)));
    }
}
