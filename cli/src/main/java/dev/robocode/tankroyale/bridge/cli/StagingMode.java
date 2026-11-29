package dev.robocode.tankroyale.bridge.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.zip.ZipFile;

/**
 * Wraps the robot jars of a caller-owned directory in place, with generated bot directories beside the jars and the
 * libraries in its {@code lib} directory. The compatibility harness and the conformance tests use this to stage one
 * robot at a time and, for development conformance, to install a locally built runtime or Bot API instead of the
 * embedded ones. Unlike a managed bot root, the directory and everything in it belong to the caller.
 */
final class StagingMode {
    private StagingMode() { }

    static int wrap(Path directory, BundledRuntime runtime, Path runtimeJar, Path botApiJar,
                    PrintStream out, PrintStream err) throws IOException {
        if (!Files.isDirectory(directory)) throw new IOException("Staging directory does not exist: " + directory);
        requireJar(runtimeJar, "--runtime-jar");
        requireJar(botApiJar, "--bot-api-jar");

        List<Path> jars = list(directory, ".jar");
        List<Path> classes = list(directory, ".class");
        if (jars.isEmpty() && classes.isEmpty()) throw new IOException("No robot jars or classes found in " + directory);

        installLibraries(directory.resolve("lib"), runtime, runtimeJar, botApiJar);

        int failures = 0;
        for (Path jar : jars) {
            try {
                RobotWrapper.processJarStrict(jar);
                out.println("WRAPPED " + jar);
            } catch (IOException | RuntimeException failure) {
                failures++;
                err.println("FAILED " + jar + ": " + failure.getMessage());
            }
        }
        for (Path classFile : classes) RobotWrapper.processClass(classFile);
        out.println("Wrapped " + (jars.size() - failures) + ", failed " + failures + " jar(s) in " + directory);
        return failures == 0 ? 0 : 1;
    }

    /** Replaces the staging directory's libraries, so a library from an earlier run can never shadow this one. */
    private static void installLibraries(Path lib, BundledRuntime runtime, Path runtimeJar, Path botApiJar) throws IOException {
        BridgeFiles.removeTree(lib);
        Files.createDirectories(lib);
        for (String name : runtime.jarNames()) {
            boolean isBotApi = name.startsWith("robocode-tankroyale-bot-api-");
            Path supplied = isBotApi ? botApiJar : runtimeJar;
            if (supplied != null) {
                Files.copy(supplied, lib.resolve(supplied.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            } else {
                runtime.extract(name, lib.resolve(name));
            }
        }
    }

    private static void requireJar(Path jar, String option) throws IOException {
        if (jar == null) return;
        if (!Files.isRegularFile(jar) || !jar.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) {
            throw new IOException(option + " must name an existing jar file: " + jar);
        }
        try (ZipFile ignored = new ZipFile(jar.toFile())) {
            // Opening it proves it is a readable jar rather than an arbitrary file with a .jar name.
        } catch (IOException notAJar) {
            throw new IOException(option + " is not a readable jar file: " + jar, notAJar);
        }
    }

    private static List<Path> list(Path directory, String extension) throws IOException {
        try (var stream = Files.list(directory)) {
            return stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(extension))
                    .sorted()
                    .collect(Collectors.toList());
        }
    }
}
