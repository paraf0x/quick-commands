package dev.paraf0x.quickcommands.ui;

import dev.paraf0x.quickcommands.client.ClickLog;
import dev.paraf0x.quickcommands.client.ConfigHolder;
import dev.paraf0x.quickcommands.client.Sender;
import dev.paraf0x.quickcommands.core.CommandFilter;
import dev.paraf0x.quickcommands.core.Placeholders;
import dev.paraf0x.quickcommands.core.Shortcut;
import dev.paraf0x.quickcommands.mixin.AbstractContainerScreenAccessor;
import dev.paraf0x.quickcommands.mixin.AbstractRecipeBookScreenAccessor;
import dev.paraf0x.quickcommands.mixin.RecipeBookComponentAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * One button per shortcut, plus a gear button, in a column left of the inventory (and left of the recipe book when it
 * is open). Mixins into the inventory screen call in (init, render, mouse, keys), so no Fabric screen event is
 * involved and launchers that replace the event dispatch cannot cut it off. {@link #install} runs on every init and
 * builds a fresh instance. The recipe book toggles without a re-init, so the layout is checked every frame.
 */
public final class InventoryColumn {
    private static final int BUTTON_H = 16;
    private static final int GAP = 2;
    private static final int MIN_LEFT = 2;
    private static final int MIN_W = 48;
    private static final int MAX_W = 100;
    /** The recipe book's category tabs stick out this far left of its panel. */
    private static final int BOOK_TABS_W = 32;
    private static final long FLASH_MS = 300;
    private static final String GEAR = "⚙ Edit";

    private record Entry(String label, String command) {
        boolean gear() { return command == null; }
    }

    private final Minecraft mc;
    private final InventoryScreen screen;
    private final Font font;
    private final int screenH;
    private final int screenW;
    private final List<Entry> entries = new ArrayList<>();
    private final long[] flashAt;
    private final int wanted;
    private List<Rect> rects = List.of();
    private int lastAnchor = Integer.MIN_VALUE;
    private PlaceholderDialog dialog;
    private boolean swallowRelease;
    private static InventoryColumn current;

    public static void install(Minecraft mc, InventoryScreen screen, int w, int h) {
        current = new InventoryColumn(mc, screen, w, h);
        ClickLog.opened("InventoryScreen", w, h, mc.getWindow().getGuiScale());
    }

    /** Button rectangles of the latest column in layout order (gametest hook). */
    public static List<Rect> debugRects() {
        return current == null ? List.of() : current.rects;
    }

    /** Send button of the open dialog, or null (gametest hook). */
    public static Rect debugSendRect() {
        return current == null || current.dialog == null ? null : current.dialog.sendButton();
    }

    /** True while the placeholder dialog is open (gametest hook). */
    public static boolean debugDialogOpen() {
        return current != null && current.dialog != null;
    }

    private InventoryColumn(Minecraft mc, InventoryScreen screen, int w, int h) {
        this.mc = mc;
        this.screen = screen;
        this.font = mc.font;
        this.screenW = w;
        this.screenH = h;
        for (Shortcut s : ConfigHolder.get().shortcuts()) entries.add(new Entry(s.label(), s.command()));
        entries.add(new Entry(GEAR, null));
        flashAt = new long[entries.size()];
        java.util.Arrays.fill(flashAt, Long.MIN_VALUE / 2);
        int widest = 0;
        for (Entry e : entries) widest = Math.max(widest, font.width(e.label()));
        wanted = widest + 12;
    }

    /** Right edge limit: the inventory panel, or the recipe book when it is open and reaches further left. */
    private int anchor() {
        int left = ((AbstractContainerScreenAccessor) screen).quickcommands$leftPos();
        var book = ((AbstractRecipeBookScreenAccessor) screen).quickcommands$recipeBook();
        if (book.isVisible()) left = Math.min(left, ((RecipeBookComponentAccessor) book).quickcommands$xOrigin() - BOOK_TABS_W);
        return left;
    }

    private void relayout() {
        int a = anchor();
        if (a == lastAnchor) return;
        lastAnchor = a;
        int top = ((AbstractContainerScreenAccessor) screen).quickcommands$topPos();
        // Narrow the buttons (labels get truncated) before giving up on a screen with little room left of the panel.
        int room = a - 2 - MIN_LEFT;
        int w = Math.clamp(wanted, MIN_W, Math.max(MIN_W, Math.min(MAX_W, room)));
        rects = ColumnLayout.place(entries.size(), a, top, screenH, w, BUTTON_H, GAP, MIN_LEFT);
    }

    private int indexAt(double x, double y) {
        for (int i = 0; i < rects.size(); i++) if (rects.get(i).contains(x, y)) return i;
        return -1;
    }

    /** Column of the inventory screen that is open now, or null. Called from the screen mixins. */
    public static InventoryColumn of(Object screen) {
        return current != null && current.screen == screen ? current : null;
    }

    /** Called from the render mixin after the screen has drawn. */
    public void render(GuiGraphicsExtractor g, int mx, int my) {
        relayout();
        draw(g, mx, my);
        if (dialog != null) dialog.extractRenderState(g, mx, my);
    }

    /** True when the click belongs to the column or the dialog and must not reach the screen. */
    public boolean mouseClicked(MouseButtonEvent event) {
        boolean r = handleClicked(event);
        ClickLog.handler("column.mouseClicked", event.button(), event.x(), event.y(), r);
        return r;
    }

    private boolean handleClicked(MouseButtonEvent event) {
        swallowRelease = false;
        if (dialog != null) {
            swallowRelease = dialog.mouseClicked(event);
            return swallowRelease;
        }
        int i = indexAt(event.x(), event.y());
        if (i < 0) return false;
        // The matching release must not reach the container: with a held item it would drop it outside the panel.
        swallowRelease = true;
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            AbstractWidget.playButtonClickSound(mc.getSoundManager());
            activate(i);
        }
        return true;
    }

    public boolean mouseReleased(MouseButtonEvent event) {
        boolean swallow = swallowRelease;
        swallowRelease = false;
        boolean r = swallow || dialog != null;
        ClickLog.handler("column.mouseReleased", event.button(), event.x(), event.y(), r);
        return r;
    }

    /** Drag and scroll are swallowed while the dialog is open. */
    public boolean modal() {
        return dialog != null;
    }

    public boolean keyPressed(KeyEvent event) {
        if (dialog == null) return false;
        dialog.keyPressed(event);
        return true;
    }

    public boolean charTyped(CharacterEvent event) {
        if (dialog == null) return false;
        dialog.charTyped(event);
        return true;
    }

    private void activate(int i) {
        Entry e = entries.get(i);
        if (e.gear()) {
            mc.gui.setScreen(new SettingsScreen(screen));
            return;
        }
        if (Placeholders.names(e.command()).isEmpty()) {
            flashAt[i] = Util.getMillis();
            Sender.send(e.command());
            return;
        }
        flashAt[i] = Util.getMillis();
        dialog = new PlaceholderDialog(font, e.command(), screenW, screenH, filled -> {
            dialog = null;
            Sender.send(filled);
        }, () -> dialog = null);
    }

    private void draw(GuiGraphicsExtractor g, int mx, int my) {
        long now = Util.getMillis();
        Entry hovered = null;
        int hx = 0;
        int hy = 0;
        for (int i = 0; i < rects.size(); i++) {
            Rect r = rects.get(i);
            Entry e = entries.get(i);
            boolean over = dialog == null && r.contains(mx, my);
            g.fill(r.x(), r.y(), r.right(), r.bottom(), over ? Theme.BUTTON_HOVER : Theme.BUTTON);
            g.outline(r.x(), r.y(), r.w(), r.h(), over ? Theme.ACCENT : Theme.UNDERLINE);
            float f = 1f - (now - flashAt[i]) / (float) FLASH_MS;
            if (f > 0f) {
                g.fill(r.x(), r.y(), r.right(), r.bottom(), Theme.fade(Theme.ACCENT, 0.55f * f));
                g.outline(r.x(), r.y(), r.w(), r.h(), Theme.fade(Theme.ACCENT, f));
            }
            String text = fit(e.label(), r.w() - 8);
            g.text(font, text, r.x() + (r.w() - font.width(text)) / 2, r.y() + (r.h() - font.lineHeight) / 2 + 1,
                e.gear() ? Theme.TEXT_DIM : Theme.TEXT);
            if (over) {
                hovered = e;
                hx = mx;
                hy = my;
            }
        }
        if (hovered != null) {
            String tip = hovered.gear() ? "Edit buttons" : "/" + CommandFilter.normalize(hovered.command());
            g.setTooltipForNextFrame(font, Component.literal(tip), hx, hy);
        }
    }

    private String fit(String label, int maxW) {
        if (font.width(label) <= maxW) return label;
        return font.plainSubstrByWidth(label, maxW - font.width("…")).stripTrailing() + "…";
    }
}
