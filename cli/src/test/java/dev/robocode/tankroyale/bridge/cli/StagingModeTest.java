package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class StagingModeTest {
    @TempDir Path temp;

    @Test
    void testPKG008_IntegrationPositive_WrapsInPlaceWithSuppliedLibraries() throws Exception {
        Path staging = Files.createDirectories(temp.resolve("caller staging"));
        CliTestSupport.robotJar(staging, "team.jar", "data", "sample.Bot,sample.Bot");
        // A stale library from an earlier run must not survive to shadow the supplied one on the wildcard classpath.
        Files.createDirectories(staging.resolve("lib"));
        Files.writeString(staging.resolve("lib/robocode-tankroyale-bot-api-0.0.1.jar"), "stale");
        Path supplied = Files.createDirectories(temp.resolve("local build"));
        Path localBotApi = Files.copy(CliTestSupport.BOT_API_JAR, supplied.resolve("robocode-tankroyale-bot-api-9.9.9-local.jar"));

        CliTestSupport.Result wrapped = CliTestSupport.bridge(temp, "--staging", staging.toString(), "--bot-api-jar", localBotApi.toString());
        assertEquals(0, wrapped.code, wrapped.text);
        assertTrue(Files.isRegularFile(staging.resolve("sample.Bot_1.0/Wrapper.java")));
        assertTrue(Files.isRegularFile(staging.resolve("FixtureTeam/FixtureTeam.json")));
        assertTrue(Files.isRegularFile(staging.resolve("team.jar")), "the caller's jar stays in place");
        assertFalse(Files.exists(staging.resolve(BotRootImporter.STATE)), "staging is not a managed bot root");
        Set<String> libraries = new TreeSet<>();
        try (var files = Files.list(staging.resolve("lib"))) { files.forEach(path -> libraries.add(path.getFileName().toString())); }
        assertEquals(Set.of(CliTestSupport.RUNTIME_JAR.getFileName().toString(), "robocode-tankroyale-bot-api-9.9.9-local.jar"), libraries);

        CliTestSupport.Result launched = CliTestSupport.launchGeneratedBot(temp, staging.resolve("sample.Bot_1.0"));
        assertTrue(launched.text.contains("BRIDGE_PROBE_LOADED"), launched.text);
        assertFalse(launched.text.contains("ClassNotFoundException"), launched.text);
    }

    @Test
    void testPKG008_IntegrationNegative_ReportsBadLibrariesAndUnusableRobots() throws Exception {
        Path staging = Files.createDirectories(temp.resolve("staging"));
        CliTestSupport.robotJar(staging, "bot.jar", "data", null);
        CliTestSupport.Result missing = CliTestSupport.bridge(temp, "--staging", staging.toString(), "--runtime-jar", temp.resolve("absent.jar").toString());
        assertEquals(1, missing.code, missing.text);
        assertTrue(missing.text.contains("--runtime-jar"), missing.text);
        Path notAJar = Files.writeString(temp.resolve("text.jar"), "not a jar");
        CliTestSupport.Result unreadable = CliTestSupport.bridge(temp, "--staging", staging.toString(), "--bot-api-jar", notAJar.toString());
        assertEquals(1, unreadable.code, unreadable.text);
        assertTrue(unreadable.text.contains("not a readable jar"), unreadable.text);
        assertFalse(Files.exists(staging.resolve("sample.Bot_1.0")), "nothing is generated when a supplied library is unusable");

        CliTestSupport.Result combined = CliTestSupport.bridge(temp, "--staging", staging.toString(), "--output", temp.resolve("bots").toString());
        assertEquals(2, combined.code, combined.text);

        Path incomplete = Files.createDirectories(temp.resolve("incomplete team"));
        CliTestSupport.robotJar(incomplete, "team.jar", "data", "sample.Bot,sample.Missing");
        CliTestSupport.Result failed = CliTestSupport.bridge(temp, "--staging", incomplete.toString());
        assertEquals(1, failed.code, failed.text);
        assertTrue(failed.text.contains("FAILED"), failed.text);
        assertFalse(Files.exists(incomplete.resolve("FixtureTeam")));
    }
}
