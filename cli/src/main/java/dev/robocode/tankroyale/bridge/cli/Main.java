package dev.robocode.tankroyale.bridge.cli;

import java.io.Console;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** The bridge's command line: wraps Classic Robocode robot jars as Robocode Tank Royale bots. */
public final class Main {
    static final String GUIDE = "https://github.com/robocode-dev/robocode-api-bridge/blob/main/guide/README.md";

    private Main() { }

    public static void main(String[] args) {
        System.exit(run(args, System.out, System.err));
    }

    static int run(String[] args, PrintStream out, PrintStream err) {
        try {
            Path source = null;
            Path output = Path.of(System.getProperty("user.home"), "RobocodeBridge", "bots");
            boolean outputGiven = false;
            Path staging = null;
            Path runtimeJar = null;
            Path botApiJar = null;
            for (int i = 0; i < args.length; i++) {
                switch (args[i]) {
                    case "--help":
                        out.println(usage());
                        return 0;
                    case "--version":
                        out.println(BundledRuntime.load().versionText());
                        return 0;
                    case "--output":
                        output = Path.of(value(args, ++i, "--output requires a directory"));
                        outputGiven = true;
                        break;
                    case "--staging":
                        staging = Path.of(value(args, ++i, "--staging requires a directory"));
                        break;
                    case "--runtime-jar":
                        runtimeJar = Path.of(value(args, ++i, "--runtime-jar requires a jar file"));
                        break;
                    case "--bot-api-jar":
                        botApiJar = Path.of(value(args, ++i, "--bot-api-jar requires a jar file"));
                        break;
                    default:
                        if (args[i].startsWith("--") || source != null) throw new IllegalArgumentException("Unexpected argument: " + args[i]);
                        source = Path.of(args[i]);
                }
            }
            if (staging != null && (source != null || outputGiven)) {
                throw new IllegalArgumentException("--staging cannot be combined with a robot source or --output");
            }
            if (staging == null && (runtimeJar != null || botApiJar != null)) {
                throw new IllegalArgumentException("--runtime-jar and --bot-api-jar are only used with --staging");
            }
            requireJdk();
            BundledRuntime runtime = BundledRuntime.load();
            if (staging != null) return StagingMode.wrap(staging, runtime, runtimeJar, botApiJar, out, err);
            return importToBotRoot(source, output, runtime, out, err);
        } catch (IllegalArgumentException invalid) {
            err.println("robocode-api-bridge: " + invalid.getMessage() + ". Use --help for usage.");
            return 2;
        } catch (Exception failure) {
            err.println("robocode-api-bridge: " + failure.getMessage());
            return 1;
        }
    }

    private static int importToBotRoot(Path source, Path output, BundledRuntime runtime, PrintStream out, PrintStream err) throws Exception {
        BridgeFiles.rejectLinks(output);
        output = BridgeFiles.canonical(output);
        Properties state = BotRootImporter.loadState(output);
        List<Path> roots;
        if (source != null) roots = SourceDiscovery.resolve(source);
        else {
            roots = SourceDiscovery.remembered(state);
            if (roots.isEmpty()) {
                List<Path> candidates = SourceDiscovery.candidates(Path.of(""), Path.of(System.getProperty("user.home")), System.getenv("SystemDrive"));
                Console console = System.console();
                Path chosen = SourceDiscovery.selectCandidate(candidates, console == null ? null : () -> {
                    for (int i = 0; i < candidates.size(); i++) out.println((i + 1) + ": " + candidates.get(i));
                    return console.readLine("Robot directory or Classic installation%s: ", candidates.isEmpty() ? "" : " (or candidate number)");
                });
                if (candidates.size() == 1) out.println("Found robot source: " + chosen);
                roots = SourceDiscovery.resolve(chosen);
            }
        }
        out.println("Robot sources: " + roots);
        out.println("Tank Royale bot root: " + output);
        int failures = new BotRootImporter(runtime, ownJar(), output, out, err).importSources(roots);
        out.println("In Tank Royale: Config > Bot Root Directories > Add: " + output);
        return failures == 0 ? 0 : 1;
    }

    /**
     * Generated bots start Wrapper.java as Java source, which needs the compiler that only a JDK supplies. A Java
     * runtime without it can start this command, so the command checks for the compiler module before it generates
     * anything, as the earlier launch scripts did. The check must not load javax.tools, which a stripped runtime lacks.
     */
    private static void requireJdk() throws IOException {
        if (ModuleLayer.boot().findModule("jdk.compiler").isEmpty()) {
            throw new IOException("A full JDK 11 or newer is required, because generated bots start Wrapper.java as Java source. "
                    + "This Java has no compiler (jdk.compiler): " + System.getProperty("java.home")
                    + ". Install a JDK and run the bridge with it, or set JAVA_HOME and PATH to it.");
        }
    }

    /** The command's own jar, which must stay outside the bot root it generates. Absent when run from classes. */
    static Path ownJar() throws Exception {
        Path code = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return Files.isRegularFile(code) ? code : null;
    }

    private static String value(String[] args, int index, String message) {
        if (index >= args.length) throw new IllegalArgumentException(message);
        return args[index];
    }

    static String usage() {
        return "Usage: java -jar robocode-api-bridge.jar [<robot-directory-or-classic-home>] [--output <bot-directory>]\n"
                + "       java -jar robocode-api-bridge.jar --version\n"
                + "       java -jar robocode-api-bridge.jar --staging <directory> [--runtime-jar <jar>] [--bot-api-jar <jar>]\n"
                + "\n"
                + "Wraps Classic Robocode robot jars as Robocode Tank Royale bots in a separate bot directory.\n"
                + "The default bot directory is RobocodeBridge/bots in your home directory.\n"
                + "--staging wraps the jars of a directory in place, for compatibility testing; --runtime-jar and\n"
                + "--bot-api-jar replace the embedded libraries there, for example with a locally built Bot API.\n"
                + "\n"
                + "Requires a full JDK 11 or newer. Classic Robocode is not required.\n"
                + "Guide: " + GUIDE;
    }
}
