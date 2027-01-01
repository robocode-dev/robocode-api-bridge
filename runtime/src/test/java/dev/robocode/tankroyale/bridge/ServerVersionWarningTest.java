package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Acceptance evidence for ROUTE-025 — a robot's console says when the Tank Royale server is too old for the bridge. */
class ServerVersionWarningTest {

    private final PrintStream console = System.out;
    private final ByteArrayOutputStream printed = new ByteArrayOutputStream();
    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        System.setOut(new PrintStream(printed, true, StandardCharsets.UTF_8));
        bot = RecordingBot.create();
        peer = new BotPeer(new StubRobot(), bot.asBot());
    }

    @AfterEach
    void restoreConsole() {
        System.setOut(console);
    }

    private String printedInRound(Object version) {
        printed.reset();
        bot.returning("getVersion", version);
        peer.beginRoundRun();
        return printed.toString(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("ROUTE-025 positive: a server older than 1.8.0 is named with the version the bridge needs, once a battle")
    void testROUTE025_UnitPositive_AnOldServerIsReportedOnce() {
        for (String version : new String[] {"0.35.5", "1.4.0", "1.7.0", "1.7.12", "1.7.0-SNAPSHOT"}) {
            peer = new BotPeer(new StubRobot(), bot.asBot());
            String warning = printedInRound(version);
            assertTrue(warning.startsWith("SYSTEM: ") && warning.contains("Tank Royale " + version)
                    && warning.contains("needs Tank Royale 1.8.0 or later"), version + ": " + warning);
            assertEquals("", printedInRound(version), "in the next round of " + version);
        }
    }

    @Test
    @DisplayName("ROUTE-025 positive: the warning names the minimum the command states")
    void testROUTE025_UnitPositive_TheMinimumIsTheCommandsMinimum() throws IOException {
        Properties compatibility = new Properties();
        Path file = Path.of(System.getProperty("repository.root"), "cli", "compatibility.properties");
        try (var reader = Files.newBufferedReader(file)) {
            compatibility.load(reader);
        }
        assertEquals(compatibility.getProperty("tankRoyale.minimum"), ServerVersion.MINIMUM);
    }

    @Test
    @DisplayName("ROUTE-025 negative: a supported or unknown version gives no warning")
    void testROUTE025_UnitNegative_NoWarningForASupportedOrUnknownVersion() {
        for (String version : new String[] {"1.8.0", "1.8.0-SNAPSHOT", "1.8.1", "1.10.0", "2.0.0", "", "unknown", null}) {
            assertEquals("", printedInRound(version), String.valueOf(version));
        }
    }

    @Test
    @DisplayName("ROUTE-025 negative: a bot that cannot tell the server's version starts its round without a warning")
    void testROUTE025_UnitNegative_AMissingHandshakeDoesNotStopTheRound() {
        bot.onCall("getVersion", () -> {
            throw new dev.robocode.tankroyale.botapi.BotException("no handshake");
        });
        assertEquals("", printedInRound("1.7.0"));
        assertTrue(bot.called("setMaxSpeed"));
    }
}
