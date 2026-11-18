package dev.paraf0x.quickcommands.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** Command counts, at most {@link #CAP} distinct keys. Overflow drops the least used key; ties drop the oldest. */
public final class Usage {
    public static final int CAP = 500;

    private final LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();

    public void record(String key) {
        if (!counts.containsKey(key) && counts.size() >= CAP) dropLeastUsed();
        counts.merge(key, 1, Integer::sum);
    }

    public Map<String, Integer> counts() {
        return Collections.unmodifiableMap(counts);
    }

    /** Loader hook: sets a count directly, same cap rule. */
    void put(String key, int count) {
        if (!counts.containsKey(key) && counts.size() >= CAP) dropLeastUsed();
        counts.put(key, count);
    }

    private void dropLeastUsed() {
        String victim = null;
        int min = Integer.MAX_VALUE;
        for (var e : counts.entrySet()) {
            if (e.getValue() < min) { min = e.getValue(); victim = e.getKey(); }
        }
        if (victim != null) counts.remove(victim);
    }
}
