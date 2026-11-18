package dev.paraf0x.quickcommands.ui;

import java.util.ArrayList;
import java.util.List;

/** Places the button column left of the inventory. Pure, so it can be tested without a client. */
public final class ColumnLayout {
    private ColumnLayout() {}

    /**
     * Fills downward from {@code top}, right-aligned at {@code anchorRight - 2}. When the next button would end below
     * {@code screenHeight - 4}, a new column starts further left. Returns an empty list when any button would start
     * left of {@code minLeft}, so the column hides instead of overlapping the screen edge.
     */
    public static List<Rect> place(int count, int anchorRight, int top, int screenHeight, int buttonW, int buttonH,
                                   int gap, int minLeft) {
        var out = new ArrayList<Rect>(count);
        int x = anchorRight - 2 - buttonW;
        int y = top;
        for (int i = 0; i < count; i++) {
            if (y > top && y + buttonH > screenHeight - 4) {
                x -= buttonW + gap;
                y = top;
            }
            if (x < minLeft) return List.of();
            out.add(new Rect(x, y, buttonW, buttonH));
            y += buttonH + gap;
        }
        return out;
    }
}
