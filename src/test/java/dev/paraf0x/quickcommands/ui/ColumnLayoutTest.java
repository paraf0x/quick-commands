package dev.paraf0x.quickcommands.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class ColumnLayoutTest {
    @Test void threeButtonsFitOneRightAlignedColumn() {
        List<Rect> r = ColumnLayout.place(3, 100, 10, 240, 60, 16, 2, 2);
        assertEquals(List.of(new Rect(38, 10, 60, 16), new Rect(38, 28, 60, 16), new Rect(38, 46, 60, 16)), r);
    }

    @Test void thirtyButtonsWrapIntoTwoColumns() {
        List<Rect> r = ColumnLayout.place(30, 300, 10, 400, 60, 16, 2, 2);
        assertEquals(30, r.size());
        long right = r.stream().filter(b -> b.x() == 238).count();
        long left = r.stream().filter(b -> b.x() == 176).count();
        assertEquals(30, right + left);
        assertEquals(21L, right);
        assertEquals(9L, left);
        assertTrue(r.stream().allMatch(b -> b.bottom() <= 396));
        assertEquals(10, r.get((int) right).y());
    }

    @Test void notEnoughRoomHidesTheColumn() {
        assertTrue(ColumnLayout.place(3, 50, 10, 240, 60, 16, 2, 2).isEmpty());
        assertTrue(ColumnLayout.place(30, 120, 10, 400, 60, 16, 2, 2).isEmpty());
    }

    @Test void exactlyAtMinLeftStillFits() {
        assertFalse(ColumnLayout.place(1, 64, 10, 240, 60, 16, 2, 2).isEmpty());
        assertTrue(ColumnLayout.place(1, 63, 10, 240, 60, 16, 2, 2).isEmpty());
    }
}
