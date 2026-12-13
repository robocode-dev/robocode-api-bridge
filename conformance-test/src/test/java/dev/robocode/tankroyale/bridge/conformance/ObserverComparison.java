package dev.robocode.tankroyale.bridge.conformance;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Compares what the observer probe recorded on Classic with what it recorded on the bridge
 * (HARN-011).
 *
 * The two battles are different battles: Tank Royale has no seed, and positions diverge within
 * a few turns. So only what should agree whatever the positions are is compared: the order of
 * two events handled in the same turn, the delay between an event's time and the turn it is
 * handled in, invariants, and the shape of round and battle transitions. An invariant broken at or
 * after a round's last recorded turn is reported apart from one broken earlier in the round, so a
 * known break after the round ends cannot hide a new one in mid-round. AN-731 measured this
 * on two sample robots before it was built and found it reported mostly real deviations.
 */
final class ObserverComparison {

    /** What a difference is about. Only {@link #PRESENCE} is listed without failing. */
    enum Dimension {
        ORDER, ARRIVAL, INVARIANT, TRANSITION, PRESENCE;

        boolean fails() {
            return this != PRESENCE;
        }
    }

    /** One event as the probe handled it: its short name and its handling delay. */
    static final class Event {
        final String name;
        final int lag;

        Event(String name, int lag) {
            this.name = name;
            this.lag = lag;
        }

        @Override
        public String toString() {
            return name + ":" + lag;
        }
    }

    /** The events handled at one time of one round, in the order they were handled. */
    static final class Turn {
        final int round;
        final long time;
        final List<Event> events;

        Turn(int round, long time, List<Event> events) {
            this.round = round;
            this.time = time;
            this.events = events;
        }
    }

    /** One engine's record of one battle. */
    static final class Record {
        final List<Turn> turns = new ArrayList<>();
        final Map<Integer, Long> starts = new TreeMap<>();
        final List<Violation> violations = new ArrayList<>();
    }

    /** An invariant the probe saw broken, with the round and time it saw it. */
    static final class Violation {
        final String id;
        final int round;
        final long time;

        Violation(String id, int round, long time) {
            this.id = id;
            this.round = round;
            this.time = time;
        }
    }

    /** A dimension and subject where the two records disagree, with what each engine showed. */
    static final class Difference {
        final Dimension dimension;
        final String subject;
        final Set<String> classic;
        final Set<String> bridge;

        Difference(Dimension dimension, String subject, Set<String> classic, Set<String> bridge) {
            this.dimension = dimension;
            this.subject = subject;
            this.classic = classic;
            this.bridge = bridge;
        }

        String key() {
            return dimension + " " + subject;
        }

        String describe() {
            return key() + ": Classic " + classic + ", bridge " + bridge;
        }

        @Override
        public String toString() {
            return describe();
        }
    }

    static final String TERMINAL_WIN = "Wi";
    static final String TERMINAL_DEATH = "De";
    static final String ROUND_ENDED = "RE";
    static final String BATTLE_ENDED = "BE";

    private static final Pattern LINE = Pattern.compile("OBS r=(\\d+) t=(-?\\d+) (.*)");

    private ObserverComparison() {
    }

    /** Reads the probe's lines from one battle's console output; other lines are ignored. */
    static Record parse(String console) {
        Record record = new Record();
        for (String raw : console.split("\\R")) {
            int at = raw.indexOf("OBS r=");
            if (at < 0) continue;
            Matcher m = LINE.matcher(raw.substring(at).trim());
            if (!m.matches()) continue;
            int round = Integer.parseInt(m.group(1));
            long time = Long.parseLong(m.group(2));
            String rest = m.group(3);
            if (rest.startsWith("start")) {
                record.starts.put(round, time);
            } else if (rest.startsWith("viol=")) {
                record.violations.add(new Violation(rest.substring("viol=".length()).split(" ")[0], round, time));
            } else if (rest.startsWith("ev=")) {
                List<Event> events = new ArrayList<>();
                for (String item : rest.substring("ev=".length()).split(",")) {
                    int colon = item.lastIndexOf(':');
                    events.add(new Event(item.substring(0, colon), Integer.parseInt(item.substring(colon + 1))));
                }
                Turn last = record.turns.isEmpty() ? null : record.turns.get(record.turns.size() - 1);
                if (last != null && last.round == round && last.time == time) {
                    last.events.addAll(events); // one turn flushed in two lines
                } else {
                    record.turns.add(new Turn(round, time, events));
                }
            }
        }
        return record;
    }

    /** Every difference between the two records, failing ones and listed ones alike, in key order. */
    static List<Difference> compare(Record classic, Record bridge) {
        Map<String, Set<String>> a = features(classic);
        Map<String, Set<String>> b = features(bridge);
        Set<String> keys = new TreeSet<>(a.keySet());
        keys.addAll(b.keySet());
        List<Difference> differences = new ArrayList<>();
        for (String key : keys) {
            Set<String> x = a.getOrDefault(key, Set.of());
            Set<String> y = b.getOrDefault(key, Set.of());
            int space = key.indexOf(' ');
            Dimension dimension = Dimension.valueOf(key.substring(0, space));
            String subject = key.substring(space + 1);
            boolean differs;
            switch (dimension) {
                case ORDER:
                case ARRIVAL:
                    // Only what both engines met can be compared; the rest is a different battle.
                    differs = !x.isEmpty() && !y.isEmpty() && !x.equals(y);
                    break;
                case PRESENCE:
                case INVARIANT:
                    // An invariant broken on both engines is a defect in the probe, not a difference.
                    differs = x.isEmpty() != y.isEmpty();
                    break;
                default:
                    differs = subject.startsWith("terminal ")
                            ? !x.isEmpty() && !y.isEmpty() && !x.equals(y)
                            : !x.equals(y);
            }
            if (differs) {
                differences.add(new Difference(dimension, subject, x, y));
            }
        }
        return differences;
    }

    /** The differences that fail the comparison. */
    static List<Difference> failing(Collection<Difference> differences) {
        return differences.stream().filter(d -> d.dimension.fails()).collect(Collectors.toList());
    }

    private static Map<String, Set<String>> features(Record record) {
        Map<String, Set<String>> f = new LinkedHashMap<>();
        Map<Integer, List<String>> terminal = new TreeMap<>();
        for (Turn turn : record.turns) {
            for (int i = 0; i < turn.events.size(); i++) {
                String first = turn.events.get(i).name;
                for (int j = i + 1; j < turn.events.size(); j++) {
                    String second = turn.events.get(j).name;
                    if (first.equals(second)) continue;
                    String pair = first.compareTo(second) < 0 ? first + "/" + second : second + "/" + first;
                    add(f, Dimension.ORDER + " " + pair, first + " before " + second);
                }
            }
            for (Event event : turn.events) {
                add(f, Dimension.ARRIVAL + " " + event.name, String.valueOf(event.lag));
                add(f, Dimension.PRESENCE + " " + event.name, "handled");
                if (isTerminal(event.name)) {
                    terminal.computeIfAbsent(turn.round, r -> new ArrayList<>()).add(event.name);
                }
            }
        }
        Map<Integer, Long> lastTurn = new TreeMap<>();
        for (Turn turn : record.turns) {
            lastTurn.merge(turn.round, turn.time, Math::max);
        }
        for (Violation violation : record.violations) {
            Long last = lastTurn.get(violation.round);
            boolean atRoundEnd = last != null && violation.time >= last;
            add(f, Dimension.INVARIANT + " " + violation.id + (atRoundEnd ? " at round end" : ""), "broken");
        }
        for (long start : record.starts.values()) {
            add(f, Dimension.TRANSITION + " start time", String.valueOf(start));
        }
        add(f, Dimension.TRANSITION + " rounds", record.starts.keySet().toString());
        List<String> battleEnded = new ArrayList<>();
        for (Map.Entry<Integer, List<String>> round : terminal.entrySet()) {
            List<String> sequence = round.getValue().stream()
                    .filter(n -> !n.equals(BATTLE_ENDED)).collect(Collectors.toList());
            String outcome = sequence.contains(TERMINAL_DEATH) ? "died"
                    : sequence.contains(TERMINAL_WIN) ? "won" : "neither";
            add(f, Dimension.TRANSITION + " terminal when the probe " + outcome, sequence.toString());
            List<String> all = round.getValue();
            for (int i = 0; i < all.size(); i++) {
                if (all.get(i).equals(BATTLE_ENDED)) battleEnded.add("round " + round.getKey());
            }
        }
        // Where battle-ended falls among the final turn's events is the order dimension's concern;
        // this records only which rounds it arrived in, which Classic makes exactly the last.
        add(f, Dimension.TRANSITION + " battle ended", battleEnded.toString());
        return f;
    }

    private static boolean isTerminal(String name) {
        return name.equals(TERMINAL_WIN) || name.equals(TERMINAL_DEATH)
                || name.equals(ROUND_ENDED) || name.equals(BATTLE_ENDED);
    }

    private static void add(Map<String, Set<String>> f, String key, String value) {
        f.computeIfAbsent(key, k -> new TreeSet<>()).add(value);
    }
}
