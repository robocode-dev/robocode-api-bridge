package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for EVT-009 — handler exceptions follow classic reporting. */
class ThrowingConformanceTest extends ConformanceTestBase {

    private static final String ROBOT = "tested.robots.Throwing";
    private static final String EXCEPTION = "NullPointerException";

    /**
     * Classic's host logs this as a battle error when it cannot stop a robot's thread in
     * time at the end of a round, which happens intermittently on a loaded machine. It is
     * the engine's own diagnostic, not an error the robot raised, so it says nothing about
     * which exception type a handler failure is reported with (AN-728).
     */
    private static final String CLASSIC_THREAD_STOP_DIAGNOSTIC = "Unable to stop thread";

    @Test
    @DisplayName("EVT-009: a handler exception is reported on both engines")
    void testEVT009_IntegrationPositive_HandlerExceptionIsReported() {
        assertOnBothEngines(ROBOT, (outcome, engine) ->
                assertTrue(outcome.errors().stream().anyMatch(error -> error.contains(EXCEPTION)),
                        () -> "no " + EXCEPTION + " was reported on " + engine
                                + " (" + outcome.summary() + ")"));
    }

    @Test
    @DisplayName("EVT-009 negative: handler failure is not replaced by a bridge-only exception")
    void testEVT009_IntegrationNegative_HandlerFailureKeepsClassicExceptionType() {
        assertOnBothEngines(ROBOT, (outcome, engine) -> {
            List<String> errors = robotErrors(outcome, engine);
            assertFalse(errors.isEmpty(),
                    () -> "no error was reported on " + engine + " (" + outcome.summary() + ")");
            assertTrue(errors.stream().allMatch(error -> error.contains(EXCEPTION)),
                    () -> "unexpected error type on " + engine + ": " + outcome.errors());
        });
    }

    /** The reported errors, without Classic's own thread-stop diagnostic on Classic. */
    private static List<String> robotErrors(BattleOutcome outcome, Engine engine) {
        if (engine != Engine.CLASSIC) {
            return outcome.errors();
        }
        return outcome.errors().stream()
                .filter(error -> !error.startsWith(CLASSIC_THREAD_STOP_DIAGNOSTIC))
                .collect(Collectors.toList());
    }
}
