package dev.paraf0x.quickcommands.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.paraf0x.quickcommands.client.ClickLog;
import dev.paraf0x.quickcommands.client.ConfigHolder;
import dev.paraf0x.quickcommands.core.CommandFilter;
import dev.paraf0x.quickcommands.core.Placeholders;
import dev.paraf0x.quickcommands.core.Shortcut;
import dev.paraf0x.quickcommands.core.Suggestions;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Edits the button list (left) and offers the most used commands (right). Wide screens show both columns, narrow ones
 * switch between them with two tabs. Rows scroll whole rows at a time. The EditBoxes are not screen children: this
 * screen owns focus and routes keys and clicks itself, as the Sign Helper dialog does. Saves when the screen is removed
 * (Done, Esc, disconnect).
 */
public final class SettingsScreen extends Screen {
    private static final int M = 8;
    private static final int TITLE_H = 22;
    private static final int FOOT_H = 28;
    private static final int HEAD_H = 14;
    private static final int HINT_H = 12;
    private static final int ROW_H = 20;
    private static final int BOX_H = 14;
    private static final int BTN = 14;
    private static final int GAP = 2;
    private static final int ITEM_H = 16;
    private static final int WIDE_MIN = 380;
    private static final int TAB_H = 18;
    private static final int SUGGESTIONS = 15;

    private static final class Row {
        final EditBox label;
        final EditBox command;
        long addedAt;

        Row(EditBox label, EditBox command) {
            this.label = label;
            this.command = command;
        }
    }

    /** One line in the right column. A header carries a template and adds it as a shortcut; a line is one counted command. */
    private record Item(String command, int count, boolean header, boolean nested) {}

    private final Screen parent;
    private final List<Row> rows = new ArrayList<>();
    private List<Item> items = new ArrayList<>();
    private EditBox focused;
    private boolean narrow;
    private boolean initialized;
    private boolean showOften;
    private int firstRow;
    private int firstItem;

    private Rect panel = new Rect(0, 0, 0, 0);
    private Rect leftList = new Rect(0, 0, 0, 0);
    private Rect rightList = new Rect(0, 0, 0, 0);
    private Rect tabButtons = new Rect(0, 0, 0, 0);
    private Rect newButton = new Rect(0, 0, 0, 0);
    private Rect doneButton = new Rect(0, 0, 0, 0);
    private int leftX;
    private int leftW;
    private int rightX;
    private int rightW;
    private int headY;

    public SettingsScreen(Screen parent) {
        super(Component.literal("Quick Commands"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClickLog.opened("SettingsScreen", width, height, minecraft.getWindow().getGuiScale());
        if (rows.isEmpty() && !initialized) {
            for (Shortcut s : ConfigHolder.get().shortcuts()) addRow(s.label(), s.command());
            initialized = true;
        }
        rebuildItems();
        layout();
    }

    private Row addRow(String label, String command) {
        EditBox l = box("Label", 32);
        l.setValue(label);
        EditBox c = box("command {name}", 256);
        c.setValue(command);
        c.setResponder(v -> rebuildItems());
        l.moveCursorToStart(false);
        c.moveCursorToStart(false);
        Row r = new Row(l, c);
        rows.add(r);
        return r;
    }

    private EditBox box(String hint, int max) {
        EditBox b = new EditBox(font, 0, 0, 40, BOX_H, Component.literal(hint));
        b.setBordered(false);
        b.setMaxLength(max);
        b.setHint(Component.literal(hint).withStyle(s -> s.withColor(Theme.TEXT_DIM & 0xFFFFFF)));
        return b;
    }

    /** Suggestions skip commands that already have a button, so they are computed against the rows as they stand. */
    private void rebuildItems() {
        var out = new ArrayList<Item>();
        for (var g : Suggestions.compute(ConfigHolder.get().usage().counts(), currentShortcuts(), SUGGESTIONS)) {
            // A group whose only line is its template (no placeholder) shows as one clickable row.
            boolean single = g.lines().size() == 1 && g.lines().get(0).command().equals(g.template());
            if (single) {
                out.add(new Item(g.template(), g.count(), true, false));
                continue;
            }
            if (!g.templateHidden()) out.add(new Item(g.template(), g.count(), true, false));
            for (var l : g.lines()) out.add(new Item(l.command(), l.count(), false, !g.templateHidden()));
        }
        items = out;
    }

    private List<Shortcut> currentShortcuts() {
        var out = new ArrayList<Shortcut>();
        for (Row r : rows) {
            String cmd = CommandFilter.normalize(r.command.getValue());
            if (!cmd.isEmpty()) out.add(new Shortcut(r.label.getValue(), cmd));
        }
        return out;
    }

    // ---- gametest hooks ----

    /** Box rectangle of a visible row in GUI coordinates; column 0 is the label, 1 the command. */
    public Rect debugBox(int row, int column) {
        Row r = rows.get(row);
        EditBox b = column == 0 ? r.label : r.command;
        return new Rect(b.getX(), b.getY(), b.getWidth(), b.getHeight());
    }

    public Rect debugNewButton() { return newButton; }

    public Rect debugDoneButton() { return doneButton; }

    // ---- layout ----

    private void layout() {
        narrow = width < WIDE_MIN;
        int pw = Math.min(width - 2 * M, 480);
        int px = (width - pw) / 2;
        panel = new Rect(px, M, pw, Math.max(60, height - 2 * M));
        int inner = 8;
        int top = panel.y() + TITLE_H;
        int bottom = panel.bottom() - FOOT_H;
        int colsX = panel.x() + inner;
        int colsW = panel.w() - 2 * inner;
        if (narrow) {
            tabButtons = new Rect(colsX, top, colsW, TAB_H);
            top += TAB_H + 4;
            leftX = rightX = colsX;
            leftW = rightW = colsW;
        } else {
            int gap = 14;
            leftW = (colsW - gap) / 2;
            rightW = colsW - gap - leftW;
            leftX = colsX;
            rightX = colsX + leftW + gap;
            tabButtons = new Rect(0, 0, 0, 0);
        }
        headY = top;
        int leftTop = top + HEAD_H + HINT_H;
        int rightTop = top + HEAD_H;
        leftList = new Rect(leftX, leftTop, leftW, Math.max(ROW_H, bottom - leftTop));
        rightList = new Rect(rightX, rightTop, rightW, Math.max(ITEM_H, bottom - rightTop));
        newButton = new Rect(panel.x() + inner, panel.bottom() - FOOT_H + 4, 64, 20);
        doneButton = new Rect(panel.right() - inner - 80, panel.bottom() - FOOT_H + 4, 80, 20);
        clampScroll();
        placeRows();
    }

    private boolean leftVisible() { return !narrow || !showOften; }

    private boolean rightVisible() { return !narrow || showOften; }

    private int leftRows() { return Math.max(1, leftList.h() / ROW_H); }

    private int rightRows() { return Math.max(1, rightList.h() / ITEM_H); }

    private void clampScroll() {
        firstRow = Math.clamp(firstRow, 0, Math.max(0, rows.size() - leftRows()));
        firstItem = Math.clamp(firstItem, 0, Math.max(0, items.size() - rightRows()));
    }

    private boolean rowShown(int i) { return i >= firstRow && i < firstRow + leftRows(); }

    private void placeRows() {
        int actions = 3 * (BTN + GAP);
        int fieldsW = leftW - actions;
        int labelW = Math.clamp(fieldsW * 3 / 10, 36, 90);
        int cmdW = Math.max(30, fieldsW - labelW - 8);
        for (int i = 0; i < rows.size(); i++) {
            Row r = rows.get(i);
            int y = leftList.y() + (i - firstRow) * ROW_H + (ROW_H - BOX_H) / 2 - 1;
            r.label.setX(leftX + 2);
            r.label.setY(y);
            r.label.setWidth(labelW - 4);
            r.command.setX(leftX + labelW + 6);
            r.command.setY(y);
            r.command.setWidth(cmdW - 4);
        }
    }

    private void scrollRowsTo(int row) {
        firstRow = Math.clamp(row, 0, Math.max(0, rows.size() - leftRows()));
        placeRows();
    }

    private void reveal(int rowIdx) {
        if (rowIdx < firstRow) scrollRowsTo(rowIdx);
        else if (rowIdx >= firstRow + leftRows()) scrollRowsTo(rowIdx - leftRows() + 1);
    }

    private Rect actionRect(int visibleIdx, int which) {
        int y = leftList.y() + visibleIdx * ROW_H + (ROW_H - BTN) / 2;
        int x = leftList.right() - 3 * (BTN + GAP) + which * (BTN + GAP) + GAP;
        return new Rect(x, y, BTN, BTN);
    }

    private Rect itemRect(int visibleIdx) {
        return new Rect(rightList.x(), rightList.y() + visibleIdx * ITEM_H, rightList.w() - 4, ITEM_H);
    }

    // ---- actions ----

    private void click() {
        AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
    }

    private void addFromSuggestion(String command) {
        String cmd = CommandFilter.normalize(command);
        Row r = addRow(Placeholders.proposeLabel(cmd), cmd);
        r.addedAt = System.currentTimeMillis();
        rebuildItems();
        clampScroll();
        if (narrow) showOften = false;
        layout();
        scrollRowsTo(rows.size());
        focus(r.label);
        r.label.moveCursorToEnd(false);
        r.label.setHighlightPos(0);
    }

    private void addEmpty() {
        Row r = addRow("", "");
        r.addedAt = System.currentTimeMillis();
        scrollRowsTo(rows.size());
        focus(r.label);
    }

    private void remove(int i) {
        Row r = rows.remove(i);
        if (focused == r.label || focused == r.command) focused = null;
        rebuildItems();
        clampScroll();
        scrollRowsTo(firstRow);
    }

    private void move(int i, int delta) {
        int j = i + delta;
        if (j < 0 || j >= rows.size()) return;
        Row r = rows.remove(i);
        rows.add(j, r);
        placeRows();
        reveal(j);
    }

    private void focus(EditBox b) {
        if (focused != null && focused != b) focused.setFocused(false);
        focused = b;
        if (b != null) {
            b.setFocused(true);
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).label == b || rows.get(i).command == b) reveal(i);
            }
        }
    }

    private List<EditBox> order() {
        var o = new ArrayList<EditBox>();
        for (Row r : rows) {
            o.add(r.label);
            o.add(r.command);
        }
        return o;
    }

    private void advance(int dir) {
        List<EditBox> o = order();
        if (o.isEmpty()) return;
        int i = o.indexOf(focused);
        focus(o.get(Math.floorMod(i + dir, o.size())));
    }

    private void saveConfig() {
        var out = new ArrayList<Shortcut>();
        for (Row r : rows) {
            String cmd = CommandFilter.normalize(r.command.getValue());
            if (cmd.isEmpty()) continue;
            String label = r.label.getValue().strip();
            if (label.isEmpty()) label = Placeholders.proposeLabel(cmd);
            if (label.isEmpty()) label = cmd;
            out.add(new Shortcut(label, cmd));
        }
        ConfigHolder.setShortcuts(out);
        ConfigHolder.save();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        saveConfig();
    }

    // ---- input ----

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            onClose();
            return true;
        }
        if (focused != null && leftVisible()) {
            if (key == InputConstants.KEY_TAB) {
                advance(event.hasShiftDown() ? -1 : 1);
                return true;
            }
            if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
                advance(1);
                return true;
            }
            if (focused.keyPressed(event)) return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event) {
        if (focused != null && leftVisible() && focused.charTyped(event)) return true;
        return super.charTyped(event);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean r = handleClicked(event, doubleClick);
        ClickLog.handler("mouseClicked", event.button(), event.x(), event.y(), r);
        return r;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        boolean r = super.mouseReleased(event);
        ClickLog.handler("mouseReleased", event.button(), event.x(), event.y(), r);
        return r;
    }

    private boolean handleClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x();
        double my = event.y();
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, doubleClick);
        if (doneButton.contains(mx, my)) {
            click();
            onClose();
            return true;
        }
        if (narrow && tabButtons.contains(mx, my)) {
            boolean often = mx >= tabButtons.x() + tabButtons.w() / 2.0;
            if (often != showOften) {
                showOften = often;
                click();
                focus(null);
            }
            return true;
        }
        if (leftVisible()) {
            if (newButton.contains(mx, my)) {
                click();
                addEmpty();
                return true;
            }
            int end = Math.min(rows.size(), firstRow + leftRows());
            for (int i = firstRow; i < end; i++) {
                int v = i - firstRow;
                if (actionRect(v, 0).contains(mx, my)) { click(); move(i, -1); return true; }
                if (actionRect(v, 1).contains(mx, my)) { click(); move(i, 1); return true; }
                if (actionRect(v, 2).contains(mx, my)) { click(); remove(i); return true; }
                Row r = rows.get(i);
                for (EditBox b : List.of(r.label, r.command)) {
                    if (mx >= b.getX() - 2 && mx < b.getX() + b.getWidth() + 2 && my >= leftList.y() + v * ROW_H && my < leftList.y() + (v + 1) * ROW_H) {
                        focus(b);
                        b.mouseClicked(event, doubleClick);
                        return true;
                    }
                }
            }
        }
        if (rightVisible()) {
            int end = Math.min(items.size(), firstItem + rightRows());
            for (int i = firstItem; i < end; i++) {
                if (itemRect(i - firstItem).contains(mx, my)) {
                    click();
                    addFromSuggestion(items.get(i).command());
                    return true;
                }
            }
        }
        if (focused != null) {
            focused.setFocused(false);
            focused = null;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        boolean r = (focused != null && leftVisible() && focused.mouseDragged(event, dx, dy)) || super.mouseDragged(event, dx, dy);
        ClickLog.handler("mouseDragged", event.button(), event.x(), event.y(), r);
        return r;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (sy == 0) return super.mouseScrolled(mx, my, sx, sy);
        int step = -(int) Math.signum(sy);
        if (leftVisible() && leftList.contains(mx, my)) {
            scrollRowsTo(firstRow + step);
            return true;
        }
        if (rightVisible() && rightList.contains(mx, my)) {
            firstItem = Math.clamp(firstItem + 2 * step, 0, Math.max(0, items.size() - rightRows()));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    // ---- render ----

    private void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(font, s, x, y, color);
    }

    private void button(GuiGraphicsExtractor g, Rect r, String label, boolean hover, int color) {
        g.fill(r.x(), r.y(), r.right(), r.bottom(), hover ? Theme.BUTTON_HOVER : Theme.BUTTON);
        g.outline(r.x(), r.y(), r.w(), r.h(), color);
        text(g, label, r.x() + (r.w() - font.width(label)) / 2, r.y() + (r.h() - font.lineHeight) / 2 + 1, color);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        super.extractRenderState(g, mx, my, partial);
        g.fill(panel.x(), panel.y(), panel.right(), panel.bottom(), Theme.POPUP);
        g.outline(panel.x(), panel.y(), panel.w(), panel.h(), Theme.UNDERLINE);
        text(g, "Quick Commands", panel.x() + 8, panel.y() + 7, Theme.TEXT);
        String how = "Type /shortcuts in chat to open this";
        if (!narrow || font.width(how) < panel.w() - 120) {
            text(g, how, panel.right() - 8 - font.width(how), panel.y() + 7, Theme.TEXT_DIM);
        }

        if (narrow) {
            int half = tabButtons.w() / 2;
            tab(g, new Rect(tabButtons.x(), tabButtons.y(), half, TAB_H), "Buttons", !showOften, mx, my);
            tab(g, new Rect(tabButtons.x() + half, tabButtons.y(), tabButtons.w() - half, TAB_H), "Often used", showOften, mx, my);
        }
        if (leftVisible()) renderLeft(g, mx, my, partial);
        if (rightVisible()) renderRight(g, mx, my);

        if (leftVisible()) button(g, newButton, "+ New", newButton.contains(mx, my), Theme.ACCENT);
        button(g, doneButton, "Done", doneButton.contains(mx, my), Theme.TEXT_DIM);
    }

    private void tab(GuiGraphicsExtractor g, Rect r, String label, boolean active, int mx, int my) {
        if (r.contains(mx, my) && !active) g.fill(r.x(), r.y(), r.right(), r.bottom(), Theme.BUTTON_HOVER);
        text(g, label, r.x() + (r.w() - font.width(label)) / 2, r.y() + 5, active ? Theme.TEXT : Theme.TEXT_DIM);
        g.fill(r.x(), r.bottom() - 1, r.right(), r.bottom(), active ? Theme.ACCENT : Theme.UNDERLINE);
    }

    private void renderLeft(GuiGraphicsExtractor g, int mx, int my, float partial) {
        if (!narrow) text(g, "Buttons", leftX, headY + 2, Theme.TEXT);
        String hint = "Use {name} for a value you fill in on click.";
        text(g, font.plainSubstrByWidth(hint, leftW), leftX, headY + HEAD_H, Theme.TEXT_DIM);
        if (rows.isEmpty()) {
            text(g, "No buttons yet.", leftX, leftList.y() + 4, Theme.TEXT_DIM);
            text(g, font.plainSubstrByWidth("Add one with + New or pick a command.", leftW), leftX, leftList.y() + 16, Theme.TEXT_DIM);
            return;
        }
        long now = System.currentTimeMillis();
        int end = Math.min(rows.size(), firstRow + leftRows());
        for (int i = firstRow; i < end; i++) {
            Row r = rows.get(i);
            int v = i - firstRow;
            int ry = leftList.y() + v * ROW_H;
            float flash = 1f - (now - r.addedAt) / (float) Theme.FLASH_MS;
            if (r.addedAt > 0 && flash > 0) g.fill(leftX, ry, leftList.right(), ry + ROW_H - 1, Theme.fade(0x40F5B83D, flash));
            for (EditBox b : List.of(r.label, r.command)) {
                b.extractWidgetRenderState(g, mx, my, partial);
                int uy = b.getY() + b.getHeight() + 1;
                g.fill(b.getX() - 2, uy, b.getX() + b.getWidth() + 2, uy + 1, b.isFocused() ? Theme.ACCENT : Theme.UNDERLINE);
            }
            actionButton(g, actionRect(v, 0), "↑", i > 0, mx, my, false);
            actionButton(g, actionRect(v, 1), "↓", i < rows.size() - 1, mx, my, false);
            actionButton(g, actionRect(v, 2), "×", true, mx, my, true);
        }
        scrollbar(g, leftList, firstRow, rows.size(), leftRows());
    }

    private void actionButton(GuiGraphicsExtractor g, Rect r, String glyph, boolean enabled, int mx, int my, boolean danger) {
        boolean over = enabled && r.contains(mx, my);
        if (over) g.fill(r.x(), r.y(), r.right(), r.bottom(), Theme.BUTTON_HOVER);
        int color = !enabled ? Theme.fade(Theme.TEXT_DIM, 0.35f) : over && danger ? 0xFF000000 | Theme.ERROR_RGB : over ? Theme.ACCENT : Theme.TEXT_DIM;
        text(g, glyph, r.x() + (r.w() - font.width(glyph)) / 2, r.y() + (r.h() - font.lineHeight) / 2 + 1, color);
    }

    private void renderRight(GuiGraphicsExtractor g, int mx, int my) {
        if (!narrow) text(g, "Often used", rightX, headY + 2, Theme.TEXT);
        if (items.isEmpty()) {
            String empty = ConfigHolder.get().usage().counts().isEmpty() ? "Commands you send show up here." : "Nothing new to suggest.";
            text(g, font.plainSubstrByWidth(empty, rightW), rightX, rightList.y() + 4, Theme.TEXT_DIM);
            return;
        }
        int end = Math.min(items.size(), firstItem + rightRows());
        for (int i = firstItem; i < end; i++) {
            Item it = items.get(i);
            Rect r = itemRect(i - firstItem);
            boolean over = r.contains(mx, my);
            if (over) g.fill(r.x(), r.y(), r.right(), r.bottom(), Theme.BUTTON_HOVER);
            int ty = r.y() + (ITEM_H - font.lineHeight) / 2 + 1;
            String count = "×" + it.count();
            int cw = font.width(count);
            int indent = it.nested() ? 10 : 2;
            int avail = r.w() - indent - cw - 18;
            text(g, font.plainSubstrByWidth(it.command(), avail), r.x() + indent, ty, it.header() ? Theme.TEXT : Theme.TEXT_DIM);
            text(g, count, r.right() - cw - 16, ty, Theme.TEXT_DIM);
            if (over) text(g, "+", r.right() - 10, ty, Theme.ACCENT);
        }
        scrollbar(g, rightList, firstItem, items.size(), rightRows());
    }

    private void scrollbar(GuiGraphicsExtractor g, Rect area, int first, int total, int visible) {
        if (total <= visible) return;
        int barH = Math.max(12, area.h() * visible / total);
        int barY = area.y() + Math.round((area.h() - barH) * (first / (float) (total - visible)));
        g.fill(area.right() - 2, barY, area.right(), barY + barH, 0x60FFFFFF);
    }
}
