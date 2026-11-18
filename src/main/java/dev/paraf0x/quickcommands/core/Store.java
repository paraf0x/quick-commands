package dev.paraf0x.quickcommands.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** JSON file: {"version":1,"shortcuts":[{"label","command"}],"counts":{"key":n}}. */
public final class Store {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Store() {}

    public static Config load(Path file) {
        if (!Files.exists(file)) return empty();
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            if (text.isBlank()) return empty();
            JsonObject root = JsonParser.parseString(text).getAsJsonObject();
            return new Config(shortcuts(root.get("shortcuts")), usage(root.get("counts")));
        } catch (RuntimeException | IOException ex) {
            moveAside(file);
            return empty();
        }
    }

    public static void write(Path file, Config c) {
        var root = new JsonObject();
        root.addProperty("version", 1);
        var rows = new JsonArray();
        for (Shortcut s : c.shortcuts()) {
            var row = new JsonObject();
            row.addProperty("label", s.label());
            row.addProperty("command", s.command());
            rows.add(row);
        }
        root.add("shortcuts", rows);
        var counts = new JsonObject();
        c.usage().counts().forEach(counts::addProperty);
        root.add("counts", counts);
        try {
            Path dir = file.toAbsolutePath().getParent();
            Files.createDirectories(dir);
            Path tmp = Files.createTempFile(dir, "quick-commands", ".tmp");
            try {
                Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
                try {
                    Files.move(tmp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (IOException atomicFailed) {
                    Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } catch (IOException | RuntimeException ex) {
                try {
                    Files.deleteIfExists(tmp);
                } catch (IOException suppressed) {
                    ex.addSuppressed(suppressed);
                }
                throw ex;
            }
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    private static Config empty() {
        return new Config(new ArrayList<>(), new Usage());
    }

    private static List<Shortcut> shortcuts(JsonElement el) {
        var out = new ArrayList<Shortcut>();
        if (el == null || !el.isJsonArray()) return out;
        for (JsonElement row : el.getAsJsonArray()) {
            try {
                JsonObject o = row.getAsJsonObject();
                String label = o.get("label").getAsString();
                String command = o.get("command").getAsString();
                if (label.isBlank() || command.isBlank()) continue;
                out.add(new Shortcut(label, command));
            } catch (RuntimeException badRow) {
                // Skip this row, keep the rest.
            }
        }
        return out;
    }

    private static Usage usage(JsonElement el) {
        var u = new Usage();
        if (el == null || !el.isJsonObject()) return u;
        for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
            try {
                String k = e.getKey();
                if (!CommandFilter.key(k).filter(k::equals).isPresent()) continue;
                BigDecimal n = e.getValue().getAsBigDecimal();
                if (n.signum() <= 0 || n.stripTrailingZeros().scale() > 0 || n.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) continue;
                u.put(e.getKey(), n.intValueExact());
            } catch (RuntimeException badRow) {
                // Skip this count.
            }
        }
        return u;
    }

    private static void moveAside(Path file) {
        try {
            Path target = file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis());
            for (int n = 1; Files.exists(target); n++) {
                target = file.resolveSibling(file.getFileName() + ".broken-" + System.currentTimeMillis() + "-" + n);
            }
            Files.move(file, target);
        } catch (IOException ignored) {
            // The next write replaces the broken file.
        }
    }
}
