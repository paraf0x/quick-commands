package dev.paraf0x.quickcommands.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Input diagnostics for Lunar Client: what reaches MouseHandler and our screens. Logs only, never changes behaviour. */
public final class ClickLog {
    private static final Logger LOG = LoggerFactory.getLogger("quick-commands");
    private static final int RAW_CAP = 40;
    private static final int HANDLER_CAP = 20;
    private static int raw;
    private static int handler;

    private ClickLog() {}

    public static void loaded(String version) {
        LOG.info("[quick-commands] {} loaded", version);
    }

    /** Resets the per-open caps and logs the open. */
    public static void opened(String screen, int w, int h, int guiScale) {
        raw = 0;
        handler = 0;
        LOG.info("[quick-commands] opened {} size={}x{} guiScale={}", screen, w, h, guiScale);
    }

    public static void raw(int button, int action, String screen) {
        if (raw++ >= RAW_CAP) return;
        LOG.info("[quick-commands] raw button={} action={} screen={}", button, action, screen);
    }

    public static void handler(String method, int button, double x, double y, Object result) {
        if (handler++ >= HANDLER_CAP) return;
        LOG.info("[quick-commands] screen {} button={} x={} y={} -> {}", method, button, x, y, result);
    }
}
