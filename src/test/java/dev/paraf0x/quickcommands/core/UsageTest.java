package dev.paraf0x.quickcommands.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class UsageTest {
    @Test void countsKeepCaseAndInsertionOrder() {
        var u = new Usage();
        u.record("warp b"); u.record("Warp B"); u.record("warp b");
        assertEquals(List.of("warp b", "Warp B"), List.copyOf(u.counts().keySet()));
        assertEquals(2, u.counts().get("warp b"));
        assertThrows(UnsupportedOperationException.class, () -> u.counts().put("x", 1));
    }

    @Test void overflowDropsLeastUsed() {
        var v = new Usage();
        for (int i = 0; i < Usage.CAP; i++) { v.record("k" + i); if (i != 42) v.record("k" + i); }
        v.record("new");
        assertEquals(Usage.CAP, v.counts().size());
        assertFalse(v.counts().containsKey("k42"));
        assertTrue(v.counts().containsKey("new"));
    }

    @Test void overflowTieDropsOldest() {
        var u = new Usage();
        for (int i = 0; i < Usage.CAP; i++) u.record("k" + i);
        u.record("new");
        assertEquals(Usage.CAP, u.counts().size());
        assertFalse(u.counts().containsKey("k0"));
        assertTrue(u.counts().containsKey("k1"));
        assertTrue(u.counts().containsKey("new"));
    }
}
