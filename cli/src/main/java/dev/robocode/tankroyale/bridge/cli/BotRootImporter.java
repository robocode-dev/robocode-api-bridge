package dev.robocode.tankroyale.bridge.cli;

import java.io.IOException;
import java.io.PrintStream;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

final class BotRootImporter {
    static final String STATE = ".bridge-state.properties";
    private final BundledRuntime runtime;
    private final Path ownJar;
    private final Path output;
    private final PrintStream out;
    private final PrintStream err;
    private Properties state;
    private final List<Map<String, Object>> results = new ArrayList<>();

    /** Each unique jar's result of the last import, for the machine interface. */
    List<Map<String, Object>> results() {
        return results;
    }

    BotRootImporter(BundledRuntime runtime, Path ownJar, Path output, PrintStream out, PrintStream err) throws IOException {
        this.runtime = runtime;
        this.ownJar = ownJar == null ? null : BridgeFiles.canonical(ownJar);
        BridgeFiles.rejectLinks(output);
        this.output = BridgeFiles.canonical(output);
        this.out = out;
        this.err = err;
    }

    static Properties loadState(Path output) throws IOException {
        Path path = output.resolve(STATE);
        BridgeFiles.rejectLinks(path);
        Properties state = BridgeFiles.load(path);
        if (Files.exists(path) && !"1".equals(state.getProperty("format"))) {
            throw new IOException("Unknown bridge state format in " + path + ". Choose a new output directory.");
        }
        state.setProperty("format", "1");
        return state;
    }

    int importSources(List<Path> sources) throws IOException {
        for (Path source : sources) {
            Path root = BridgeFiles.canonical(source);
            if (output.startsWith(root) || root.startsWith(output)) {
                throw new IOException("Source and output must be separate, non-overlapping directories: " + root + " and " + output);
            }
            if (ownJar != null && ownJar.startsWith(output)) {
                throw new IOException("Output must not contain the bridge jar itself: " + ownJar);
            }
        }
        Map<String, Path> jars = findJars(sources);
        if (jars.isEmpty()) throw new BridgeException("no-robot-jars", "No robot jars found in " + sources);
        Files.createDirectories(output);
        Path lockPath = BridgeFiles.child(output, ".bridge.lock");
        try (FileChannel channel = FileChannel.open(lockPath, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             var lock = channel.tryLock()) {
            if (lock == null) throw new BridgeException("output-busy", "Another bridge process is updating " + output);
            state = loadState(output);
            // Validate all persisted managed paths before any mutation.
            for (String key : state.stringPropertyNames()) {
                if (key.startsWith("owner.")) BridgeFiles.child(output, key.substring(6));
            }
            String fingerprint = runtime.fingerprint();
            installRuntime();
            int imported = 0;
            int reused = 0;
            int failures = 0;
            for (Map.Entry<String, Path> jar : jars.entrySet()) {
                Map<String, Object> result = new LinkedHashMap<>();
                result.put("path", jar.getValue());
                result.put("sha256", jar.getKey());
                try {
                    boolean fresh = importJar(jar.getValue(), jar.getKey(), fingerprint);
                    if (fresh) imported++;
                    else reused++;
                    result.put("status", fresh ? "imported" : "reused");
                    result.put("bots", botDirectories(lines(state.getProperty("jar." + jar.getKey() + ".files", ""))));
                } catch (IOException | RuntimeException failure) {
                    failures++;
                    err.println("FAILED " + jar.getValue() + ": " + failure.getMessage());
                    result.put("status", "failed");
                    result.put("bots", List.of());
                    result.put("error", failure.getMessage() != null ? failure.getMessage() : failure.getClass().getSimpleName());
                }
                results.add(result);
            }
            state.setProperty("source.count", Integer.toString(sources.size()));
            for (int i = 0; i < sources.size(); i++) state.setProperty("source." + i, sources.get(i).toString());
            BridgeFiles.save(output.resolve(STATE), state);
            out.println("Imported " + imported + ", reused " + reused + ", failed " + failures + " unique jar(s).");
            return failures;
        }
    }

    static Map<String, Path> findJars(List<Path> sources) throws IOException {
        List<Path> files = new ArrayList<>();
        for (Path source : sources) {
            Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
                @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (!dir.equals(source)) {
                        try { BridgeFiles.rejectLinks(dir); }
                        catch (IOException redirected) { return FileVisitResult.SKIP_SUBTREE; }
                    }
                    String name = dir.getFileName().toString();
                    if (!dir.equals(source) && (name.startsWith(".") || name.endsWith(".data") || name.equals("lib")
                            || Files.exists(dir.resolve(RobotWrapper.JAVA_WRAPPER)))) return FileVisitResult.SKIP_SUBTREE;
                    return FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    if (attrs.isRegularFile() && file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".jar")) files.add(file);
                    return FileVisitResult.CONTINUE;
                }
            });
        }
        files.sort(Comparator.comparing(Path::toString));
        Map<String, Path> distinct = new LinkedHashMap<>();
        for (Path file : files) distinct.putIfAbsent(BridgeFiles.sha256(file), file);
        return distinct;
    }

    private void installRuntime() throws IOException {
        Path extracted = Files.createTempDirectory(output.getParent(), ".bridge-runtime-");
        try {
            installRuntime(extracted);
        } finally { BridgeFiles.removeTree(extracted); }
    }

    private void installRuntime(Path extracted) throws IOException {
        Map<String, Path> runtime = new TreeMap<>();
        for (String name : this.runtime.jarNames()) {
            Path jar = extracted.resolve(name);
            this.runtime.extract(name, jar);
            String relative = "lib/" + name;
            checkReplacement(relative, this.runtime.sha256(name));
            runtime.put(relative, jar);
        }
        Path lib = BridgeFiles.child(output, "lib");
        if (Files.isDirectory(lib)) {
            try (var paths = Files.list(lib)) {
                for (Path path : (Iterable<Path>) paths::iterator) {
                    String name = path.getFileName().toString();
                    String relative = "lib/" + name;
                    if ((name.startsWith("robocode-api-") || name.startsWith("robocode-tankroyale-bot-api-"))
                            && !runtime.containsKey(relative) && !state.containsKey("owner." + relative)) {
                        throw new IOException("Unmanaged bridge library conflicts with packaged runtime: " + path + ". Use a separate output directory.");
                    }
                }
            }
        }
        List<String> old = lines(state.getProperty("runtime.files", ""));
        for (Map.Entry<String, Path> item : runtime.entrySet()) state.setProperty("owner." + item.getKey(), BridgeFiles.sha256(item.getValue()));
        BridgeFiles.save(output.resolve(STATE), state);
        for (Map.Entry<String, Path> item : runtime.entrySet()) replace(item.getValue(), BridgeFiles.child(output, item.getKey()));
        for (String previous : old) if (!runtime.containsKey(previous)) removeOwned(previous);
        state.setProperty("runtime.files", String.join("\n", runtime.keySet()));
        BridgeFiles.save(output.resolve(STATE), state);
    }

    private boolean importJar(Path source, String hash, String fingerprint) throws IOException {
        String key = "jar." + hash;
        List<String> previous = lines(state.getProperty(key + ".files", ""));
        if (fingerprint.equals(state.getProperty(key + ".package")) && intact(previous)) {
            out.println("REUSED " + source);
            return false;
        }
        Path stage = Files.createTempDirectory(output.getParent(), ".bridge-stage-");
        try {
            Path stagedJar = stage.resolve(hash + ".jar");
            Files.copy(source, stagedJar);
            if (!hash.equals(BridgeFiles.sha256(stagedJar))) throw new IOException("Source changed while being copied; retry the import");
            RobotWrapper.processJarStrict(stagedJar);
            List<Path> generated;
            try (var paths = Files.walk(stage)) {
                generated = paths.filter(Files::isRegularFile).sorted().collect(java.util.stream.Collectors.toList());
            }
            List<String> owned = new ArrayList<>();
            Set<String> identities = new TreeSet<>();
            try (var paths = Files.list(stage)) {
                for (Path dir : (Iterable<Path>) paths.filter(Files::isDirectory)::iterator) {
                    String name = dir.getFileName().toString();
                    BridgeFiles.safeSegment(name);
                    if (name.equalsIgnoreCase("lib")) throw new IOException("Robot identity conflicts with the runtime library directory");
                    String identity = name.toLowerCase(Locale.ROOT);
                    if (!identities.add(identity)) throw new IOException("Conflicting case-insensitive robot identity: " + name);
                    String existing = state.getProperty("bot." + identity);
                    if (existing != null && !existing.equals(hash)) throw new IOException("Conflicting robot identity: " + name + " belongs to another jar");
                    if (existing == null && Files.exists(BridgeFiles.child(output, name))) {
                        throw new IOException("Unmanaged bot directory already exists: " + name);
                    }
                }
            }
            for (Path file : generated) {
                String relative = stage.relativize(file).toString().replace('\\', '/');
                BridgeFiles.child(output, relative);
                if (!BridgeFiles.dataFile(relative)) {
                    checkReplacement(relative, BridgeFiles.sha256(file));
                    owned.add(relative);
                }
            }
            // Persist ownership before writes so an interrupted merge can be repaired on rerun.
            for (String identity : identities) state.setProperty("bot." + identity, hash);
            for (String relative : owned) state.setProperty("owner." + relative, BridgeFiles.sha256(stage.resolve(relative)));
            state.remove(key + ".package");
            Set<String> pendingFiles = new LinkedHashSet<>(previous);
            pendingFiles.addAll(owned);
            state.setProperty(key + ".files", String.join("\n", pendingFiles));
            BridgeFiles.save(output.resolve(STATE), state);
            for (Path file : generated) {
                String relative = stage.relativize(file).toString().replace('\\', '/');
                Path target = BridgeFiles.child(output, relative);
                if (!BridgeFiles.dataFile(relative) || !Files.exists(target)) replace(file, target);
            }
            for (String old : previous) if (!owned.contains(old)) removeOwned(old);
            state.setProperty(key + ".files", String.join("\n", owned));
            state.setProperty(key + ".package", fingerprint);
            state.setProperty(key + ".source", source.toString());
            BridgeFiles.save(output.resolve(STATE), state);
            out.println("IMPORTED " + source);
            return true;
        } finally { BridgeFiles.removeTree(stage); }
    }

    private boolean intact(List<String> files) throws IOException {
        if (files.isEmpty()) return false;
        for (String file : files) {
            Path path = BridgeFiles.child(output, file);
            if (!Files.isRegularFile(path) || !BridgeFiles.sha256(path).equals(state.getProperty("owner." + file))) return false;
        }
        return true;
    }

    private void checkReplacement(String relative, String expected) throws IOException {
        Path target = BridgeFiles.child(output, relative);
        if (Files.exists(target) && !state.containsKey("owner." + relative)
                && (!Files.isRegularFile(target) || !expected.equals(BridgeFiles.sha256(target)))) {
            throw new IOException("Refusing to replace an unmanaged file: " + target);
        }
    }

    private void removeOwned(String relative) throws IOException {
        if (BridgeFiles.dataFile(relative)) throw new IOException("State cannot own learned data: " + relative);
        Path target = BridgeFiles.child(output, relative);
        String expected = state.getProperty("owner." + relative);
        if (expected == null) throw new IOException("State does not own obsolete file: " + relative);
        if (Files.exists(target) && !expected.equals(BridgeFiles.sha256(target))) {
            throw new IOException("Obsolete managed file was changed; preserve it elsewhere before retrying: " + target);
        }
        Files.deleteIfExists(target);
        state.remove("owner." + relative);
    }

    /** The bot directories, the first path segments of a jar's owned files, in order. */
    private static List<String> botDirectories(List<String> files) {
        Set<String> directories = new TreeSet<>();
        for (String file : files) {
            int slash = file.indexOf('/');
            if (slash > 0) directories.add(file.substring(0, slash));
        }
        return new ArrayList<>(directories);
    }

    private static List<String> lines(String value) {
        return value.isEmpty() ? List.of() : Arrays.asList(value.split("\n"));
    }

    private static void replace(Path source, Path target) throws IOException {
        BridgeFiles.rejectLinks(target);
        Files.createDirectories(target.getParent());
        Path temp = Files.createTempFile(target.getParent(), ".bridge-copy-", ".tmp");
        try {
            Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING);
            BridgeFiles.move(temp, target);
            if (target.toString().endsWith(".sh")) target.toFile().setExecutable(true);
        } finally { Files.deleteIfExists(temp); }
    }
}
