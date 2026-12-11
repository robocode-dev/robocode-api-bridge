package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.io.TempDir;
import org.junit.platform.engine.reporting.ReportEntry;
import org.junit.platform.testkit.engine.EngineExecutionResults;
import org.junit.platform.testkit.engine.EngineTestKit;
import org.junit.platform.testkit.engine.Event;
import org.junit.platform.testkit.engine.EventType;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectMethod;

/**
 * Acceptance evidence for HARN-010: the repeating extension, run through the JUnit Platform
 * against fixture cases whose outcome per run is known.
 */
class RepeatedRunsTest {

    private static final String FIXTURE = "conformance.repeat-fixture";

    @Test
    @DisplayName("HARN-010 positive: a repeated case reports each difference as deterministic or intermittent")
    void testHARN010_UnitPositive_RepeatedCaseReportsDeterministicAndIntermittentDifferences() {
        EngineExecutionResults passing = run("alwaysPasses", "4");
        assertEquals(1, passing.testEvents().succeeded().count());
        assertEquals(List.of("no difference in 4 runs"), verdicts(passing));

        EngineExecutionResults failing = run("alwaysFails", "3");
        String deterministic = failureMessage(failing);
        assertTrue(deterministic.startsWith("1 difference in 3 runs"), deterministic);
        assertTrue(deterministic.contains("deterministic in 3 of 3 runs: the probe saw no scan on BRIDGE"),
                deterministic);
        assertEquals(List.of("deterministic 3/3 the probe saw no scan on BRIDGE"), verdicts(failing));

        EngineExecutionResults alternating = run("failsOnOddRuns", "4");
        String intermittent = failureMessage(alternating);
        assertTrue(intermittent.contains("intermittent in 2 of 4 runs: status arrived before run() on BRIDGE"),
                intermittent);
        assertEquals(List.of("intermittent 2/4 status arrived before run() on BRIDGE"), verdicts(alternating));

        EngineExecutionResults errors = run("throwsDifferentErrors", "4");
        assertEquals(List.of("intermittent 2/4 java.lang.IllegalStateException - harness stopped on BRIDGE; "
                        + "intermittent 2/4 java.lang.IllegalStateException - harness stopped on CLASSIC"),
                verdicts(errors));
    }

    @Test
    @DisplayName("HARN-010 negative: runs are fresh, a skip is not counted, and one run keeps the plain failure")
    void testHARN010_UnitNegative_RunsAreFreshSkipsAreNotCountedAndOneRunKeepsThePlainFailure() {
        EngineExecutionResults fresh = run("needsFreshState", "3");
        assertEquals(1, fresh.testEvents().succeeded().count(),
                () -> "a run reused an earlier run's outcome or directory: " + fresh.testEvents().list());

        EngineExecutionResults skipped = run("skipsWithoutEnvironment", "3");
        assertEquals(1, skipped.testEvents().aborted().count());
        assertEquals(0, skipped.testEvents().failed().count());
        assertEquals(List.of(), verdicts(skipped));

        EngineExecutionResults lateSkip = run("failsThenSkips", "3");
        assertEquals(0, lateSkip.testEvents().aborted().count(),
                "a skip after a failed run must not discard that failure");
        assertEquals(List.of("intermittent 1/3 the probe saw no scan on CLASSIC; "
                        + "intermittent 2/3 run skipped after earlier runs"),
                verdicts(lateSkip));

        EngineExecutionResults single = run("alwaysFails", "1");
        String plain = failureMessage(single);
        assertTrue(plain.startsWith("the probe saw no scan on BRIDGE (score="), plain);
        assertEquals(List.of(), verdicts(single));

        EngineExecutionResults invalid = run("alwaysPasses", "0");
        assertTrue(failureMessage(invalid).contains("conformance.repeats must be at least 1"));
    }

    private static EngineExecutionResults run(String method, String repeats) {
        return EngineTestKit.engine("junit-jupiter")
                .configurationParameter(FIXTURE, "true")
                .configurationParameter(RepeatedRuns.REPEATS, repeats)
                .selectors(selectMethod(Fixture.class, method,
                        method.equals("needsFreshState") ? Path.class.getName() : ""))
                .execute();
    }

    private static String failureMessage(EngineExecutionResults results) {
        List<Event> failed = results.testEvents().failed().list();
        assertEquals(1, failed.size(), () -> "expected one failed case: " + results.testEvents().list());
        return failed.get(0).getPayload(org.junit.platform.engine.TestExecutionResult.class)
                .flatMap(org.junit.platform.engine.TestExecutionResult::getThrowable)
                .map(Throwable::getMessage)
                .orElse("");
    }

    private static List<String> verdicts(EngineExecutionResults results) {
        List<String> verdicts = new ArrayList<>();
        for (Event event : results.allEvents().list()) {
            if (event.getType() == EventType.REPORTING_ENTRY_PUBLISHED) {
                event.getPayload(ReportEntry.class)
                        .map(entry -> entry.getKeyValuePairs().get("conformance.verdict"))
                        .ifPresent(verdicts::add);
            }
        }
        return verdicts;
    }

    /** Runs the fixture only when the test kit asks for it, never in an ordinary test run. */
    static final class OnlyThroughTheTestKit implements ExecutionCondition {
        @Override
        public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
            return context.getConfigurationParameter(FIXTURE).isPresent()
                    ? ConditionEvaluationResult.enabled("run by RepeatedRunsTest")
                    : ConditionEvaluationResult.disabled("a fixture for RepeatedRunsTest");
        }
    }

    /** Cases whose outcome on each run is known in advance. */
    @ExtendWith(OnlyThroughTheTestKit.class)
    @ExtendWith(RepeatedRuns.class)
    static class Fixture implements RepeatedRuns.FreshRun {

        private final Map<String, Integer> outcomes = new HashMap<>();
        private int run;

        @Override
        public void forgetOutcomes() {
            outcomes.clear();
        }

        @Test
        void alwaysPasses() {
            run++;
        }

        @Test
        void alwaysFails() {
            run++;
            throw new AssertionError("the probe saw no scan on BRIDGE (score=" + (100 + run) + ")");
        }

        @Test
        void failsOnOddRuns() {
            run++;
            if (run % 2 == 1) {
                throw new AssertionError("status arrived before run() on BRIDGE: PendingStatusAtRunStart:" + run);
            }
        }

        @Test
        void needsFreshState(@TempDir Path directory) throws Exception {
            run++;
            assertTrue(outcomes.isEmpty(), "the outcome cache still held run " + outcomes.get("battle"));
            outcomes.put("battle", run);
            try (var entries = Files.list(directory)) {
                assertFalse(entries.findAny().isPresent(), "run " + run + " found an earlier run's files");
            }
            Files.writeString(directory.resolve("registry.json"), "{}");
        }

        @Test
        void throwsDifferentErrors() {
            run++;
            throw new IllegalStateException("harness stopped on " + (run % 2 == 1 ? "BRIDGE" : "CLASSIC")
                    + ": exit code " + run);
        }

        @Test
        void failsThenSkips() {
            run++;
            if (run == 1) {
                throw new AssertionError("the probe saw no scan on CLASSIC (score=" + run + ")");
            }
            assumeTrue(false, "the engine went away");
        }

        @Test
        void skipsWithoutEnvironment() {
            assumeTrue(false, "conformance tier not runnable here");
        }
    }
}
