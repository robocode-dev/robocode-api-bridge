package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.jar.JarFile;
import java.util.zip.ZipFile;
import static org.junit.jupiter.api.Assertions.*;

class ReleaseArtifactTest {
    private static final String GROUP_PATH = "dev/robocode/tankroyale/";
    private static final String RESOURCES = "dev/robocode/tankroyale/bridge/cli/";

    @TempDir Path temp;

    @Test
    void testPKG006_IntegrationPositive_BuildsVersionedJarsWithLibrariesLicensesAndPublications() throws Exception {
        String version = CliTestSupport.VERSION;
        String revision;
        assertEquals("robocode-api-bridge-" + version + ".jar", CliTestSupport.JAR.getFileName().toString());

        try (JarFile jar = new JarFile(CliTestSupport.JAR.toFile())) {
            assertEquals(Main.class.getName(), jar.getManifest().getMainAttributes().getValue("Main-Class"));
            assertEquals(version, jar.getManifest().getMainAttributes().getValue("Implementation-Version"));
            assertNotNull(jar.getEntry("META-INF/LICENSE"));
            assertNotNull(jar.getEntry("META-INF/LICENSE-EPL-1.0.txt"));
            assertNotNull(jar.getEntry("META-INF/THIRD-PARTY.md"));
            assertNotNull(jar.getEntry("META-INF/licenses/bcel-" + bcelVersion(jar) + ".jar/NOTICE.txt"));
            Properties metadata = new Properties();
            try (InputStream input = jar.getInputStream(jar.getEntry(RESOURCES + "bridge.properties"))) { metadata.load(input); }
            assertEquals(version, metadata.getProperty("version"));
            assertTrue(metadata.getProperty("revision").matches("[0-9a-f]{40}|unrecorded"), metadata.getProperty("revision"));
            assertEquals("false", metadata.getProperty("botApi.overridden"));
            assertEquals(metadata.getProperty("revision"), jar.getManifest().getMainAttributes().getValue("Source-Revision"));
            assertEquals(metadata.getProperty("revision.dirty"), jar.getManifest().getMainAttributes().getValue("Source-Uncommitted-Changes"));
            revision = metadata.getProperty("revision");
            for (Path library : List.of(CliTestSupport.RUNTIME_JAR, CliTestSupport.BOT_API_JAR)) {
                String name = library.getFileName().toString();
                var entry = jar.getEntry(RESOURCES + "runtime/" + name);
                assertNotNull(entry, name);
                try (InputStream input = jar.getInputStream(entry)) {
                    assertArrayEquals(Files.readAllBytes(library), input.readAllBytes(), name + " is embedded unmodified");
                }
                assertEquals(BridgeFiles.sha256(library), metadata.getProperty("sha256." + name));
            }
            assertNull(jar.getEntry("robocode/Robot.class"), "the runtime's classes are not on the command's own classpath");
        }

        try (JarFile runtime = new JarFile(CliTestSupport.RUNTIME_JAR.toFile())) {
            assertEquals(version, runtime.getManifest().getMainAttributes().getValue("Implementation-Version"));
            assertEquals(revision, runtime.getManifest().getMainAttributes().getValue("Source-Revision"),
                    "the runtime library identifies the same source revision as the command");
            assertNotNull(runtime.getEntry("META-INF/LICENSE"));
            assertNotNull(runtime.getEntry("META-INF/LICENSE-EPL-1.0.txt"));
            assertNotNull(runtime.getEntry("robocode/Robot.class"));
        }

        Path runtimeDir = CliTestSupport.MAVEN_REPO.resolve(GROUP_PATH + "robocode-api-bridge-runtime/" + version);
        Path cliDir = CliTestSupport.MAVEN_REPO.resolve(GROUP_PATH + "robocode-api-bridge/" + version);
        for (Path dir : List.of(runtimeDir, cliDir)) {
            String base = dir.getParent().getFileName() + "-" + version;
            for (String suffix : List.of(".jar", "-sources.jar", "-javadoc.jar", ".pom")) {
                assertTrue(Files.isRegularFile(dir.resolve(base + suffix)), base + suffix);
            }
            for (String suffix : List.of("-sources.jar", "-javadoc.jar")) {
                try (ZipFile archive = new ZipFile(dir.resolve(base + suffix).toFile())) {
                    assertNotNull(archive.getEntry("META-INF/LICENSE-EPL-1.0.txt"), base + suffix);
                }
            }
            String pom = Files.readString(dir.resolve(base + ".pom"), StandardCharsets.UTF_8);
            assertTrue(pom.contains("<groupId>dev.robocode.tankroyale</groupId>"), pom);
            assertTrue(pom.contains("The Apache License, Version 2.0"), pom);
            assertTrue(pom.contains("Eclipse Public License - v 1.0"), pom);
            assertTrue(pom.contains("<url>https://github.com/robocode-dev/robocode-api-bridge</url>"), pom);
            // A supplied signing key signs every file; without one, none is signed.
            boolean signed = Files.exists(dir.resolve(base + ".jar.asc"));
            for (String suffix : List.of(".jar", "-sources.jar", "-javadoc.jar", ".pom")) {
                assertEquals(signed, Files.exists(dir.resolve(base + suffix + ".asc")), base + suffix + ".asc");
            }
        }
        assertTrue(Files.readString(runtimeDir.resolve("robocode-api-bridge-runtime-" + version + ".pom")).contains("robocode-tankroyale-bot-api"),
                "the runtime declares the Bot API it runs on");
        assertFalse(Files.readString(cliDir.resolve("robocode-api-bridge-" + version + ".pom")).contains("<dependency>"),
                "the executable jar carries everything it needs");
        assertArrayEquals(Files.readAllBytes(CliTestSupport.JAR), Files.readAllBytes(cliDir.resolve("robocode-api-bridge-" + version + ".jar")),
                "the published command jar is the tested executable jar");
    }

    @Test
    void testPKG006_IntegrationNegative_RefusesReleaseWithLocallyOverriddenBotApi() throws Exception {
        for (String releaseTask : List.of("build-release", "publishToMavenLocal")) {
            boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
            String gradlew = CliTestSupport.ROOT.resolve(windows ? "gradlew.bat" : "gradlew").toString();
            List<String> command = new ArrayList<>(windows ? List.of("cmd.exe", "/d", "/c", gradlew) : List.of("sh", gradlew));
            // A cache directory of its own per task and no daemon. Gradle cannot delete its lock in a directory written
            // with a Windows 8.3 short name (C:\\Users\\RUNNER~1 on GitHub's runner), so the long name is used.
            command.addAll(List.of("--quiet", "--dry-run", "--no-daemon", "--project-cache-dir", temp.toRealPath().resolve("project cache " + releaseTask).toString(),
                    "-PtankRoyaleBotApiVersion=0.0.0-local", releaseTask));
            Path log = temp.resolve(releaseTask + ".log");
            ProcessBuilder builder = new ProcessBuilder(command).directory(CliTestSupport.ROOT.toFile()).redirectErrorStream(true)
                    .redirectOutput(log.toFile());
            Process process = builder.start();
            assertTrue(process.waitFor(5, java.util.concurrent.TimeUnit.MINUTES), "nested Gradle timed out for " + releaseTask);
            String output = Files.readString(log);
            assertNotEquals(0, process.exitValue(), releaseTask + ": " + output);
            assertTrue(output.contains("Release artifacts cannot be built with a locally overridden Bot API"), releaseTask + ": " + output);
        }
    }

    private static String bcelVersion(JarFile jar) {
        return jar.stream().map(java.util.zip.ZipEntry::getName)
                .filter(name -> name.startsWith("META-INF/licenses/bcel-") && name.endsWith(".jar/NOTICE.txt"))
                .map(name -> name.substring("META-INF/licenses/bcel-".length(), name.length() - ".jar/NOTICE.txt".length()))
                .findFirst().orElse("missing");
    }
}
