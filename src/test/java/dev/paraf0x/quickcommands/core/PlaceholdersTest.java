package dev.paraf0x.quickcommands.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlaceholdersTest {
    @Test void namesDistinctInOrder() {
        assertEquals(List.of("name", "x"), Placeholders.names("tpa {name} {x} {name}"));
        assertEquals(List.of("ok"), Placeholders.names("a {x y} {ok}"));
        assertEquals(List.of(), Placeholders.names("warp shop"));
    }

    @Test void fillSinglePass() {
        assertEquals("say {b} x", Placeholders.fill("say {a}", Map.of("a", "{b} x")));
        assertEquals("tpa Steve Steve", Placeholders.fill("tpa {n} {n}", Map.of("n", "Steve")));
        assertEquals("a {x y}", Placeholders.fill("a {x y}", Map.of()));
    }

    @Test void fillMissingThrows() {
        assertThrows(IllegalArgumentException.class, () -> Placeholders.fill("say {a}", Map.of()));
    }

    @Test void canonicalRenames() {
        assertEquals("tpa {1} {1}", Placeholders.canonical("/tpa {name} {name}"));
        assertEquals("a {1} {2}", Placeholders.canonical("a  {x} {y}"));
    }

    @Test void proposeLabel() {
        assertEquals("Warp shop", Placeholders.proposeLabel("warp shop"));
        assertEquals("Tpa", Placeholders.proposeLabel("tpa {1}"));
        assertEquals("Msg Steve", Placeholders.proposeLabel("msg Steve {text}"));
        assertEquals("", Placeholders.proposeLabel("{a}"));
    }
}
