package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Assumptions;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class BotRootImporterTest {
    @TempDir Path temp;

    @Test
    void testPKG003_IntegrationPositive_StagesDeduplicatedInputsAndPreservesTeamDataOnUpgrade() throws Exception {
        Path sources = Files.createDirectories(temp.resolve("LiteRumble robots"));
        Path jar = CliTestSupport.robotJar(sources.resolve("roborumble"), "Fixture.jar", "initial", "sample.Bot,sample.Bot");
        Path melee = Files.createDirectories(sources.resolve("meleerumble"));
        Files.copy(jar, melee.resolve("duplicate.jar"));
        Map<String, String> before = CliTestSupport.snapshot(sources);
        Path output = temp.resolve("generated bots");
        assertEquals(1, BotRootImporter.findJars(List.of(sources)).size());
        assertEquals(0, CliTestSupport.importer(output).importSources(List.of(sources)));
        assertTrue(Files.isRegularFile(output.resolve("sample.Bot_1.0/Wrapper.java")));
        assertTrue(Files.isRegularFile(output.resolve("FixtureTeam/FixtureTeam.json")));
        Path learned = output.resolve("sample.Bot_1.0/Bot.data/learning.txt");
        Path repeated = output.resolve("sample.Bot_1.0-FixtureTeam-member-2/Bot.data/learning.txt");
        assertEquals("initial", Files.readString(learned));
        Files.writeString(learned, "learned solo state");
        Files.writeString(repeated, "learned repeated-member state");
        Files.writeString(output.resolve("notes.txt"), "unowned notes");
        BundledRuntime newer = CliTestSupport.runtime().withProperty("version", "newer release");
        assertEquals(0, CliTestSupport.importer(newer, output).importSources(List.of(sources)));
        assertEquals("learned solo state", Files.readString(learned));
        assertEquals("learned repeated-member state", Files.readString(repeated));
        assertEquals("unowned notes", Files.readString(output.resolve("notes.txt")));
        assertEquals(before, CliTestSupport.snapshot(sources));
        Properties state = BotRootImporter.loadState(output);
        assertEquals(1, state.stringPropertyNames().stream().filter(k -> k.startsWith("jar.") && k.endsWith(".package")).count());
        try (var libraries = Files.list(output.resolve("lib"))) { assertEquals(2, libraries.count()); }
    }

    @Test
    void testPKG003_IntegrationNegative_RejectsOverlapAndUnmanagedReplacement() throws Exception {
        Path source = Files.createDirectories(temp.resolve("source"));
        CliTestSupport.robotJar(source, "bot.jar", "initial", null);
        assertThrows(java.io.IOException.class, () -> CliTestSupport.importer(source.resolve("bots")).importSources(List.of(source)));
        Path output = Files.createDirectories(temp.resolve("output/sample.Bot_1.0"));
        Files.writeString(output.resolve("private.txt"), "preserve");
        assertEquals(1, CliTestSupport.importer(output.getParent()).importSources(List.of(source)));
        assertEquals("preserve", Files.readString(output.resolve("private.txt")));
        assertFalse(Files.exists(output.resolve("Wrapper.java")));
    }

    @Test
    void testPKG003_IntegrationNegative_RejectsSymbolicLinkDestinations() throws Exception {
        Path real = Files.createDirectories(temp.resolve("real"));
        Path link = temp.resolve("redirected");
        try { Files.createSymbolicLink(link, real); }
        catch (UnsupportedOperationException | java.io.IOException denied) {
            if (System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win")) {
                CliTestSupport.Result junction = CliTestSupport.command(temp, Map.of(), "cmd.exe", "/d", "/c", "mklink", "/J", link.toString(), real.toString());
                Assumptions.assumeTrue(junction.code == 0, "Creating symlinks and junctions is unavailable: " + junction.text);
            } else Assumptions.assumeTrue(false, "Creating symbolic links is unavailable: " + denied.getMessage());
        }
        try { assertThrows(java.io.IOException.class, () -> BridgeFiles.rejectLinks(link.resolve("bot/file"))); }
        finally { Files.deleteIfExists(link); }
    }

    @Test
    void testPKG003_IntegrationPositive_AcceptsAWindowsShortNameForTheBotRoot() throws Exception {
        Assumptions.assumeTrue(System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT).contains("win"), "Windows short names only");
        Path longName = Files.createDirectories(temp.resolve("a bot root with a long directory name"));
        CliTestSupport.Result shortName = CliTestSupport.command(temp, Map.of(), "cmd.exe", "/d", "/c", "for %I in (\"" + longName + "\") do @echo %~sI");
        Path shortPath = Path.of(shortName.text.trim());
        Assumptions.assumeTrue(shortName.code == 0 && !shortPath.equals(longName), "8.3 short names are disabled on this volume: " + shortName.text);
        Path source = Files.createDirectories(temp.resolve("source"));
        CliTestSupport.robotJar(source, "bot.jar", "data", null);

        // A short name such as C:\\Users\\RUNNER~1 is the same directory, not a redirection.
        assertEquals(0, CliTestSupport.importer(shortPath.resolve("bots")).importSources(List.of(source)));
        assertTrue(Files.isDirectory(longName.resolve("bots/sample.Bot_1.0")));
    }

    @Test
    void testPKG004_IntegrationNegative_RejectsClassNamesThatCouldEscapeStaging() throws Exception {
        Path source = Files.createDirectories(temp.resolve("source"));
        try (var jar = new java.util.jar.JarOutputStream(Files.newOutputStream(source.resolve("unsafe.jar")))) {
            CliTestSupport.entry(jar, "unsafe.properties", "robot.classname=..outside\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
            CliTestSupport.entry(jar, "//outside.class", new byte[]{0});
        }
        Path output = temp.resolve("bots");
        assertEquals(1, CliTestSupport.importer(output).importSources(List.of(source)));
        assertFalse(Files.exists(temp.resolve("outside.class")));
    }

    @Test
    void testPKG004_IntegrationNegative_RejectsDelimiterOnlyTeamsWithoutReplacingAnInstalledBot() throws Exception {
        Path valid = Files.createDirectories(temp.resolve("valid"));
        CliTestSupport.robotJar(valid, "original.jar", "learned data", null);
        Path output = temp.resolve("bots");
        assertEquals(0, CliTestSupport.importer(output).importSources(List.of(valid)));
        Map<String, String> installed = CliTestSupport.snapshot(output.resolve("sample.Bot_1.0"));
        int index = 0;
        for (String members : List.of(",", " , , ")) {
            Path bad = Files.createDirectories(temp.resolve("bad-team-" + index++));
            CliTestSupport.robotJar(bad, "bad.jar", "replacement", members);
            assertEquals(1, CliTestSupport.importer(output).importSources(List.of(bad)));
            assertEquals(installed, CliTestSupport.snapshot(output.resolve("sample.Bot_1.0")));
            assertFalse(Files.exists(output.resolve("FixtureTeam")));
        }
    }

    @Test
    void testPKG004_IntegrationNegative_RejectsAmbiguousNestedClassesAcrossVersions() throws Exception {
        Path inputs = Files.createDirectories(temp.resolve("nested inputs"));
        Path one = CliTestSupport.robotJar(inputs, "one.jar", "first implementation", null);
        Path two = inputs.resolve("two.jar");
        try (var input = new java.util.zip.ZipFile(one.toFile());
             var result = new java.util.jar.JarOutputStream(Files.newOutputStream(two))) {
            var entries = input.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                byte[] data = input.getInputStream(entry).readAllBytes();
                if (entry.getName().endsWith(".properties")) data = new String(data, java.nio.charset.StandardCharsets.UTF_8)
                        .replace("robot.version=1.0", "robot.version=2.0").getBytes(java.nio.charset.StandardCharsets.UTF_8);
                CliTestSupport.entry(result, entry.getName(), data);
            }
        }
        Path source = Files.createDirectories(temp.resolve("source"));
        try (var jar = new java.util.jar.JarOutputStream(Files.newOutputStream(source.resolve("ambiguous-team.jar")))) {
            CliTestSupport.entry(jar, "one.jar", Files.readAllBytes(one));
            CliTestSupport.entry(jar, "two.jar", Files.readAllBytes(two));
            CliTestSupport.entry(jar, "Ambiguous.team", "team.members=sample.Bot 1.0,sample.Bot 2.0\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        Path output = temp.resolve("bots");
        assertEquals(1, CliTestSupport.importer(output).importSources(List.of(source)));
        assertFalse(Files.exists(output.resolve("sample.Bot_1.0")));
        assertFalse(Files.exists(output.resolve("sample.Bot_2.0")));
        assertFalse(Files.exists(output.resolve("Ambiguous")));
    }

    @Test
    void testPKG004_IntegrationPositive_SeparatesTeamIdentityFromItsMultilineDescription() throws Exception {
        Path team = Files.createDirectories(temp.resolve("ActualTeam"));
        String description = "   A sample team.\nA long description that is not a team identity.";
        RobotWrapper.createTeamJsonFile(team, "ActualTeam", description, "9.7", "Team author", List.of("member"));
        String json = Files.readString(team.resolve("ActualTeam.json"));
        assertTrue(json.contains("\"name\": \"ActualTeam\""));
        assertTrue(json.contains("\"description\": \"" + RobotWrapper.escape(description) + "\""));
    }

    @Test
    void testPKG004_IntegrationPositive_ImportsCompleteRepeatedMemberTeam() throws Exception {
        Path source = Files.createDirectories(temp.resolve("source"));
        CliTestSupport.robotJar(source, "team.jar", "data", "sample.Bot,sample.Bot");
        Path output = temp.resolve("bots");
        assertEquals(0, CliTestSupport.importer(output).importSources(List.of(source)));
        String json = Files.readString(output.resolve("FixtureTeam/FixtureTeam.json"));
        assertTrue(json.contains("sample.Bot_1.0\""));
        assertTrue(json.contains("sample.Bot_1.0-FixtureTeam-member-2"));
        assertTrue(Files.isRegularFile(output.resolve("sample.Bot_1.0-FixtureTeam-member-2/Wrapper.java")));
    }

    @Test
    void testPKG004_IntegrationPositive_ImportsTeamWhoseMemberIsInANestedJar() throws Exception {
        Path inputs = Files.createDirectories(temp.resolve("nested member"));
        Path member = CliTestSupport.robotJar(inputs, "member.jar", "nested data", null);
        Path source = Files.createDirectories(temp.resolve("source"));
        try (var jar = new java.util.jar.JarOutputStream(Files.newOutputStream(source.resolve("nested-team.jar")))) {
            CliTestSupport.entry(jar, "member.jar", Files.readAllBytes(member));
            CliTestSupport.entry(jar, "NestedTeam.team", "team.members=sample.Bot\nteam.version=1.0\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        Path output = temp.resolve("bots");
        assertEquals(0, CliTestSupport.importer(output).importSources(List.of(source)));
        assertTrue(Files.readString(output.resolve("NestedTeam/NestedTeam.json")).contains("sample.Bot_1.0\""));
        assertEquals("nested data", Files.readString(output.resolve("sample.Bot_1.0/Bot.data/learning.txt")));
    }

    @Test
    void testPKG004_IntegrationPositive_ImportsTeamWhoseMemberMetadataNamesAnotherMember() throws Exception {
        Path inputs = Files.createDirectories(temp.resolve("member"));
        Path bot = CliTestSupport.robotJar(inputs, "bot.jar", "data", null);
        Path compile = Files.createDirectories(temp.resolve("compile"));
        Path otherSource = compile.resolve("sample/Other.java");
        Files.createDirectories(otherSource.getParent());
        Files.writeString(otherSource, "package sample; public class Other extends robocode.Robot { public void run() { ahead(10); } }");
        assertEquals(0, javax.tools.ToolProvider.getSystemJavaCompiler().run(null, null, null, "--release", "11",
                "-cp", CliTestSupport.RUNTIME_JAR.toString(), "-d", compile.toString(), otherSource.toString()));
        Path source = Files.createDirectories(temp.resolve("source"));
        byte[] botProperties;
        try (var input = new java.util.zip.ZipFile(bot.toFile());
             var jar = new java.util.jar.JarOutputStream(Files.newOutputStream(source.resolve("copied-metadata-team.jar")))) {
            CliTestSupport.entry(jar, "sample/Bot.class", input.getInputStream(input.getEntry("sample/Bot.class")).readAllBytes());
            botProperties = input.getInputStream(input.getEntry("sample/Bot.properties")).readAllBytes();
            CliTestSupport.entry(jar, "sample/Bot.properties", botProperties);
            CliTestSupport.entry(jar, "sample/Other.class", Files.readAllBytes(compile.resolve("sample/Other.class")));
            CliTestSupport.entry(jar, "sample/Other.properties", botProperties);
            CliTestSupport.entry(jar, "sample/CopiedTeam.team", "team.members=sample.Bot,sample.Other\nteam.version=1.0\n".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        Path output = temp.resolve("bots");
        assertEquals(0, CliTestSupport.importer(output).importSources(List.of(source)));
        String json = Files.readString(output.resolve("CopiedTeam/CopiedTeam.json"));
        assertTrue(json.contains("sample.Bot_1.0\""));
        assertTrue(json.contains("sample.Other_1.0\""));
        assertTrue(Files.isRegularFile(output.resolve("sample.Other_1.0/sample.Other.properties")));
    }

    @Test
    void testPKG004_IntegrationNegative_RejectsIncompleteInvalidAndConflictingJars() throws Exception {
        Path incomplete = Files.createDirectories(temp.resolve("incomplete"));
        CliTestSupport.robotJar(incomplete, "team.jar", "data", "sample.Bot,sample.Missing");
        Path output = temp.resolve("bots");
        assertEquals(1, CliTestSupport.importer(output).importSources(List.of(incomplete)));
        assertFalse(Files.exists(output.resolve("FixtureTeam")));
        assertFalse(Files.exists(output.resolve("sample.Bot_1.0")));
        Path source = Files.createDirectories(temp.resolve("valid"));
        CliTestSupport.robotJar(source, "original.jar", "original", null);
        assertEquals(0, CliTestSupport.importer(output).importSources(List.of(source)));
        String installed = Files.readString(output.resolve("sample.Bot_1.0/Bot.data/learning.txt"));
        Path conflict = Files.createDirectories(temp.resolve("conflict"));
        CliTestSupport.robotJar(conflict, "different.jar", "different", null);
        Files.writeString(conflict.resolve("corrupt.jar"), "not a zip");
        assertEquals(2, CliTestSupport.importer(output).importSources(List.of(conflict)));
        assertEquals(installed, Files.readString(output.resolve("sample.Bot_1.0/Bot.data/learning.txt")));
    }
}
