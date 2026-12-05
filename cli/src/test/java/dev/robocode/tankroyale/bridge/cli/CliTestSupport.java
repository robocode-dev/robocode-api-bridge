package dev.robocode.tankroyale.bridge.cli;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import javax.tools.ToolProvider;

final class CliTestSupport {
    static final Path ROOT = Path.of(System.getProperty("cli.root"));
    /** The executable jar under test, exactly as it is released. */
    static final Path JAR = Path.of(System.getProperty("cli.jar"));
    static final String VERSION = System.getProperty("cli.version");
    static final Path MAVEN_REPO = Path.of(System.getProperty("cli.mavenRepo"));
    static final Path RUNTIME_JAR = Path.of(System.getProperty("cli.runtimeJar"));
    static final Path BOT_API_JAR = Path.of(System.getProperty("cli.botApiJar"));
    /** The JDK the released command and its generated bots run on: the bridge's minimum unless selected otherwise. */
    static final Path PRODUCT_JAVA_HOME = Path.of(System.getProperty("cli.java.home"));

    private CliTestSupport() { }

    static BundledRuntime runtime() throws IOException {
        return BundledRuntime.load();
    }

    static String productJava() {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        return PRODUCT_JAVA_HOME.resolve("bin").resolve(windows ? "java.exe" : "java").toString();
    }

    /** Runs the released jar as a user would: {@code java -jar robocode-api-bridge-<version>.jar ...}. */
    static Result bridge(Path cwd, String... args) throws Exception {
        return bridgeJar(JAR, cwd, args);
    }

    /** Runs a given copy of the released jar, for example one placed in a directory whose path contains spaces. */
    static Result bridgeJar(Path jar, Path cwd, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(productJava(), "-jar", jar.toString()));
        command.addAll(Arrays.asList(args));
        return command(cwd, Map.of("JAVA_HOME", PRODUCT_JAVA_HOME.toString()), command.toArray(new String[0]));
    }

    static Path robotJar(Path directory, String name, String data, String teamMembers) throws Exception {
        Files.createDirectories(directory);
        Path compile = Files.createTempDirectory(directory.getParent(), "fixture-compile-");
        try {
            Path source = compile.resolve("sample/Bot.java");
            Files.createDirectories(source.getParent());
            Files.writeString(source, "package sample; public class Bot extends robocode.Robot {"
                    + " static { if (Boolean.getBoolean(\"bridge.probe\")) { System.err.println(\"BRIDGE_PROBE_LOADED\");"
                    + " throw new IllegalStateException(\"fixture stops before network\"); } }"
                    + " public void run() { while(true) { ahead(50); turnRight(90); } } }");
            ByteArrayOutputStream errors = new ByteArrayOutputStream();
            int result = ToolProvider.getSystemJavaCompiler().run(null, errors, errors, "--release", "11", "-cp", RUNTIME_JAR.toString(), "-d", compile.toString(), source.toString());
            if (result != 0) throw new IOException("Fixture compilation failed: " + errors.toString(StandardCharsets.UTF_8));
            Path jar = directory.resolve(name);
            try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar))) {
                entry(output, "sample/Bot.class", Files.readAllBytes(compile.resolve("sample/Bot.class")));
                entry(output, "sample/Bot.properties", "robot.classname=sample.Bot\nrobot.version=1.0\nrobot.author.name=Bridge tests\n".getBytes(StandardCharsets.UTF_8));
                entry(output, "sample/Bot.data/learning.txt", data.getBytes(StandardCharsets.UTF_8));
                if (teamMembers != null) entry(output, "sample/FixtureTeam.team", ("team.members=" + teamMembers + "\nteam.description=Fixture team\nteam.version=1.0\n").getBytes(StandardCharsets.UTF_8));
            }
            return jar;
        } finally { BridgeFiles.removeTree(compile); }
    }

    static void entry(JarOutputStream output, String name, byte[] bytes) throws IOException {
        JarEntry entry = new JarEntry(name);
        entry.setTimeLocal(java.time.LocalDateTime.of(1980, 1, 1, 0, 0));
        output.putNextEntry(entry);
        output.write(bytes);
        output.closeEntry();
    }

    static BotRootImporter importer(Path output) throws IOException {
        return importer(runtime(), output);
    }

    static BotRootImporter importer(BundledRuntime runtime, Path output) throws IOException {
        PrintStream sink = new PrintStream(new ByteArrayOutputStream());
        return new BotRootImporter(runtime, null, output, sink, sink);
    }

    static Map<String, String> snapshot(Path root) throws IOException {
        Map<String, String> result = new TreeMap<>();
        try (var paths = Files.walk(root)) {
            for (Path path : (Iterable<Path>) paths.filter(Files::isRegularFile)::iterator) result.put(root.relativize(path).toString(), BridgeFiles.sha256(path));
        }
        return result;
    }

    /** Runs a generated bot's boot script far enough to prove the robot class loads from the generated classpath. */
    static Result launchGeneratedBot(Path cwd, Path botDir) throws Exception {
        boolean windows = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
        Path script = botDir.resolve(botDir.getFileName() + (windows ? ".cmd" : ".sh"));
        Map<String, String> environment = new HashMap<>();
        environment.put("JAVA_HOME", PRODUCT_JAVA_HOME.toString());
        environment.put("JAVA_TOOL_OPTIONS", "-Dbridge.probe=true");
        String[] command = windows ? new String[]{"cmd.exe", "/d", "/c", "call", script.toString()} : new String[]{"sh", script.toString()};
        return command(cwd, environment, command);
    }

    static Result command(Path cwd, Map<String, String> environment, String... command) throws Exception {
        Path log = Files.createTempFile(cwd, "command-", ".log");
        ProcessBuilder builder = new ProcessBuilder(command).directory(cwd.toFile()).redirectErrorStream(true).redirectOutput(log.toFile());
        builder.environment().remove("CLASSPATH");
        builder.environment().remove("JAVA_TOOL_OPTIONS");
        builder.environment().remove("JDK_JAVA_OPTIONS");
        // Windows variable names are case-insensitive, but a POSIX shell can hand them on in another case;
        // remove every spelling so the value given here is the one the command sees.
        builder.environment().keySet().removeIf(key -> environment.keySet().stream().anyMatch(key::equalsIgnoreCase));
        builder.environment().putAll(environment);
        Process process = builder.start();
        if (!process.waitFor(120, TimeUnit.SECONDS)) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            throw new IOException("Command timed out: " + Arrays.toString(command));
        }
        String output = Files.readString(log);
        Files.delete(log);
        return new Result(process.exitValue(), output);
    }

    /** Runs a command with standard output and standard error kept apart, as a program driving the bridge reads them. */
    static Split split(Path cwd, Map<String, String> environment, String... command) throws Exception {
        Path stdout = Files.createTempFile(cwd, "stdout-", ".log");
        Path stderr = Files.createTempFile(cwd, "stderr-", ".log");
        ProcessBuilder builder = new ProcessBuilder(command).directory(cwd.toFile())
                .redirectOutput(stdout.toFile()).redirectError(stderr.toFile()).redirectInput(ProcessBuilder.Redirect.PIPE);
        builder.environment().remove("CLASSPATH");
        builder.environment().remove("JAVA_TOOL_OPTIONS");
        builder.environment().remove("JDK_JAVA_OPTIONS");
        // Windows variable names are case-insensitive, but a POSIX shell can hand them on in another case;
        // remove every spelling so the value given here is the one the command sees.
        builder.environment().keySet().removeIf(key -> environment.keySet().stream().anyMatch(key::equalsIgnoreCase));
        builder.environment().putAll(environment);
        Process process = builder.start();
        process.getOutputStream().close();
        if (!process.waitFor(120, TimeUnit.SECONDS)) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly();
            throw new IOException("Command timed out: " + Arrays.toString(command));
        }
        // Standard output must be strict UTF-8 (the document is ASCII); progress for people is in the console's own encoding.
        Split result = new Split(process.exitValue(), Files.readString(stdout), new String(Files.readAllBytes(stderr), java.nio.charset.Charset.defaultCharset()));
        Files.delete(stdout);
        Files.delete(stderr);
        return result;
    }

    /** Runs the released jar with standard output and standard error kept apart. */
    static Split bridgeSplit(Path cwd, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(productJava(), "-jar", JAR.toString()));
        command.addAll(Arrays.asList(args));
        return split(cwd, Map.of("JAVA_HOME", PRODUCT_JAVA_HOME.toString()), command.toArray(new String[0]));
    }

    static final class Split {
        final int code;
        final String stdout;
        final String stderr;
        Split(int code, String stdout, String stderr) { this.code = code; this.stdout = stdout; this.stderr = stderr; }

        /** Standard output as exactly one JSON object; anything else fails the test. */
        Map<String, Object> document() {
            return JsonReader.object(JsonReader.read(stdout));
        }

        @Override public String toString() { return "exit " + code + "\nstdout:\n" + stdout + "\nstderr:\n" + stderr; }
    }

    static final class Result {
        final int code;
        final String text;
        Result(int code, String text) { this.code = code; this.text = text; }
    }
}
