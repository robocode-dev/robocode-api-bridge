package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for HARN-011: what the observer comparison reports and what it does not.
 *
 * The records are written out here in the probe's own line format, so no engine is needed. Each
 * record is a short battle of two rounds that the probe dies in and wins.
 */
class ObserverComparisonTest {

    /**
     * A Classic-shaped battle: scans, a wall and a bullet together, a death, a win. Classic handles
     * round-ended first in a round's final turn, then battle-ended and the win, then the status.
     */
    private static final String CLASSIC = String.join("\n",
            "=== Round 1 of 2",
            "OBS r=0 t=0 start others=1",
            "OBS r=0 t=8 ev=St:0,Sc:0",
            "OBS r=0 t=16 ev=St:0,HW:0,HB:0,Sc:0",
            "OBS r=0 t=50 ev=St:0,Cu:0",
            "OBS r=0 t=81 ev=RE:0",
            "OBS r=0 t=81 ev=St:0,HB:0,De:0",
            "OBS r=1 t=0 start others=1",
            "OBS r=1 t=9 ev=St:0,Sc:0",
            "OBS r=1 t=60 ev=RE:0",
            "OBS r=1 t=60 ev=BE:0",
            "OBS r=1 t=60 ev=Wi:0,St:0,RD:0,BH:0");

    @Test
    @DisplayName("HARN-011 positive: order, arrival, invariant and transition differences are each reported")
    void testHARN011_UnitPositive_ReportsEachKindOfDifference() {
        String bridge = String.join("\n",
                "OBS r=0 t=0 start others=1",
                "OBS r=0 t=8 ev=St:0,Sc:0",
                "OBS r=0 t=16 ev=St:0,HB:0,HW:0,Sc:0",   // hit-by-bullet before hit-wall
                "OBS r=0 t=50 ev=St:0,Cu:0",
                "OBS r=0 t=80 ev=De:-1",                 // death a turn early on the robot's clock
                "OBS r=0 t=81 ev=St:0,HB:0",
                "OBS r=0 t=81 ev=RE:0",
                "OBS r=0 t=82 viol=I3 status=(1,2,3,4) getters=(1,2,-1,4)",
                "OBS r=1 t=0 start others=1",
                "OBS r=1 t=9 ev=St:0,Sc:0",
                "OBS r=1 t=60 ev=RE:0",
                "OBS r=1 t=60 ev=BE:0",
                "OBS r=1 t=60 ev=Wi:0,St:0,RD:0,BH:0");

        Set<String> keys = keys(ObserverComparison.failing(compare(CLASSIC, bridge)));

        assertTrue(keys.contains("ORDER HB/HW"), keys::toString);
        assertTrue(keys.contains("ARRIVAL De"), keys::toString);
        assertTrue(keys.contains("INVARIANT I3 at round end"), keys::toString);
        assertTrue(keys.contains("TRANSITION terminal when the probe died"), keys::toString);
        assertFalse(keys.contains("ORDER Sc/St"), "an order both engines agree on is not reported: " + keys);
    }

    @Test
    @DisplayName("HARN-011 positive: an invariant broken in mid-round is reported apart from one broken at the round's end")
    void testHARN011_UnitPositive_ReportsAMidRoundInvariantBreakApartFromOneAtRoundEnd() {
        String bridge = CLASSIC
                + "\nOBS r=0 t=40 viol=I1 last=38 now=40 skipped=0"
                + "\nOBS r=0 t=81 viol=I3 status=(1,2,3,4) getters=(1,2,-1,4)";

        Set<String> keys = keys(ObserverComparison.failing(compare(CLASSIC, bridge)));

        assertTrue(keys.contains("INVARIANT I1"), "a break before the round's last turn keeps the plain key: " + keys);
        assertTrue(keys.contains("INVARIANT I3 at round end"), "a break at the round's last turn is marked: " + keys);
        assertFalse(keys.contains("INVARIANT I1 at round end"), keys::toString);
    }

    @Test
    @DisplayName("HARN-011 positive: a late start, a missing round and a battle-ended in the wrong round are each reported")
    void testHARN011_UnitPositive_ReportsStartRoundsAndBattleEndedTransitions() {
        String lateStart = CLASSIC.replace("OBS r=1 t=0 start others=1", "OBS r=1 t=1 start others=1");
        String missingRound = CLASSIC.substring(0, CLASSIC.indexOf("OBS r=1 t=0 start")).trim()
                + "\nOBS r=0 t=81 ev=BE:0";
        String earlyBattleEnded = CLASSIC.replace("OBS r=0 t=81 ev=RE:0", "OBS r=0 t=81 ev=RE:0\nOBS r=0 t=81 ev=BE:0");

        assertEquals(Set.of("TRANSITION start time"), keys(compare(CLASSIC, lateStart)), "the late start");
        assertTrue(keys(compare(CLASSIC, missingRound)).contains("TRANSITION rounds"),
                () -> "the missing round: " + keys(compare(CLASSIC, missingRound)));
        assertTrue(keys(compare(CLASSIC, earlyBattleEnded)).contains("TRANSITION battle ended"),
                () -> "the battle-ended in the first round: " + keys(compare(CLASSIC, earlyBattleEnded)));
    }

    @Test
    @DisplayName("HARN-011 positive: an injected swap and an injected one-turn delay are each reported")
    void testHARN011_UnitPositive_ReportsAnInjectedSwapAndAnInjectedDelay() {
        String swapped = CLASSIC.replace("OBS r=0 t=8 ev=St:0,Sc:0", "OBS r=0 t=8 ev=Sc:0,St:0");
        String delayed = CLASSIC.replace("OBS r=1 t=9 ev=St:0,Sc:0", "OBS r=1 t=9 ev=St:0,Cu:0\nOBS r=1 t=10 ev=Sc:1");

        assertEquals(Set.of("ORDER Sc/St"), keys(compare(CLASSIC, swapped)), "the swap");
        assertEquals(Set.of("ARRIVAL Sc"), keys(compare(CLASSIC, delayed)), "the delay");
    }

    @Test
    @DisplayName("HARN-011 negative: identical records, an invariant broken on both, and unshared situations report no failure")
    void testHARN011_UnitNegative_ReportsNothingForAgreementOrUnsharedSituations() {
        assertEquals(List.of(), ObserverComparison.compare(parse(CLASSIC), parse(CLASSIC)), "identical records");

        String probeDefect = "\nOBS r=0 t=30 viol=I6-gun h=361.0";
        assertEquals(List.of(), ObserverComparison.compare(parse(CLASSIC + probeDefect), parse(CLASSIC + probeDefect)),
                "an invariant broken on both engines is the probe's defect");

        // The bridge battle met a bullet collision and a skipped turn Classic never met, and the
        // probe never won there. None of that is a difference between the engines.
        String otherBattle = String.join("\n",
                "OBS r=0 t=0 start others=1",
                "OBS r=0 t=8 ev=St:0,Sc:0",
                "OBS r=0 t=12 ev=Sk:0,St:0,BB:0",
                "OBS r=0 t=16 ev=St:0,HW:0,HB:0,Sc:0",
                "OBS r=0 t=50 ev=St:0,Cu:0",
                "OBS r=0 t=81 ev=RE:0",
                "OBS r=0 t=81 ev=St:0,HB:0,De:0",
                "OBS r=1 t=0 start others=1",
                "OBS r=1 t=40 ev=RE:0",
                "OBS r=1 t=40 ev=BE:0",
                "OBS r=1 t=40 ev=St:0,HB:0,De:0");
        List<ObserverComparison.Difference> differences = compare(CLASSIC, otherBattle);
        assertEquals(List.of(), ObserverComparison.failing(differences), "unshared situations do not fail");
        assertTrue(keys(differences).containsAll(Set.of("PRESENCE BB", "PRESENCE Sk", "PRESENCE Wi")),
                "an event type met on one engine only is still listed: " + keys(differences));
    }

    private static List<ObserverComparison.Difference> compare(String classic, String bridge) {
        return ObserverComparison.compare(parse(classic), parse(bridge));
    }

    private static ObserverComparison.Record parse(String console) {
        return ObserverComparison.parse(console);
    }

    private static Set<String> keys(List<ObserverComparison.Difference> differences) {
        return differences.stream().map(ObserverComparison.Difference::key).collect(Collectors.toSet());
    }
}
