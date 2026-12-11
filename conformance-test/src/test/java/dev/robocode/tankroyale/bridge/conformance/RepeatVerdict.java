package dev.robocode.tankroyale.bridge.conformance;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Calls each difference a repeated conformance case showed deterministic or intermittent (HARN-010).
 *
 * A difference is a distinct failure message. Conformance messages carry per-run detail after
 * the description -- a battle summary in parentheses, a matched console line after a colon, or
 * JUnit's own "expected but was" -- and that detail changes between runs even when the
 * difference does not. Grouping by the raw message would split one difference into several
 * intermittent ones, so a message is grouped by its description: the first line, cut at the
 * first of those markers, with every number masked.
 */
final class RepeatVerdict {

    enum Kind { DETERMINISTIC, INTERMITTENT }

    /** One difference: its grouping key, one raw message as an example, and how many runs showed it. */
    record Difference(String key, String example, int runsShowing, int runs) {
        Kind kind() {
            return runsShowing == runs ? Kind.DETERMINISTIC : Kind.INTERMITTENT;
        }

        String describe() {
            return kind().name().toLowerCase() + " in " + runsShowing + " of " + runs + " runs: " + key
                    + System.lineSeparator() + "    for example: " + example;
        }
    }

    private static final String[] DETAIL_MARKERS = {" (", ": ", " ==> "};
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    private RepeatVerdict() {
    }

    /** The description a message is grouped by. */
    static String key(String message) {
        String text = message == null || message.isBlank() ? "(no message)" : message.strip();
        int lineEnd = text.indexOf('\n');
        if (lineEnd >= 0) {
            text = text.substring(0, lineEnd).strip();
        }
        int cut = text.length();
        for (String marker : DETAIL_MARKERS) {
            int at = text.indexOf(marker);
            if (at > 0 && at < cut) {
                cut = at;
            }
        }
        return NUMBER.matcher(text.substring(0, cut)).replaceAll("#");
    }

    /**
     * Classifies the runs of one case.
     *
     * @param failures one element per run: the failure message, or null for a run that passed
     * @return the differences in the order they were first seen; empty when every run passed
     */
    static List<Difference> classify(List<String> failures) {
        int runs = failures.size();
        Map<String, String> examples = new LinkedHashMap<>();
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (String failure : failures) {
            if (failure == null) {
                continue;
            }
            String key = key(failure);
            examples.putIfAbsent(key, failure.strip());
            counts.merge(key, 1, Integer::sum);
        }
        List<Difference> differences = new ArrayList<>();
        counts.forEach((key, count) -> differences.add(new Difference(key, examples.get(key), count, runs)));
        return differences;
    }

    /** One line a test report can hold next to the case. */
    static String summary(List<Difference> differences, int runs) {
        if (differences.isEmpty()) {
            return "no difference in " + runs + " runs";
        }
        List<String> parts = new ArrayList<>();
        for (Difference difference : differences) {
            parts.add(difference.kind().name().toLowerCase() + " " + difference.runsShowing() + "/" + runs
                    + " " + difference.key());
        }
        return String.join("; ", parts);
    }

    /** The failure message of a case that showed at least one difference. */
    static String report(List<Difference> differences, int runs) {
        StringBuilder text = new StringBuilder();
        text.append(differences.size() == 1 ? "1 difference" : differences.size() + " differences")
                .append(" in ").append(runs).append(" runs");
        for (Difference difference : differences) {
            text.append(System.lineSeparator()).append("  ").append(difference.describe());
        }
        text.append(System.lineSeparator())
                .append("A run stops at its first failed assertion, so a difference checked later in the case")
                .append(" is counted only in the runs that reached it.");
        return text.toString();
    }
}
