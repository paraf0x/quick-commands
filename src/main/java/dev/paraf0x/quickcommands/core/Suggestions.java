package dev.paraf0x.quickcommands.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Groups counted commands into templates for the "Often used" list. */
public final class Suggestions {
    private static final int VARIABLE_AT = 3;

    private Suggestions() {}

    /** A position is variable for a line when the lines that agree with it everywhere else show 3+ values there. */
    private static boolean[] variablePositions(String[] line, List<Map.Entry<String, Integer>> bucket) {
        int n = line.length;
        boolean[] variable = new boolean[n];
        for (int p = 0; p < n; p++) {
            Set<String> distinct = new HashSet<>();
            for (var e : bucket) {
                String[] w = e.getKey().split(" ");
                boolean same = true;
                for (int q = 0; q < n && same; q++) if (q != p && !w[q].equals(line[q])) same = false;
                if (same) distinct.add(w[p]);
            }
            variable[p] = distinct.size() >= VARIABLE_AT;
        }
        return variable;
    }

    public record Line(String command, int count) {}

    /** templateHidden is true when a shortcut already covers the template; the remaining lines still show. */
    public record Group(String template, boolean templateHidden, int count, List<Line> lines) {}

    public static List<Group> compute(Map<String, Integer> counts, List<Shortcut> shortcuts, int limit) {
        Set<String> owned = new HashSet<>();
        for (Shortcut s : shortcuts) owned.add(Placeholders.canonical(s.command()));

        // Bucket by root and word count.
        var buckets = new LinkedHashMap<String, List<Map.Entry<String, Integer>>>();
        for (var e : counts.entrySet()) {
            if (e.getKey().isBlank()) continue;
            String[] w = e.getKey().split(" ");
            buckets.computeIfAbsent(w[0] + "\u0000" + w.length, k -> new ArrayList<>()).add(e);
        }

        var groups = new ArrayList<Group>();
        for (var bucket : buckets.values()) {
            int n = bucket.get(0).getKey().split(" ").length;
            var byTemplate = new LinkedHashMap<String, List<Line>>();
            for (var e : bucket) {
                String[] w = e.getKey().split(" ");
                boolean[] variable = variablePositions(w, bucket);
                var t = new StringBuilder();
                int slot = 0;
                for (int p = 0; p < n; p++) {
                    if (p > 0) t.append(' ');
                    t.append(variable[p] ? "{" + (++slot) + "}" : w[p]);
                }
                byTemplate.computeIfAbsent(t.toString(), k -> new ArrayList<>()).add(new Line(e.getKey(), e.getValue()));
            }
            for (var g : byTemplate.entrySet()) {
                boolean templateHidden = owned.contains(Placeholders.canonical(g.getKey()));
                var lines = new ArrayList<Line>();
                for (Line l : g.getValue()) if (!owned.contains(Placeholders.canonical(l.command()))) lines.add(l);
                if (lines.isEmpty()) continue;
                lines.sort(Comparator.comparingInt(Line::count).reversed().thenComparing(Line::command));
                int sum = lines.stream().mapToInt(Line::count).sum();
                groups.add(new Group(g.getKey(), templateHidden, sum, lines));
            }
        }
        groups.sort(Comparator.comparingInt(Group::count).reversed().thenComparing(Group::template));
        int max = Math.max(0, limit);
        return groups.size() > max ? new ArrayList<>(groups.subList(0, max)) : groups;
    }
}
