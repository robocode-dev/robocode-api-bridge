package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class CommandTest {
    @TempDir Path temp;

    @Test
    void testPKG007_IntegrationPositive_RunsTheJarAndLaunchesGeneratedBotsFromPathsWithSpaces() throws Exception {
        Path workDir = Files.createDirectories(temp.resolve("downloaded bridge"));
        Path jar = Files.copy(CliTestSupport.JAR, workDir.resolve(CliTestSupport.JAR.getFileName()));
        assertEquals("robocode-api-bridge-" + CliTestSupport.VERSION + ".jar", jar.getFileName().toString());
        Path source = Files.createDirectories(temp.resolve("original collection"));
        Path output = temp.resolve("generated bots with spaces");
        CliTestSupport.robotJar(source, "original.jar", "initial", null);

        CliTestSupport.Result version = CliTestSupport.bridgeJar(jar, workDir, "--version");
        assertEquals(0, version.code, version.text);
        assertTrue(version.text.contains("Robocode API bridge " + CliTestSupport.VERSION), version.text);
        assertTrue(version.text.matches("(?s).*Source revision: ([0-9a-f]{40}|unrecorded).*"), version.text);
        assertTrue(version.text.contains("Tank Royale minimum: 1.5.0"), version.text);

        CliTestSupport.Result help = CliTestSupport.bridgeJar(jar, workDir, "--help");
        assertEquals(0, help.code, help.text);
        assertTrue(help.text.contains("JDK 11"), help.text);
        assertTrue(help.text.contains(Main.GUIDE), help.text);

        CliTestSupport.Result imported = CliTestSupport.bridgeJar(jar, workDir, source.toString(), "--output", output.toString());
        assertEquals(0, imported.code, imported.text);
        assertTrue(imported.text.contains("Imported 1"), imported.text);
        assertTrue(imported.text.contains("Bot Root Directories"), imported.text);
        CliTestSupport.Result repeated = CliTestSupport.bridgeJar(jar, workDir, "--output", output.toString());
        assertEquals(0, repeated.code, repeated.text);
        assertTrue(repeated.text.contains("reused 1"), repeated.text);

        try (var libraries = Files.list(output.resolve("lib"))) {
            Set<String> names = new TreeSet<>();
            libraries.forEach(path -> names.add(path.getFileName().toString()));
            assertEquals(Set.of(CliTestSupport.RUNTIME_JAR.getFileName().toString(), CliTestSupport.BOT_API_JAR.getFileName().toString()), names);
        }
        CliTestSupport.Result launched = CliTestSupport.launchGeneratedBot(temp, output.resolve("sample.Bot_1.0"));
        assertNotEquals(0, launched.code);
        assertTrue(launched.text.contains("BRIDGE_PROBE_LOADED"), launched.text);
        assertFalse(launched.text.contains("ClassNotFoundException"), launched.text);
    }

    @Test
    void testPKG007_IntegrationNegative_ReportsBadArgumentsMissingCompilerAndChangedLibraries() throws Exception {
        CliTestSupport.Result invalid = CliTestSupport.bridge(temp, "--unexpected");
        assertEquals(2, invalid.code, invalid.text);
        assertTrue(invalid.text.contains("--help"), invalid.text);
        CliTestSupport.Result misplaced = CliTestSupport.bridge(temp, "--bot-api-jar", CliTestSupport.BOT_API_JAR.toString());
        assertEquals(2, misplaced.code, misplaced.text);

        Path source = Files.createDirectories(temp.resolve("source"));
        CliTestSupport.robotJar(source, "bot.jar", "data", null);
        // A Java runtime without the compiler module: generated bots could not start, so nothing is generated.
        CliTestSupport.Result noCompiler = CliTestSupport.command(temp, Map.of("JAVA_HOME", CliTestSupport.PRODUCT_JAVA_HOME.toString()),
                CliTestSupport.productJava(), "--limit-modules", "java.base,java.desktop,java.logging,java.net.http,java.xml",
                "-jar", CliTestSupport.JAR.toString(), source.toString(), "--output", temp.resolve("no compiler bots").toString());
        assertEquals(1, noCompiler.code, noCompiler.text);
        assertTrue(noCompiler.text.contains("full JDK 11 or newer"), noCompiler.text);
        assertFalse(Files.exists(temp.resolve("no compiler bots")));

        // An embedded library whose bytes no longer match the release record is refused before anything is installed.
        Path changed = temp.resolve("changed.jar");
        String library = "dev/robocode/tankroyale/bridge/cli/runtime/" + CliTestSupport.BOT_API_JAR.getFileName();
        try (var input = new java.util.zip.ZipFile(CliTestSupport.JAR.toFile());
             var output = new java.util.zip.ZipOutputStream(Files.newOutputStream(changed))) {
            var entries = input.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                output.putNextEntry(new java.util.zip.ZipEntry(entry.getName()));
                byte[] bytes = input.getInputStream(entry).readAllBytes();
                if (entry.getName().equals(library)) bytes = Arrays.copyOf(bytes, bytes.length + 1);
                output.write(bytes);
                output.closeEntry();
            }
        }
        CliTestSupport.Result tampered = CliTestSupport.command(temp, Map.of("JAVA_HOME", CliTestSupport.PRODUCT_JAVA_HOME.toString()),
                CliTestSupport.productJava(), "-jar", changed.toString(), source.toString(), "--output", temp.resolve("bots").toString());
        assertEquals(1, tampered.code, tampered.text);
        assertTrue(tampered.text.contains("Download the bridge jar again"), tampered.text);
        assertFalse(Files.exists(temp.resolve("bots/sample.Bot_1.0")));
    }
}
