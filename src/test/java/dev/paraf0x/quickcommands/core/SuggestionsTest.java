package dev.paraf0x.quickcommands.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import dev.paraf0x.quickcommands.core.Suggestions.Group;
import dev.paraf0x.quickcommands.core.Suggestions.Line;

class SuggestionsTest {
    private static Map<String, Integer> m(Object... kv) {
        var out = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < kv.length; i += 2) out.put((String) kv[i], (Integer) kv[i + 1]);
        return out;
    }

    @Test void threeValuesBecomePlaceholder() {
        var g = Suggestions.compute(m("tpa Steve", 17, "tpa Bob", 5, "tpa Al", 1), List.of(), 15);
        assertEquals(List.of(new Group("tpa {1}", false, 23,
            List.of(new Line("tpa Steve", 17), new Line("tpa Bob", 5), new Line("tpa Al", 1)))), g);
    }

    @Test void twoValuesStayLiteral() {
        var g = Suggestions.compute(m("tpa Steve", 17, "tpa Bob", 5), List.of(), 15);
        assertEquals(List.of("tpa Steve", "tpa Bob"), g.stream().map(Group::template).toList());
        assertEquals(17, g.get(0).count());
    }

    @Test void mixedBucket() {
        var g = Suggestions.compute(m("warp shop a", 1, "warp shop b", 1, "warp shop c", 1, "warp home a", 1), List.of(), 15);
        assertEquals(List.of("warp shop {1}", "warp home a"), g.stream().map(Group::template).toList());
        assertEquals(3, g.get(0).count());
        assertEquals(1, g.get(1).count());
    }

    @Test void shortcutHidesTemplateKeepsLines() {
        var g = Suggestions.compute(m("tpa Steve", 17, "tpa Bob", 5, "tpa Al", 1),
            List.of(new Shortcut("Tpa", "/tpa {name}")), 15);
        assertEquals(1, g.size());
        assertEquals("tpa {1}", g.get(0).template());
        assertTrue(g.get(0).templateHidden());
        assertEquals(3, g.get(0).lines().size());
    }

    @Test void shortcutHidesMatchingLineAndEmptyGroup() {
        var g = Suggestions.compute(m("home", 4, "spawn", 2), List.of(new Shortcut("Home", "/home")), 15);
        assertEquals(List.of("spawn"), g.stream().map(Group::template).toList());
    }

    @Test void placeholderTokenInKeyIsFixed() {
        var g = Suggestions.compute(m("msg Steve {text}", 3, "msg Bob {text}", 2, "msg Al {text}", 1), List.of(), 15);
        assertEquals(List.of("msg {1} {text}"), g.stream().map(Group::template).toList());
    }

    @Test void limitRespected() {
        var in = new LinkedHashMap<String, Integer>();
        for (int i = 0; i < 20; i++) in.put("cmd" + i, 1);
        assertEquals(15, Suggestions.compute(in, List.of(), 15).size());
        assertEquals(3, Suggestions.compute(in, List.of(), 3).size());
    }

    @Test void blankKeyAndNegativeLimitDoNotThrow() {
        assertEquals(1, Suggestions.compute(m("  ", 3, "home", 4), List.of(), 15).size());
        assertEquals(0, Suggestions.compute(m("home", 4), List.of(), -1).size());
    }
}
