package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.Test;
import java.io.Console;
import java.util.function.Supplier;
import static org.junit.jupiter.api.Assertions.*;

/** Acceptance evidence for PKG-011: the machine interface never asks for input. */
class PromptDecisionTest {

    @Test
    void testPKG011_UnitPositive_JsonModeNeverAsksForTheConsole() {
        Supplier<Console> system = () -> { throw new AssertionError("the system console was asked for"); };

        assertNull(Main.consoleSource(true, system).get());
    }

    @Test
    void testPKG011_UnitNegative_HumanModeStillUsesTheSystemConsole() {
        Supplier<Console> system = () -> null;

        assertSame(system, Main.consoleSource(false, system));
    }
}
