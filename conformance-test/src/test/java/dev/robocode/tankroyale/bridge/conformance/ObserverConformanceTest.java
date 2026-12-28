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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for HARN-012: every difference the observer reports on the sample robots is
 * accounted for by an open entry in the deviation register.
 *
 * This is the differential observer's one command. Run it with
 * {@code ./gradlew :conformance-test:test --tests '*ObserverConformanceTest' -Pconformance.repeats=3}
 * to repeat it. The Bot API must have the repair that lets a robot go on only when its turn is counted; before a
 * release has it, name a local build with {@code COMPAT_BOT_API_JAR} (AN-744). An unaccounted difference fails the run it appears in, so the repeated verdict says
 * whether the failure is deterministic or intermittent; accounted differences are printed to the
 * test report for every run and do not take part in the verdict. Classic gets a different seed on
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
    private static final String ROUND_THREAD_STARTS_LATE = "round-thread-starts-after-second-turn";

    /**
     * The differences the register accounts for, first match first. Each row names an open entry
     * whose analysis, AN-731 or AN-732, describes that difference. A row must never be widened to absorb a
     * difference its entry does not describe.
     */
    private static final List<Accounted> ACCOUNTED = List.of(
            // Round-ended and battle-ended run on the network thread, so they fall anywhere among the
            // final turn's events, and the robot runs on afterwards reading an energy of -1.
            new Accounted(ObserverComparison.Dimension.ORDER, "(RE|BE)/\\w+|\\w+/(RE|BE)", ROUND_END_THREAD),
            new Accounted(ObserverComparison.Dimension.ARRIVAL, "RE|BE", ROUND_END_THREAD),
            new Accounted(ObserverComparison.Dimension.TRANSITION, "terminal when the probe .*", ROUND_END_THREAD),
            // Only once the round has ended: a break earlier in the round is a new difference.
            new Accounted(ObserverComparison.Dimension.INVARIANT, "(I1|I3) at round end", ROUND_END_THREAD),
            // A win or death is handled before the status and the other events of the final turn.
            new Accounted(ObserverComparison.Dimension.ORDER, "(De|Wi)/\\w+|\\w+/(De|Wi)",
                    "Classic \\[\\w+ before (De|Wi)], bridge \\[(De|Wi) before \\w+]", WIN_OR_DEATH_EARLY),
            // Skipped-turn events follow the status and carry the skipped turn's own time (AN-732).
            new Accounted(ObserverComparison.Dimension.ORDER, "Sk/St", SKIPPED_TURN_AFTER_STATUS),
            new Accounted(ObserverComparison.Dimension.ARRIVAL, "Sk", SKIPPED_TURN_AFTER_STATUS),
            // A round whose thread starts after the second turn's tick begins at time 1 (AN-734); only
            // that one-turn lag, against Classic's start at 0, is accounted for.
            new Accounted(ObserverComparison.Dimension.TRANSITION, "start time",
                    "Classic \\[0], bridge \\[(0, )?1]", ROUND_THREAD_STARTS_LATE));

    private long seed;
    /** Each Classic battle's record by seed and opponent, to show that another seed gave another battle. */
    private final Map<String, String> classicBattles = new HashMap<>();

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
            unaccounted.addAll(unaccounted(sample, record(Engine.CLASSIC, sample), record(Engine.BRIDGE, sample), true));
        }
        assertAllAccounted(unaccounted);
    }

    /**
     * The differences between two records that no open entry accounts for, each named with its
     * opponent. With {@code report} set, every difference is printed with the entry that accounts
     * for it, so the test report shows what a passing run saw.
     */
    private List<String> unaccounted(String sample, ObserverComparison.Record classic, ObserverComparison.Record bridge,
                                     boolean report) {
        List<String> unaccounted = new ArrayList<>();
        for (ObserverComparison.Difference difference : ObserverComparison.compare(classic, bridge)) {
            String entry = difference.dimension.fails() ? accountFor(difference) : "listed only";
            if (report) System.out.println("OBSERVER " + sample + " seed " + seed + " | " + difference.describe()
                    + " | " + (entry == null ? "UNACCOUNTED" : entry));
            if (entry == null) {
                unaccounted.add(sample + ": " + difference.describe());
            }
        }
        return unaccounted;
    }

    private static void assertAllAccounted(List<String> unaccounted) {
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

        // The same path the positive case takes, so the failure it shows is the one the case gives.
        AssertionError failure = assertThrows(AssertionError.class,
                () -> assertAllAccounted(unaccounted(sample, classic, bridge, false)));

        assertTrue(Pattern.compile(Pattern.quote(sample) + ": ARRIVAL Sc: Classic \\[[^\\]]*], bridge \\[[^\\]]*\\b1\\b")
                        .matcher(failure.getMessage()).find(),
                () -> "a scan delayed by one turn must fail the case with its opponent, dimension, subject and what each engine showed: "
                        + failure.getMessage());
    }

    private ObserverComparison.Record record(Engine engine, String sample) {
        BattleOutcome outcome = seededOutcomeFor(engine, PROBE, SOURCE, sample, seed);
        assertTrue(outcome.completed(),
                () -> "the battle against " + sample + " did not complete on " + engine + " (" + outcome.summary() + ")");
        String console = outcome.consoles().stream().filter(c -> c.contains("OBS r=")).findFirst().orElse(null);
        assertNotNull(console, () -> "the probe recorded nothing against " + sample + " on " + engine);
        if (engine == Engine.CLASSIC) assertAnotherSeedGaveAnotherBattle(sample, console);
        return ObserverComparison.parse(console);
    }

    /**
     * Fails if this seed's Classic battle against {@code sample} recorded exactly what an earlier
     * seed's did: then the repeats were one battle replayed, and could not show an intermittent
     * difference.
     */
    private void assertAnotherSeedGaveAnotherBattle(String sample, String console) {
        String battle = console.lines().filter(line -> line.contains("OBS r=")).map(String::trim)
                .collect(java.util.stream.Collectors.joining("\n"));
        classicBattles.put(sample + " seed " + seed, battle);
        for (Map.Entry<String, String> earlier : classicBattles.entrySet()) {
            if (earlier.getKey().startsWith(sample + " seed ") && !earlier.getKey().equals(sample + " seed " + seed)) {
                assertTrue(!earlier.getValue().equals(battle),
                        () -> "Classic's battle against " + sample + " with seed " + seed + " repeated " + earlier.getKey());
            }
        }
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
            if (row.dimension == difference.dimension && row.subject.matcher(difference.subject).matches()
                    && (row.values == null || row.values.matcher(difference.describe()).find())) {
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
        /** What each engine showed, for a row that accounts for only some values; null for any. */
        final Pattern values;
        final String entry;

        Accounted(ObserverComparison.Dimension dimension, String subject, String entry) {
            this(dimension, subject, null, entry);
        }

        Accounted(ObserverComparison.Dimension dimension, String subject, String values, String entry) {
            this.dimension = dimension;
            this.subject = Pattern.compile(subject);
            this.values = values == null ? null : Pattern.compile(": " + values + "$");
            this.entry = entry;
        }
    }
}
