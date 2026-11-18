package dev.paraf0x.quickcommands.core;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Turns a sent command into a count key, dropping auth commands and masking chat text. */
public final class CommandFilter {
    private static final Set<String> AUTH = Set.of("login", "l", "register", "reg", "changepassword", "changepw", "2fa",
            "log", "cp", "changepass", "unregister", "unreg", "logar", "registrar");
    private static final Set<String> MSG = Set.of("msg", "tell", "w", "whisper", "m", "t", "pm",
            "emsg", "etell", "ewhisper", "epm", "teammsg", "tm");
    private static final Set<String> REPLY = Set.of("r", "reply", "er", "ereply");

    private CommandFilter() {}

    public static String normalize(String s) {
        String t = s.strip();
        while (t.startsWith("/")) t = t.substring(1);
        return t.strip().replaceAll("\\s+", " ");
    }

    public static Optional<String> key(String sent) {
        String n = normalize(sent);
        if (n.isEmpty()) return Optional.empty();
        String[] w = n.split(" ");
        String root = w[0].toLowerCase(Locale.ROOT);
        int colon = root.lastIndexOf(':');
        if (colon >= 0) root = root.substring(colon + 1);
        if (AUTH.contains(root)) return Optional.empty();
        if (MSG.contains(root)) {
            return Optional.of(w.length > 2 ? w[0] + " " + w[1] + " {text}" : n);
        }
        if (REPLY.contains(root)) {
            return Optional.of(w.length > 1 ? w[0] + " {text}" : n);
        }
        if (root.equals("mail") && w.length > 2) {
            // Keep through the recipient (and expiry for the temp variants); the text after it is masked.
            int keep = switch (w[1].toLowerCase(Locale.ROOT)) {
                case "send" -> 3;
                case "sendtemp" -> 4;
                case "sendall" -> 2;
                case "sendtempall" -> 3;
                default -> -1;
            };
            if (keep > 0 && w.length > keep) {
                return Optional.of(String.join(" ", java.util.Arrays.copyOf(w, keep)) + " {text}");
            }
        }
        return Optional.of(n);
    }
}
