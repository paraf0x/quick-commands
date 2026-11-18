package dev.paraf0x.quickcommands.core;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Placeholder tokens like {name} inside commands. Other braces are literal text. */
public final class Placeholders {
    private static final Pattern TOKEN = Pattern.compile("\\{([A-Za-z0-9_]+)\\}");

    private Placeholders() {}

    public static List<String> names(String command) {
        var out = new ArrayList<String>();
        Matcher m = TOKEN.matcher(command);
        while (m.find()) if (!out.contains(m.group(1))) out.add(m.group(1));
        return out;
    }

    public static String fill(String command, Map<String, String> values) {
        Matcher m = TOKEN.matcher(command);
        var sb = new StringBuilder();
        while (m.find()) {
            String v = values.get(m.group(1));
            if (v == null) throw new IllegalArgumentException("Missing value for {" + m.group(1) + "}");
            m.appendReplacement(sb, Matcher.quoteReplacement(v));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static String canonical(String command) {
        var index = new LinkedHashMap<String, Integer>();
        Matcher m = TOKEN.matcher(CommandFilter.normalize(command));
        var sb = new StringBuilder();
        while (m.find()) {
            int n = index.computeIfAbsent(m.group(1), k -> index.size() + 1);
            m.appendReplacement(sb, Matcher.quoteReplacement("{" + n + "}"));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    public static String proposeLabel(String command) {
        var kept = new ArrayList<String>();
        for (String w : CommandFilter.normalize(command).split(" ")) {
            if (!w.isEmpty() && !TOKEN.matcher(w).matches()) kept.add(w);
        }
        String s = String.join(" ", kept);
        if (s.isEmpty()) return s;
        return s.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + s.substring(1);
    }
}
