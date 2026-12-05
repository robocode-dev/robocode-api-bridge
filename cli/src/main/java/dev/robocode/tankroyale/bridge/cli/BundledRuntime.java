package dev.robocode.tankroyale.bridge.cli;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Properties;

/**
 * The release metadata and the libraries this command installs into generated bot roots: the bridge runtime and the
 * Tank Royale Bot API, carried inside the command's own jar as unmodified jar resources.
 */
final class BundledRuntime {
    private static final String RESOURCES = "/dev/robocode/tankroyale/bridge/cli/";

    private final byte[] metadataBytes;
    private final Properties metadata = new Properties();
    private final List<String> jarNames;

    private BundledRuntime(byte[] metadataBytes) throws IOException {
        this.metadataBytes = metadataBytes;
        metadata.load(new java.io.ByteArrayInputStream(metadataBytes));
        int count;
        try { count = Integer.parseInt(metadata.getProperty("runtime.count", "0")); }
        catch (NumberFormatException invalid) { throw new BridgeException("damaged-package", "Invalid bridge metadata. " + REINSTALL, invalid); }
        if (count != 2) throw new BridgeException("damaged-package", "The bridge metadata does not list its runtime libraries. " + REINSTALL);
        List<String> names = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            String name = metadata.getProperty("runtime." + i);
            if (name == null || !name.endsWith(".jar") || name.contains("/") || name.contains("\\")) {
                throw new BridgeException("damaged-package", "Invalid runtime library name in the bridge metadata. " + REINSTALL);
            }
            names.add(name);
        }
        this.jarNames = Collections.unmodifiableList(names);
    }

    static final String REINSTALL = "Download the bridge jar again.";

    static BundledRuntime load() throws IOException {
        try (InputStream input = BundledRuntime.class.getResourceAsStream(RESOURCES + "bridge.properties")) {
            if (input == null) throw new BridgeException("damaged-package", "The bridge metadata is missing from the command's jar. " + REINSTALL);
            return new BundledRuntime(input.readAllBytes());
        }
    }

    /** The same libraries under changed metadata, as a later release with identical libraries would carry them. */
    BundledRuntime withProperty(String key, String value) throws IOException {
        Properties changed = new Properties();
        changed.putAll(metadata);
        changed.setProperty(key, value);
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        changed.store(bytes, null);
        return new BundledRuntime(bytes.toByteArray());
    }

    String property(String key, String fallback) {
        return metadata.getProperty(key, fallback);
    }

    /** Identifies the exact libraries and metadata, so a reimport can tell whether a bot was made by this release. */
    String fingerprint() {
        return BridgeFiles.sha256(metadataBytes);
    }

    List<String> jarNames() {
        return jarNames;
    }

    String sha256(String jarName) {
        return metadata.getProperty("sha256." + jarName);
    }

    /** Writes one embedded library to a file, refusing it if its bytes differ from what the release recorded. */
    void extract(String jarName, Path target) throws IOException {
        try (InputStream input = BundledRuntime.class.getResourceAsStream(RESOURCES + "runtime/" + jarName)) {
            if (input == null) throw new BridgeException("damaged-package", "Embedded library is missing: " + jarName + ". " + REINSTALL);
            byte[] bytes = input.readAllBytes();
            if (!BridgeFiles.sha256(bytes).equals(sha256(jarName))) {
                throw new BridgeException("damaged-package", "Embedded library is changed: " + jarName + ". " + REINSTALL);
            }
            Files.write(target, bytes);
        }
    }

    /** The version and compatibility document of the machine interface (PKG-009). */
    java.util.Map<String, Object> versionDocument() {
        java.util.Map<String, Object> bridge = new java.util.LinkedHashMap<>();
        bridge.put("version", property("version", "development"));
        bridge.put("revision", property("revision", "unrecorded"));
        bridge.put("uncommittedChanges", "true".equals(property("revision.dirty", "false")));
        java.util.Map<String, Object> botApi = new java.util.LinkedHashMap<>();
        botApi.put("version", property("botApi.version", "unknown"));
        botApi.put("locallyBuilt", "true".equals(property("botApi.overridden", "false")));
        java.util.Map<String, Object> tankRoyale = new java.util.LinkedHashMap<>();
        tankRoyale.put("minimum", property("tankRoyale.minimum", "unknown"));
        tankRoyale.put("compatibleMajor", property("tankRoyale.major", "1"));
        java.util.Map<String, Object> java = new java.util.LinkedHashMap<>();
        java.put("minimum", property("java.minimum", "11"));
        java.put("requiresCompiler", true);
        java.util.Map<String, Object> document = new java.util.LinkedHashMap<>();
        document.put("format", Json.FORMAT);
        document.put("kind", "version");
        document.put("bridge", bridge);
        document.put("botApi", botApi);
        document.put("tankRoyale", tankRoyale);
        document.put("java", java);
        return document;
    }

    String versionText() {
        return "Robocode API bridge " + property("version", "development") + "\n"
                + "Source revision: " + property("revision", "unrecorded")
                + ("true".equals(property("revision.dirty", "false")) ? " (with uncommitted changes)" : "") + "\n"
                + "Tank Royale Bot API: " + property("botApi.version", "unknown")
                + ("true".equals(property("botApi.overridden", "false")) ? " (locally built)" : "") + "\n"
                + "Tank Royale minimum: " + property("tankRoyale.minimum", "unknown")
                + "; compatible major: " + property("tankRoyale.major", "1") + "\n"
                + "Java minimum: JDK " + property("java.minimum", "11");
    }

    @Override
    public String toString() {
        return new String(metadataBytes, StandardCharsets.ISO_8859_1);
    }
}
