package dev.paraf0x.quickcommands.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class StoreTest {
    @TempDir Path dir;

    @Test void roundTrip() {
        var u = new Usage();
        u.record("tpa Steve"); u.record("tpa Steve"); u.record("home");
        var c = new Config(List.of(new Shortcut("Home", "/home"), new Shortcut("Tpa", "/tpa {name}")), u);
        Path f = dir.resolve("sub/quick-commands.json");
        Store.write(f, c);
        Config r = Store.load(f);
        assertEquals(c.shortcuts(), r.shortcuts());
        assertEquals(Map.of("tpa Steve", 2, "home", 1), r.usage().counts());
    }

    @Test void missingFileIsEmpty() {
        Config r = Store.load(dir.resolve("none.json"));
        assertTrue(r.shortcuts().isEmpty());
        assertTrue(r.usage().counts().isEmpty());
    }

    @Test void garbageMovedAside() throws IOException {
        Path f = dir.resolve("quick-commands.json");
        Files.writeString(f, "not json {{{");
        Config r = Store.load(f);
        assertTrue(r.shortcuts().isEmpty());
        assertTrue(r.usage().counts().isEmpty());
        try (Stream<Path> s = Files.list(dir)) {
            assertTrue(s.anyMatch(p -> p.getFileName().toString().startsWith("quick-commands.json.broken-")));
        }
    }

    @Test void badRowsSkipped() throws IOException {
        Path f = dir.resolve("quick-commands.json");
        Files.writeString(f, """
            {"version":1,
             "shortcuts":[{"label":"A","command":"/a"},{"label":" ","command":"/b"},{"label":"C"},
                          {"label":"D","command":""},"junk",{"label":"E","command":"/e"}],
             "counts":{"ok":3,"neg":-1,"zero":0,"frac":1.5,"str":"x","ok2":1}}""");
        Config r = Store.load(f);
        assertEquals(List.of(new Shortcut("A", "/a"), new Shortcut("E", "/e")), r.shortcuts());
        assertEquals(Map.of("ok", 3, "ok2", 1), r.usage().counts());
    }

    @Test void staleKeysFilteredOnLoad() throws IOException {
        Path f = dir.resolve("quick-commands.json");
        Files.writeString(f, "{\"version\":1,\"counts\":{\"  \":3,\"msg Bob hi\":2,\"login x\":1,\"home\":4}}");
        Config r = Store.load(f);
        assertEquals(Map.of("home", 4), r.usage().counts());
        Suggestions.compute(r.usage().counts(), r.shortcuts(), 15);
    }
}
