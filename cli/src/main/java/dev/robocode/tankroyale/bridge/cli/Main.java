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
        boolean json = jsonRequested(args);
        // With --json, standard output carries exactly one JSON document and people's text goes to standard error.
        PrintStream human = json ? err : out;
        // The robot wrapper prints its transformations to System.out; keep them off the JSON channel too.
        PrintStream systemOut = System.out;
        if (json) System.setOut(err);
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
                        if (json) throw new IllegalArgumentException("--help is not part of the --json interface");
                        human.println(usage());
                        return 0;
                    case "--json":
                        break;
                    case "--version":
                        if (json) out.println(Json.write(BundledRuntime.load().versionDocument()));
                        else out.println(BundledRuntime.load().versionText());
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
            if (staging != null && json) throw new IllegalArgumentException("--json is not supported with --staging");
            requireJdk();
            BundledRuntime runtime = BundledRuntime.load();
            if (staging != null) return StagingMode.wrap(staging, runtime, runtimeJar, botApiJar, out, err);
            return importToBotRoot(source, output, runtime, json, out, human, err);
        } catch (IllegalArgumentException invalid) {
            err.println("robocode-api-bridge: " + describe(invalid) + ". Use --help for usage.");
            if (json) out.println(Json.write(error(invalid instanceof SourceRequiredException ? "source-required" : "invalid-arguments", describe(invalid))));
            return 2;
        } catch (Exception failure) {
            err.println("robocode-api-bridge: " + describe(failure));
            if (json) out.println(Json.write(error(failure instanceof BridgeException ? ((BridgeException) failure).code : "failed", describe(failure))));
            return 1;
        } catch (Error fatal) {
            // A program still gets its one document when the JVM reports an error, such as a robot jar whose
            // transformation overflows the stack; without --json the error propagates as before.
            if (!json) throw fatal;
            fatal.printStackTrace(err);
            out.println(Json.write(error("failed", describe(fatal))));
            return 1;
        } finally {
            if (json) System.setOut(systemOut);
        }
    }

    /** A failure's message, or its type when it has none, so no report says only "null". */
    private static String describe(Throwable failure) {
        return failure.getMessage() != null ? failure.getMessage() : failure.getClass().getSimpleName();
    }

    /**
     * Whether {@code --json} is given as a flag, not as the value of an option such as {@code --output}.
     * The machine interface redirects System.out for the whole process, so {@link #run} serves one call at a time.
     */
    static boolean jsonRequested(String[] args) {
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--json": return true;
                case "--output": case "--staging": case "--runtime-jar": case "--bot-api-jar": i++; break;
                default: break;
            }
        }
        return false;
    }

    /** A failure document of the machine interface (PKG-010). */
    private static java.util.Map<String, Object> error(String code, String message) {
        java.util.Map<String, Object> error = new java.util.LinkedHashMap<>();
        error.put("code", code);
        error.put("message", message);
        java.util.Map<String, Object> document = new java.util.LinkedHashMap<>();
        document.put("format", Json.FORMAT);
        document.put("kind", "error");
        document.put("error", error);
        return document;
    }

    private static int importToBotRoot(Path source, Path output, BundledRuntime runtime, boolean json, PrintStream out, PrintStream human,
                                       PrintStream err) throws Exception {
        BridgeFiles.rejectLinks(output);
        output = BridgeFiles.canonical(output);
        Properties state = BotRootImporter.loadState(output);
        List<Path> roots;
        if (source != null) roots = SourceDiscovery.resolve(source);
        else {
            roots = SourceDiscovery.remembered(state);
            if (roots.isEmpty()) {
                List<Path> candidates = SourceDiscovery.candidates(Path.of(""), Path.of(System.getProperty("user.home")), System.getenv("SystemDrive"));
                Console console = consoleSource(json, System::console).get();
                Path chosen = SourceDiscovery.selectCandidate(candidates, console == null ? null : () -> {
                    for (int i = 0; i < candidates.size(); i++) human.println((i + 1) + ": " + candidates.get(i));
                    return console.readLine("Robot directory or Classic installation%s: ", candidates.isEmpty() ? "" : " (or candidate number)");
                });
                if (candidates.size() == 1) human.println("Found robot source: " + chosen);
                roots = SourceDiscovery.resolve(chosen);
            }
        }
        human.println("Robot sources: " + roots);
        human.println("Tank Royale bot root: " + output);
        BotRootImporter importer = new BotRootImporter(runtime, ownJar(), output, human, err);
        int failures = importer.importSources(roots);
        human.println("In Tank Royale: Config > Bot Root Directories > Add: " + output);
        if (json) {
            java.util.Map<String, Object> document = new java.util.LinkedHashMap<>();
            document.put("format", Json.FORMAT);
            document.put("kind", "import");
            document.put("outcome", failures == 0 ? "success" : "failed-jars");
            document.put("botRoot", output);
            document.put("sources", new java.util.ArrayList<>(roots));
            document.put("jars", importer.results());
            out.println(Json.write(document));
        }
        return failures == 0 ? 0 : 1;
    }

    /**
     * Generated bots start Wrapper.java as Java source, which needs the compiler that only a JDK supplies. A Java
     * runtime without it can start this command, so the command checks for the compiler module before it generates
     * anything, as the earlier launch scripts did. The check must not load javax.tools, which a stripped runtime lacks.
     */
    private static void requireJdk() throws IOException {
        if (ModuleLayer.boot().findModule("jdk.compiler").isEmpty()) {
            throw new BridgeException("missing-jdk", "A full JDK 11 or newer is required, because generated bots start Wrapper.java as Java source. "
                    + "This Java has no compiler (jdk.compiler): " + System.getProperty("java.home")
                    + ". Install a JDK and run the bridge with it, or set JAVA_HOME and PATH to it.");
        }
    }

    /**
     * Where discovery may get a console to ask the person from. The machine interface never prompts, so with
     * {@code --json} the system console is not even asked for: an ambiguous discovery reports that a source is required.
     */
    static java.util.function.Supplier<Console> consoleSource(boolean json, java.util.function.Supplier<Console> system) {
        return json ? () -> null : system;
    }

    /** The command's own jar, which must stay outside the bot root it generates. Absent when run from classes. */
    static Path ownJar() throws Exception {
        Path code = Path.of(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return Files.isRegularFile(code) ? code : null;
    }

    private static String value(String[] args, int index, String message) {
        if (index >= args.length || args[index].startsWith("--")) throw new IllegalArgumentException(message);
        return args[index];
    }

    static String usage() {
        return "Usage: java -jar robocode-api-bridge.jar [<robot-directory-or-classic-home>] [--output <bot-directory>] [--json]\n"
                + "       java -jar robocode-api-bridge.jar --version [--json]\n"
                + "       java -jar robocode-api-bridge.jar --staging <directory> [--runtime-jar <jar>] [--bot-api-jar <jar>]\n"
                + "\n"
                + "Wraps Classic Robocode robot jars as Robocode Tank Royale bots in a separate bot directory.\n"
                + "The default bot directory is RobocodeBridge/bots in your home directory.\n"
                + "--staging wraps the jars of a directory in place, for compatibility testing; --runtime-jar and\n"
                + "--bot-api-jar replace the embedded libraries there, for example with a locally built Bot API.\n"
                + "--json writes one JSON document for programs to standard output and progress to standard error;\n"
                + "it never prompts.\n"
                + "\n"
                + "Requires a full JDK 11 or newer. Classic Robocode is not required.\n"
                + "Guide: " + GUIDE;
    }
}
