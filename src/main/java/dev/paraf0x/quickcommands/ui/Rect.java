package dev.paraf0x.quickcommands.ui;

/** Integer rectangle in GUI-scaled pixels. */
public record Rect(int x, int y, int w, int h) {
    public int right() { return x + w; }

    public int bottom() { return y + h; }

    public boolean isEmpty() { return w <= 0 || h <= 0; }

    public boolean overlaps(Rect o) {
        if (isEmpty() || o.isEmpty()) return false;
        return x < o.right() && o.x < right() && y < o.bottom() && o.y < bottom();
    }

    public boolean contains(double px, double py) {
        return px >= x && px < right() && py >= y && py < bottom();
    }
}
