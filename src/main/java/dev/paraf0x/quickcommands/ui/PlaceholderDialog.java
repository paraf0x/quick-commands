package dev.paraf0x.quickcommands.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.paraf0x.quickcommands.core.CommandFilter;
import dev.paraf0x.quickcommands.core.Placeholders;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

/**
 * Modal panel with one text field per placeholder of a command. It is not a screen child: the inventory screen routes
 * keys and clicks here while it is open, so nothing reaches the inventory behind it. Enter or Send hands the filled
 * command to {@code send} once every value is non-empty after trimming; Esc closes. Values go in literally, a value
 * like {@code {x}} is not expanded again.
 */
public final class PlaceholderDialog {
    private static final int W = 190;
    private static final int PAD = 8;
    private static final int HEADER_H = 16;
    private static final int ROW_H = 20;
    private static final int FIELD_H = 14;
    private static final int BUTTON_W = 56;
    private static final int BUTTON_H = 16;
    private static final long ERROR_MS = 600;

    private final Font font;
    private final String command;
    private final List<String> names;
    private final List<EditBox> boxes = new ArrayList<>();
    private final long[] errorAt;
    private final Consumer<String> send;
    private final Runnable close;
    private final int screenW;
    private final int screenH;
    private final Rect rect;
    private final Rect sendButton;
    private final int labelW;

    public PlaceholderDialog(Font font, String command, int screenW, int screenH, Consumer<String> send, Runnable close) {
        this.font = font;
        this.command = command;
        this.names = Placeholders.names(command);
        this.send = send;
        this.close = close;
        this.screenW = screenW;
        this.screenH = screenH;
        errorAt = new long[names.size()];
        java.util.Arrays.fill(errorAt, Long.MIN_VALUE / 2);
        int maxLabel = 0;
        for (String n : names) maxLabel = Math.max(maxLabel, font.width(n));
        labelW = Math.min(70, maxLabel + 8);
        int w = Math.min(W, screenW - 8);
        int h = PAD + HEADER_H + names.size() * ROW_H + 4 + BUTTON_H + PAD;
        int x = (screenW - w) / 2;
        int y = Math.clamp((screenH - h) / 2, 2, Math.max(2, screenH - h - 2));
        rect = new Rect(x, y, w, h);
        sendButton = new Rect(rect.right() - PAD - BUTTON_W, rect.bottom() - PAD - BUTTON_H, BUTTON_W, BUTTON_H);
        for (int i = 0; i < names.size(); i++) {
            EditBox box = new EditBox(font, x + PAD + labelW, y + PAD + HEADER_H + i * ROW_H + 1,
                w - 2 * PAD - labelW, FIELD_H, Component.literal(names.get(i)));
            box.setBordered(false);
            box.setMaxLength(64);
            boxes.add(box);
        }
        if (!boxes.isEmpty()) boxes.get(0).setFocused(true);
    }

    public Rect rect() { return rect; }
    public Rect sendButton() { return sendButton; }

    private int focusedIndex() {
        for (int i = 0; i < boxes.size(); i++) if (boxes.get(i).isFocused()) return i;
        return -1;
    }

    private void focus(int idx) {
        for (int i = 0; i < boxes.size(); i++) boxes.get(i).setFocused(i == idx);
    }

    private boolean complete() {
        for (EditBox b : boxes) if (b.getValue().trim().isEmpty()) return false;
        return true;
    }

    private void trySubmit() {
        Map<String, String> values = new LinkedHashMap<>();
        for (int i = 0; i < names.size(); i++) {
            String v = boxes.get(i).getValue().trim();
            if (v.isEmpty()) {
                errorAt[i] = Util.getMillis();
                focus(i);
                return;
            }
            values.put(names.get(i), v);
        }
        send.accept(Placeholders.fill(command, values));
    }

    /** Handles one key press; the caller cancels the key for the inventory either way. */
    public void keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == InputConstants.KEY_ESCAPE) {
            close.run();
        } else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER) {
            trySubmit();
        } else if (key == InputConstants.KEY_TAB && !boxes.isEmpty()) {
            focus(Math.floorMod(focusedIndex() + (event.hasShiftDown() ? -1 : 1), boxes.size()));
        } else {
            int f = focusedIndex();
            if (f >= 0) boxes.get(f).keyPressed(event);
        }
    }

    public void charTyped(CharacterEvent event) {
        int f = focusedIndex();
        if (f >= 0) boxes.get(f).charTyped(event);
    }

    /** Always true: a click inside is handled, one outside is swallowed. */
    public boolean mouseClicked(MouseButtonEvent event) {
        if (!rect.contains(event.x(), event.y())) return true;
        if (sendButton.contains(event.x(), event.y())) {
            AbstractWidget.playButtonClickSound(Minecraft.getInstance().getSoundManager());
            trySubmit();
            return true;
        }
        for (int i = 0; i < boxes.size(); i++) {
            EditBox b = boxes.get(i);
            if (event.x() >= b.getX() && event.x() < b.getX() + b.getWidth() && event.y() >= b.getY() - 3
                && event.y() < b.getY() + b.getHeight() + 3) {
                focus(i);
                b.mouseClicked(event, false);
                break;
            }
        }
        return true;
    }

    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my) {
        g.fill(0, 0, screenW, screenH, Theme.BACKDROP);
        g.fill(rect.x(), rect.y(), rect.right(), rect.bottom(), Theme.POPUP);
        g.outline(rect.x(), rect.y(), rect.w(), rect.h(), Theme.UNDERLINE);
        String head = "/" + CommandFilter.normalize(command);
        int maxW = rect.w() - 2 * PAD;
        if (font.width(head) > maxW) head = font.plainSubstrByWidth(head, maxW - font.width("…")) + "…";
        g.text(font, head, rect.x() + PAD, rect.y() + PAD, Theme.TEXT);
        long now = Util.getMillis();
        for (int i = 0; i < boxes.size(); i++) {
            EditBox b = boxes.get(i);
            g.text(font, font.plainSubstrByWidth(names.get(i), labelW - 4), rect.x() + PAD,
                b.getY() + (FIELD_H - font.lineHeight) / 2, Theme.TEXT_DIM);
            b.extractWidgetRenderState(g, mx, my, 0f);
            int uy = b.getY() + b.getHeight() + 1;
            float err = 1f - (now - errorAt[i]) / (float) ERROR_MS;
            int line = b.isFocused() ? Theme.ACCENT : Theme.UNDERLINE;
            g.fill(b.getX() - 2, uy, b.getX() + b.getWidth(), uy + 1, line);
            if (err > 0f) g.fill(b.getX() - 2, uy, b.getX() + b.getWidth(), uy + 1, Theme.fade(0xFF000000 | Theme.ERROR_RGB, err));
        }
        boolean ready = complete();
        boolean over = sendButton.contains(mx, my);
        g.fill(sendButton.x(), sendButton.y(), sendButton.right(), sendButton.bottom(), over ? Theme.BUTTON_HOVER : Theme.BUTTON);
        int tone = ready ? Theme.ACCENT : Theme.fade(Theme.ACCENT, 0.45f);
        g.outline(sendButton.x(), sendButton.y(), sendButton.w(), sendButton.h(), tone);
        g.text(font, "Send", sendButton.x() + (sendButton.w() - font.width("Send")) / 2,
            sendButton.y() + (sendButton.h() - font.lineHeight) / 2 + 1, tone);
    }
}
