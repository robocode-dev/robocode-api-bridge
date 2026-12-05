package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

/** Acceptance evidence for PKG-009 and PKG-010: the versioned machine interface programs use. */
class MachineInterfaceTest {
    @TempDir Path temp;

    @Test
    void testPKG009_IntegrationPositive_ReportsVersionAndCompatibilityAsOneDocument() throws Exception {
        CliTestSupport.Split version = CliTestSupport.bridgeSplit(temp, "--version", "--json");

        assertEquals(0, version.code, version.toString());
        Map<String, Object> document = version.document();
        assertEquals(1L, document.get("format"), version.toString());
        assertEquals("version", document.get("kind"));
        Map<String, Object> bridge = JsonReader.object(document.get("bridge"));
        assertEquals(CliTestSupport.VERSION, bridge.get("version"));
        assertTrue(String.valueOf(bridge.get("revision")).matches("[0-9a-f]{40}|unrecorded"), version.toString());
        assertTrue(bridge.get("uncommittedChanges") instanceof Boolean, version.toString());
        Map<String, Object> botApi = JsonReader.object(document.get("botApi"));
        assertTrue(CliTestSupport.BOT_API_JAR.getFileName().toString().contains("-" + botApi.get("version") + ".jar"), version.toString());
        Map<String, Object> tankRoyale = JsonReader.object(document.get("tankRoyale"));
        assertEquals("1.4.0", tankRoyale.get("minimum"));
        assertEquals("1", tankRoyale.get("compatibleMajor"));
        assertEquals("11", JsonReader.object(document.get("java")).get("minimum"));
        assertEquals("", version.stderr, version.toString());
    }

    @Test
    void testPKG009_IntegrationNegative_ReportsADamagedPackageInsteadOfAVersion() throws Exception {
        Path damaged = temp.resolve("damaged.jar");
        try (var input = new java.util.zip.ZipFile(CliTestSupport.JAR.toFile());
             var output = new java.util.zip.ZipOutputStream(Files.newOutputStream(damaged))) {
            var entries = input.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                if (entry.getName().endsWith("/bridge.properties")) continue;
                output.putNextEntry(new java.util.zip.ZipEntry(entry.getName()));
                output.write(input.getInputStream(entry).readAllBytes());
                output.closeEntry();
            }
        }

        CliTestSupport.Split version = CliTestSupport.split(temp, Map.of("JAVA_HOME", CliTestSupport.PRODUCT_JAVA_HOME.toString()),
                CliTestSupport.productJava(), "-jar", damaged.toString(), "--version", "--json");

        assertEquals(1, version.code, version.toString());
        Map<String, Object> document = version.document();
        assertEquals("error", document.get("kind"), version.toString());
        assertEquals("damaged-package", JsonReader.object(document.get("error")).get("code"), version.toString());
    }

    @Test
    void testPKG010_IntegrationPositive_ReportsEachJarOfAnImportAndItsReuse() throws Exception {
        Path source = Files.createDirectories(temp.resolve("collection"));
        // A non-ASCII bot root must reach the program exactly, whatever the console's encoding.
        Path output = temp.resolve("bots J\u00fcrgen \u00e9");
        Path jar = CliTestSupport.robotJar(source, "robot.jar", "data", null);

        CliTestSupport.Split first = CliTestSupport.bridgeSplit(temp, source.toString(), "--output", output.toString(), "--json");

        assertEquals(0, first.code, first.toString());
        Map<String, Object> document = first.document();
        assertEquals(1L, document.get("format"));
        assertEquals("import", document.get("kind"));
        assertEquals("success", document.get("outcome"));
        assertEquals(BridgeFiles.canonical(output).toString(), document.get("botRoot"));
        assertEquals(List.of(BridgeFiles.canonical(source).toString()), document.get("sources"));
        List<Object> jars = JsonReader.array(document.get("jars"));
        assertEquals(1, jars.size(), first.toString());
        Map<String, Object> entry = JsonReader.object(jars.get(0));
        assertEquals("imported", entry.get("status"));
        assertEquals(BridgeFiles.sha256(jar), entry.get("sha256"));
        assertEquals(List.of("sample.Bot_1.0"), entry.get("bots"));
        assertTrue(first.stderr.contains("IMPORTED"), "progress goes to standard error: " + first);
        assertTrue(first.stdout.chars().allMatch(c -> c < 0x80), "the document is plain ASCII: " + first);

        CliTestSupport.Split again = CliTestSupport.bridgeSplit(temp, source.toString(), "--output", output.toString(), "--json");
        assertEquals(0, again.code, again.toString());
        Map<String, Object> reused = JsonReader.object(JsonReader.array(again.document().get("jars")).get(0));
        assertEquals("reused", reused.get("status"));
        assertEquals(List.of("sample.Bot_1.0"), reused.get("bots"));
    }

    @Test
    void testPKG010_IntegrationNegative_ReportsFailedJarsAndCodedFailuresWithoutPrompting() throws Exception {
        Path source = Files.createDirectories(temp.resolve("collection"));
        CliTestSupport.robotJar(source, "robot.jar", "data", null);
        Path broken = source.resolve("not-a-robot.jar");
        try (var output = new java.util.jar.JarOutputStream(Files.newOutputStream(broken))) {
            CliTestSupport.entry(output, "readme.txt", "no robot here".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        CliTestSupport.Split partly = CliTestSupport.bridgeSplit(temp, source.toString(), "--output", temp.resolve("bots").toString(), "--json");
        assertEquals(1, partly.code, partly.toString());
        Map<String, Object> document = partly.document();
        assertEquals("failed-jars", document.get("outcome"));
        Map<String, Map<String, Object>> byStatus = new HashMap<>();
        for (Object item : JsonReader.array(document.get("jars"))) {
            Map<String, Object> jar = JsonReader.object(item);
            byStatus.put(String.valueOf(jar.get("status")), jar);
        }
        assertEquals(Set.of("imported", "failed"), byStatus.keySet(), partly.toString());
        assertEquals(BridgeFiles.canonical(broken).toString(), byStatus.get("failed").get("path"));
        assertFalse(String.valueOf(byStatus.get("failed").get("error")).isBlank(), partly.toString());

        CliTestSupport.Split invalid = CliTestSupport.bridgeSplit(temp, "--json", "--unexpected");
        assertEquals(2, invalid.code, invalid.toString());
        assertEquals("invalid-arguments", JsonReader.object(invalid.document().get("error")).get("code"));
        // Combinations outside the interface are refused as invalid arguments, with one document and no import.
        for (String[] args : List.of(new String[]{"--help", "--json"}, new String[]{"--json", "--staging", source.toString()})) {
            CliTestSupport.Split refused = CliTestSupport.bridgeSplit(temp, args);
            assertEquals(2, refused.code, Arrays.toString(args) + ": " + refused);
            assertEquals("invalid-arguments", JsonReader.object(refused.document().get("error")).get("code"), refused.toString());
        }
        // A flag is never taken as an option's value, so "--output --json" is refused instead of importing into "./--json".
        CliTestSupport.Split flagAsValue = CliTestSupport.bridgeSplit(temp, source.toString(), "--output", "--json");
        assertEquals(2, flagAsValue.code, flagAsValue.toString());
        assertFalse(Files.exists(temp.resolve("--json")), flagAsValue.toString());

        // Discovery that would have to ask: no remembered source, no source argument, no candidate in an empty home.
        Path home = Files.createDirectories(temp.resolve("empty home"));
        Path drive = Files.createDirectories(temp.resolve("empty drive"));
        Path cwd = Files.createDirectories(temp.resolve("empty cwd"));
        CliTestSupport.Split ask = CliTestSupport.split(cwd,
                Map.of("JAVA_HOME", CliTestSupport.PRODUCT_JAVA_HOME.toString(), "SystemDrive", drive.toString()),
                CliTestSupport.productJava(), "-Duser.home=" + home, "-jar", CliTestSupport.JAR.toString(),
                "--output", temp.resolve("discovered bots").toString(), "--json");
        assertEquals(2, ask.code, ask.toString());
        assertEquals("source-required", JsonReader.object(ask.document().get("error")).get("code"), ask.toString());

        CliTestSupport.Split noCompiler = CliTestSupport.split(temp, Map.of("JAVA_HOME", CliTestSupport.PRODUCT_JAVA_HOME.toString()),
                CliTestSupport.productJava(), "--limit-modules", "java.base,java.desktop,java.logging,java.net.http,java.xml",
                "-jar", CliTestSupport.JAR.toString(), source.toString(), "--output", temp.resolve("no compiler bots").toString(), "--json");
        assertEquals(1, noCompiler.code, noCompiler.toString());
        assertEquals("missing-jdk", JsonReader.object(noCompiler.document().get("error")).get("code"), noCompiler.toString());
    }
}
