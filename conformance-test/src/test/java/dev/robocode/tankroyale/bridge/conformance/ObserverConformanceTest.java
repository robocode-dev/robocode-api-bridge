package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for HARN-012: every difference the observer reports on the sample robots is
 * accounted for by an open entry in the deviation register.
 *
 * This is the differential observer's one command. Run it with
 * {@code ./gradlew :conformance-test:test --tests '*ObserverConformanceTest' -Pconformance.repeats=3}
 * to classify each difference as deterministic or intermittent. Classic gets a different seed on
 * each repeat, because with one seed its repeats would be the same battle (AN-731).
 */
class ObserverConformanceTest extends ConformanceTestBase {

    private static final String PROBE = "conformance.observer.ObserverProbe";
    private static final Path SOURCE = ConformanceHarness.repoRoot().resolve(Path.of(
            "compat-test", "conformance-robots", "conformance", "observer", "ObserverProbe.java"));
    private static final Path REGISTER = ConformanceHarness.repoRoot().resolve(Path.of(
            "docs", "parity", "deviation-register.md"));
    private static final List<String> SAMPLE_ROBOTS = List.of("sample.SpinBot", "sample.Walls");

    private static final String WIN_OR_DEATH_EARLY = "win-or-death-before-final-status";
    private static final String ROUND_END_THREAD = "round-end-handlers-on-network-thread";
    private static final String SKIPPED_TURN_AFTER_STATUS = "skipped-turn-events-after-status";
    private static final String FIRST_TURN_SKIP = "first-turn-skip-cold-bot-api";

    /**
     * The differences the register accounts for, first match first. Each row names an open entry
     * whose analysis, AN-727, AN-731 or AN-732, describes that difference. A row must never be widened to absorb a
     * difference its entry does not describe.
     */
    private static final List<Accounted> ACCOUNTED = List.of(
            // Round-ended and battle-ended run on the network thread, so they fall anywhere among the
            // final turn's events, and the robot runs on afterwards reading an energy of -1.
            new Accounted(ObserverComparison.Dimension.ORDER, "(RE|BE)/\\w+|\\w+/(RE|BE)", ROUND_END_THREAD),
            new Accounted(ObserverComparison.Dimension.ARRIVAL, "RE|BE", ROUND_END_THREAD),
            new Accounted(ObserverComparison.Dimension.TRANSITION, "terminal when the probe .*", ROUND_END_THREAD),
            new Accounted(ObserverComparison.Dimension.INVARIANT, "I1|I3", ROUND_END_THREAD),
            // A win or death is handled before the final turn's status, a turn early on the robot's clock.
            new Accounted(ObserverComparison.Dimension.ORDER, "(Wi|De)/\\w+|\\w+/(Wi|De)", WIN_OR_DEATH_EARLY),
            new Accounted(ObserverComparison.Dimension.ARRIVAL, "Wi|De", WIN_OR_DEATH_EARLY),
            // Skipped-turn events follow the status and carry the skipped turn's own time (AN-732).
            new Accounted(ObserverComparison.Dimension.ORDER, "Sk/\\w+|\\w+/Sk", SKIPPED_TURN_AFTER_STATUS),
            new Accounted(ObserverComparison.Dimension.ARRIVAL, "Sk", SKIPPED_TURN_AFTER_STATUS),
            // A robot that misses its first Tank Royale turn starts run() at time 1 (AN-727); seen
            // once against sample.SpinBot under the load of the full conformance suite.
            new Accounted(ObserverComparison.Dimension.TRANSITION, "start time", FIRST_TURN_SKIP));

    private long seed;

    @Override
    public void forgetOutcomes() {
        super.forgetOutcomes();
        seed++;
    }

    @Test
    @DisplayName("HARN-012 positive: every difference the observer reports on the sample robots is a register entry")
    void testHARN012_IntegrationPositive_EveryDifferenceOnTheSampleRobotsIsAccounted() {
        assertAccountedEntriesAreOpen();
        List<String> unaccounted = new ArrayList<>();
        for (String sample : SAMPLE_ROBOTS) {
            List<ObserverComparison.Difference> differences = ObserverComparison.compare(
                    record(Engine.CLASSIC, sample), record(Engine.BRIDGE, sample));
            for (ObserverComparison.Difference difference : differences) {
                String entry = difference.dimension.fails() ? accountFor(difference) : "listed only";
                // The test report keeps what was compared, so a passing run still shows what it saw.
                System.out.println("OBSERVER " + sample + " seed " + seed + " | " + difference.describe()
                        + " | " + (entry == null ? "UNACCOUNTED" : entry));
                if (entry == null) {
                    unaccounted.add(sample + ": " + difference.describe());
                }
            }
        }
        assertTrue(unaccounted.isEmpty(),
                () -> "differences no open register entry accounts for: " + unaccounted);
    }

    @Test
    @DisplayName("HARN-012 negative: a difference no entry accounts for fails with its dimension, subject and examples")
    void testHARN012_IntegrationNegative_AnUnaccountedDifferenceIsReportedWithItsDetail() {
        String sample = SAMPLE_ROBOTS.get(0);
        ObserverComparison.Record classic = record(Engine.CLASSIC, sample);
        ObserverComparison.Record bridge = record(Engine.BRIDGE, sample);
        delayOneScan(bridge);

        List<String> unaccounted = new ArrayList<>();
        for (ObserverComparison.Difference difference
                : ObserverComparison.failing(ObserverComparison.compare(classic, bridge))) {
            if (accountFor(difference) == null) unaccounted.add(difference.describe());
        }
        assertTrue(unaccounted.contains("ARRIVAL Sc: Classic [0], bridge [0, 1]"),
                () -> "a scan delayed by one turn must be reported as unaccounted, with what each engine showed: "
                        + unaccounted);
    }

    private ObserverComparison.Record record(Engine engine, String sample) {
        BattleOutcome outcome = seededOutcomeFor(engine, PROBE, SOURCE, sample, seed);
        assertTrue(outcome.completed(),
                () -> "the battle against " + sample + " did not complete on " + engine + " (" + outcome.summary() + ")");
        String console = outcome.consoles().stream().filter(c -> c.contains("OBS r=")).findFirst().orElse(null);
        assertNotNull(console, () -> "the probe recorded nothing against " + sample + " on " + engine);
        return ObserverComparison.parse(console);
    }

    /** Moves the first scan handled alone after a status one turn later, as a late delivery would. */
    private static void delayOneScan(ObserverComparison.Record record) {
        for (int i = 0; i < record.turns.size(); i++) {
            ObserverComparison.Turn turn = record.turns.get(i);
            if (turn.events.size() == 2 && turn.events.get(0).name.equals("St")
                    && turn.events.get(1).name.equals("Sc") && turn.events.get(1).lag == 0) {
                turn.events.remove(1);
                List<ObserverComparison.Event> late = new ArrayList<>();
                late.add(new ObserverComparison.Event("Sc", 1));
                record.turns.add(i + 1, new ObserverComparison.Turn(turn.round, turn.time + 1, late));
                return;
            }
        }
        throw new AssertionError("the bridge record has no turn with a status and a scan alone to delay");
    }

    private static String accountFor(ObserverComparison.Difference difference) {
        for (Accounted row : ACCOUNTED) {
            if (row.dimension == difference.dimension && row.subject.matcher(difference.subject).matches()) {
                return row.entry;
            }
        }
        return null;
    }

    private static void assertAccountedEntriesAreOpen() {
        Map<String, String> statuses = registerStatuses();
        for (Accounted row : ACCOUNTED) {
            assertEquals("open", statuses.get(row.entry),
                    () -> "the accounted-difference table names " + row.entry
                            + ", which is not an open entry in the deviation register");
        }
    }

    /** Each register entry's status, by its key. */
    private static Map<String, String> registerStatuses() {
        String text;
        try {
            text = Files.readString(REGISTER, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError("could not read the deviation register at " + REGISTER, e);
        }
        Map<String, String> statuses = new HashMap<>();
        Matcher m = Pattern.compile("(?m)^### `([^`]+)`[^\\n]*\\n\\n- Status: (\\w+)").matcher(text);
        while (m.find()) {
            statuses.put(m.group(1), m.group(2));
        }
        return statuses;
    }

    private static final class Accounted {
        final ObserverComparison.Dimension dimension;
        final Pattern subject;
        final String entry;

        Accounted(ObserverComparison.Dimension dimension, String subject, String entry) {
            this.dimension = dimension;
            this.subject = Pattern.compile(subject);
            this.entry = entry;
        }
    }
}
