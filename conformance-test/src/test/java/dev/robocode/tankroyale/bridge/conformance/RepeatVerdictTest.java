package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for HARN-010: the classifier behind a repeated case's verdict. */
class RepeatVerdictTest {

    @Test
    @DisplayName("HARN-010 positive: a difference every run shows is deterministic, one some runs show is intermittent")
    void testHARN010_UnitPositive_ClassifiesEachDifferenceByTheRunsThatShowIt() {
        List<RepeatVerdict.Difference> differences = RepeatVerdict.classify(Arrays.asList(
                "six streams opened simultaneously on TANK_ROYALE (completed=true, score=412, participants=2)",
                "six streams opened simultaneously on TANK_ROYALE (completed=true, score=388, participants=2)",
                "six streams opened simultaneously on TANK_ROYALE (completed=false, score=0, participants=2)"));

        assertEquals(List.of(new RepeatVerdict.Difference(
                        "six streams opened simultaneously on TANK_ROYALE",
                        "six streams opened simultaneously on TANK_ROYALE (completed=true, score=412, participants=2)",
                        3, 3)),
                differences);
        assertEquals(RepeatVerdict.Kind.DETERMINISTIC, differences.get(0).kind());

        List<RepeatVerdict.Difference> mixed = RepeatVerdict.classify(Arrays.asList(
                null,
                "a participant received 3 other-robot death notifications on CLASSIC",
                "status clocks disagree on TANK_ROYALE: StatusClock:4:7:9",
                "a participant received 5 other-robot death notifications on CLASSIC",
                null));

        assertEquals(List.of(
                        new RepeatVerdict.Difference(
                                "a participant received # other-robot death notifications on CLASSIC",
                                "a participant received 3 other-robot death notifications on CLASSIC", 2, 5),
                        new RepeatVerdict.Difference(
                                "status clocks disagree on TANK_ROYALE",
                                "status clocks disagree on TANK_ROYALE: StatusClock:4:7:9", 1, 5)),
                mixed);
        assertEquals(RepeatVerdict.Kind.INTERMITTENT, mixed.get(0).kind());
        assertEquals("intermittent 2/5 a participant received # other-robot death notifications on CLASSIC; "
                        + "intermittent 1/5 status clocks disagree on TANK_ROYALE",
                RepeatVerdict.summary(mixed, 5));
    }

    @Test
    @DisplayName("HARN-010 negative: runs that all pass report no difference, and per-run detail does not split a difference")
    void testHARN010_UnitNegative_ReportsNoDifferenceForPassingRunsAndIgnoresPerRunDetail() {
        assertEquals(List.of(), RepeatVerdict.classify(Arrays.asList(null, null, null, null)));
        assertEquals("no difference in 4 runs", RepeatVerdict.summary(List.of(), 4));

        assertEquals("initial status was not delivered exactly once before run() on BRIDGE",
                RepeatVerdict.key("initial status was not delivered exactly once before run() on BRIDGE"
                        + " ==> expected: <1> but was: <2>"));
        assertEquals("malformed turn-boundary record on CLASSIC",
                RepeatVerdict.key("malformed turn-boundary record on CLASSIC: TurnBoundary:17:x\nsecond line"));
        assertEquals("(no message)", RepeatVerdict.key(null));

        List<RepeatVerdict.Difference> two = RepeatVerdict.classify(Arrays.asList(
                "errors on BRIDGE: [java.lang.IllegalStateException]",
                "errors on CLASSIC: [java.lang.IllegalStateException]"));
        assertEquals(2, two.size(), "the engine is part of the description, so it separates two differences");
        String report = RepeatVerdict.report(two, 2);
        assertTrue(report.startsWith("2 differences in 2 runs"), report);
        assertTrue(report.contains("intermittent in 1 of 2 runs: errors on BRIDGE"), report);
        assertTrue(report.contains("for example: errors on CLASSIC: [java.lang.IllegalStateException]"), report);
    }
}
