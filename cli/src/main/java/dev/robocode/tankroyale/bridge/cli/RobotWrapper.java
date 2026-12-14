package dev.robocode.tankroyale.bridge.cli;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

import org.apache.bcel.classfile.ClassParser;

/** Generates a Tank Royale bot directory beside each Classic robot found in a robot jar or class file. */
final class RobotWrapper {

    // Keep generated metadata within Tank Royale BotInfo.MAX_AUTHOR_LENGTH.
    private static final int MAX_AUTHOR_LENGTH = 50;

    static final String JAVA_WRAPPER = "Wrapper.java";

    static Map<String, Path> processJar(Path jarPath) {
        try {
            return processJarInternal(jarPath, false, 0, new HashSet<>());
        } catch (Exception ex) {
            System.err.println("IO exception occurred when processing " + jarPath + ": " + ex.getMessage());
            return new HashMap<>();
        }
    }

    static Map<String, Path> processJarStrict(Path jarPath) throws IOException {
        Map<String, Path> bots = processJarInternal(jarPath, true, 0, new HashSet<>());
        if (bots.isEmpty()) {
            throw new IOException("No robot metadata found in " + jarPath.getFileName());
        }
        return bots;
    }

    private static Map<String, Path> processJarInternal(Path jarPath, boolean strict, int depth, Set<String> archiveClasses) throws IOException {
        if (depth > 8) {
            throw new IOException("Nested robot archives exceed eight levels");
        }
        Map<String, Path> classToBotDir = new HashMap<>();
            var jarFile = jarPath.toFile();
            // classname -> its bot directory, so a .team entry (processed after every .properties
            // entry) can name each member's already-created directory.

            try (var zipFile = new ZipFile(jarFile)) {
                var entries = zipFile.entries();
                while (entries.hasMoreElements()) {
                    var zipEntry = entries.nextElement();
                    var filename = zipEntry.getName();
                    if (filename.toLowerCase().endsWith(".jar")) {
                        Path nestedJar;
                        if (strict) {
                            byte[] bytes;
                            try (InputStream input = zipFile.getInputStream(zipEntry)) {
                                bytes = input.readAllBytes();
                            }
                            nestedJar = jarPath.getParent().resolve("nested-" + BridgeFiles.sha256(bytes) + ".jar");
                            Files.write(nestedJar, bytes);
                        } else {
                            nestedJar = stageNestedJar(jarPath, zipFile, zipEntry);
                        }
                        classToBotDir.putAll(processJarInternal(nestedJar, strict, depth + 1, archiveClasses));
                    } else if (filename.toLowerCase().endsWith(".properties")) {
                        var inputStream = zipFile.getInputStream(zipEntry);
                        var robotProps = processProperties(inputStream);
                        if (robotProps != null) {
                            resolveDuplicatePropertiesClassName(zipFile, filename, robotProps, classToBotDir);
                            if (strict) {
                                BridgeFiles.safeClassName(robotProps.classname);
                                if (robotProps.version != null) BridgeFiles.safeSegment(robotProps.version);
                                if (zipFile.getEntry(robotProps.classname.replace('.', '/') + ".class") == null) {
                                    throw new IOException("Robot class missing from archive: " + robotProps.classname);
                                }
                                if (!archiveClasses.add(robotProps.classname)) {
                                    throw new IOException("Ambiguous robot class across archive tree: " + robotProps.classname);
                                }
                            }
                            Path botDir = createBotDir(jarPath, jarFile.getName(), robotProps);
                            classToBotDir.put(robotProps.classname, botDir);

                            Files.copy(zipFile.getInputStream(zipEntry), botDir.resolve(robotProps.classname + ".properties"));
                            copyDataFiles(zipFile, robotProps, botDir);
                        }
                    }
                }
                entries = zipFile.entries();
                while (entries.hasMoreElements()) {
                    var zipEntry = entries.nextElement();
                    var filename = zipEntry.getName();
                    if (filename.toLowerCase().endsWith(".team")) {
                        var inputStream = zipFile.getInputStream(zipEntry);
                        processTeamInternal(jarPath, filename, inputStream, classToBotDir, strict);
                    }
                }
            }
        return classToBotDir;
    }

    /** Uses the properties entry's matching class when stale metadata collides with another member. */
    static void resolveDuplicatePropertiesClassName(ZipFile zipFile, String propertiesEntryName,
                                                     RobotProperties robotProps,
                                                     Map<String, Path> classToBotDir) {
        if (!classToBotDir.containsKey(robotProps.classname)) {
            return;
        }

        String entryClassName = propertiesEntryName
                .substring(0, propertiesEntryName.length() - ".properties".length())
                .replace('/', '.')
                .replace('\\', '.');
        String classEntryName = entryClassName.replace('.', '/') + ".class";
        if (!entryClassName.equals(robotProps.classname) && zipFile.getEntry(classEntryName) != null) {
            System.err.println("Duplicate robot.classname " + robotProps.classname
                    + " in " + propertiesEntryName + "; using matching class entry " + entryClassName);
            robotProps.classname = entryClassName;
        }
    }

    /** Stages a robot jar embedded in a classic team archive beside its generated bot directories. */
    static Path stageNestedJar(Path parentJar, ZipFile zipFile, ZipEntry zipEntry) throws IOException {
        Path nestedJar = Files.createTempFile(parentJar.getParent(),
                parentJar.getFileName().toString() + "-nested-", ".jar");
        try (InputStream inputStream = zipFile.getInputStream(zipEntry)) {
            Files.copy(inputStream, nestedJar, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        return nestedJar;
    }

    /**
     * Reads a classic .team descriptor (team.members: a comma-separated list of
     * "classname" or "classname version-tag" entries, duplicates allowed for repeated
     * members of the same class) and emits a Tank Royale team boot entry directory: a
     * <name>.json carrying "teamMembers", naming each member's independent bot directory
     * once per occurrence. The booter (not this wrapper) assigns the shared
     * TEAM_ID/TEAM_NAME/TEAM_VERSION when it boots the named member directories.
     */
    static void processTeam(Path jarPath, String teamEntryName, InputStream is, Map<String, Path> classToBotDir) throws IOException {
        processTeamInternal(jarPath, teamEntryName, is, classToBotDir, false);
    }

    private static void processTeamInternal(Path jarPath, String teamEntryName, InputStream is,
                                           Map<String, Path> classToBotDir, boolean strict) throws IOException {
        var props = new Properties();
        props.load(is);

        var membersProp = props.getProperty("team.members");
        if (membersProp == null || membersProp.isBlank()) {
            if (strict) throw new IOException("Team has no members: " + teamEntryName);
            return;
        }

        var teamBaseName = toBaseFilename(Path.of(teamEntryName));
        if (strict) BridgeFiles.safeSegment(teamBaseName);
        List<String> memberDirNames = new ArrayList<>();
        Set<String> usedMemberDirs = new HashSet<>();
        int occurrence = 0;
        for (String token : membersProp.split(",")) {
            token = token.trim();
            if (token.isEmpty()) {
                continue;
            }
            occurrence++;
            int spaceIndex = token.indexOf(' ');
            String className = spaceIndex < 0 ? token : token.substring(0, spaceIndex);

            Path memberDir = classToBotDir.get(className);
            if (memberDir == null) {
                if (strict) throw new IOException("Team member missing: " + className + " in " + teamEntryName);
                System.err.println("Team member has no bot directory (no matching .properties entry): " + className);
                continue;
            }
            String memberDirName = memberDir.getFileName().toString();
            if (!usedMemberDirs.add(memberDirName)) {
                memberDir = copyBotDir(memberDir,
                        memberDirName + "-" + teamBaseName + "-member-" + occurrence);
                memberDirName = memberDir.getFileName().toString();
            }
            memberDirNames.add(memberDirName);
        }

        if (memberDirNames.isEmpty()) {
            if (strict) throw new IOException("Team has no resolvable members: " + teamEntryName);
            System.err.println("Team has no resolvable members: " + teamEntryName);
            return;
        }

        var teamName = props.getProperty("team.description");
        var teamVersion = props.getProperty("team.version");
        var teamAuthor = props.getProperty("team.author.name");

        var teamDir = jarPath.getParent().resolve(teamBaseName);
        if (strict && Files.exists(teamDir)) throw new IOException("Conflicting team identity: " + teamBaseName);
        Files.createDirectories(teamDir);
        createTeamJsonFile(teamDir, teamBaseName, teamName, teamVersion, teamAuthor, memberDirNames);

        System.out.println(teamBaseName + " (team of " + memberDirNames.size() + ")");
    }

    /** Copies a generated member directory so repeated team entries have independent files. */
    static Path copyBotDir(Path source, String copyName) throws IOException {
        Path copy = source.getParent().resolve(copyName);
        if (Files.exists(copy)) {
            try (var paths = Files.walk(copy)) {
                paths.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException ex) {
                        throw new UncheckedIOException(ex);
                    }
                });
            } catch (UncheckedIOException ex) {
                throw ex.getCause();
            }
        }

        try (var paths = Files.walk(source)) {
            paths.forEach(path -> {
                try {
                    Path target = copy.resolve(source.relativize(path));
                    if (Files.isDirectory(path)) {
                        Files.createDirectories(target);
                    } else {
                        Files.copy(path, target);
                    }
                } catch (IOException ex) {
                    throw new UncheckedIOException(ex);
                }
            });
        } catch (UncheckedIOException ex) {
            throw ex.getCause();
        }

        String sourceName = source.getFileName().toString();
        Path sourceJson = copy.resolve(sourceName + ".json");
        if (Files.exists(sourceJson)) {
            Files.copy(sourceJson, copy.resolve(copyName + ".json"));
        }
        for (String extension : List.of(".cmd", ".sh")) {
            Path sourceScript = copy.resolve(sourceName + extension);
            if (Files.exists(sourceScript)) {
                Path copiedScript = copy.resolve(copyName + extension);
                Files.move(sourceScript, copiedScript);
                copiedScript.toFile().setExecutable(true);
            }
        }
        return copy;
    }

    static void createTeamJsonFile(Path teamDir, String teamBaseName, String teamDescription, String teamVersion,
                                    String teamAuthor, List<String> memberDirNames) throws IOException {
        File file = createOrOverwriteFile(teamDir, teamBaseName + ".json");
        String author = normalizeAuthor(teamAuthor);

        var membersJson = new StringBuilder();
        for (int i = 0; i < memberDirNames.size(); i++) {
            if (i > 0) {
                membersJson.append(", ");
            }
            membersJson.append('"').append(escape(memberDirNames.get(i))).append('"');
        }

        try (var writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write("{\n" +
                    "  \"name\": \"" + escape(teamBaseName) + "\",\n" +
                    "  \"description\": \"" + escape(replaceIfBlank(teamDescription, "")) + "\",\n" +
                    "  \"version\": \"" + escape(replaceIfBlank(teamVersion, "[n/a]")) + "\",\n" +
                    "  \"authors\": [\"" + escape(replaceIfBlank(author, "[n/a]")) + "\"],\n" +
                    "  \"platform\": \"JVM\",\n" +
                    "  \"language\": \"Java\",\n" +
                    "  \"teamMembers\": [" + membersJson + "]\n" +
                    "}\n"
            );
        }
    }

    static void processClass(Path classPath) {
        try {
            var baseFilename = toBaseFilename(classPath);
            var propertiesPath = classPath.getParent().resolve(baseFilename + ".properties");

            RobotProperties robotProps;

            if (Files.exists(propertiesPath)) {
                try (InputStream inputStream = Files.newInputStream(propertiesPath)) {
                    robotProps = processProperties(inputStream);
                }
            } else {
                robotProps = new RobotProperties();
                robotProps.classname = toFullyQualifiedClassName(classPath);
            }

            if (robotProps != null) {
                createBotDir(classPath, baseFilename, robotProps);
            }

        } catch (Exception ex) {
            System.err.println("IO exception occurred when processing " + classPath + ": " + ex.getMessage());
        }
    }

    static RobotProperties processProperties(InputStream is) throws IOException {
        var props = new Properties();
        props.load(is);

        var robotProps = new RobotProperties();
        robotProps.classname = props.getProperty("robot.classname");
        if (robotProps.classname == null || robotProps.classname.isEmpty()) {
            return null;
        }
        robotProps.version = props.getProperty("robot.version");
        robotProps.author = props.getProperty("robot.author.name");
        robotProps.description = props.getProperty("robot.description");
        robotProps.webpage = props.getProperty("robot.webpage");

        String includeDataStr = props.getProperty("robot.include.data");
        if (includeDataStr != null) {
            robotProps.includeData = Boolean.parseBoolean(includeDataStr);
        }

        return robotProps;
    }

    static Path createBotDir(Path botDirPath, String filename, RobotProperties robotProps) throws IOException {
        var className = robotProps.classname;

        var robotClassAndVersion = className;
        if (robotProps.version != null) {
            robotClassAndVersion += "_" + robotProps.version;
        }
        var botDir = botDirPath.getParent().resolve(robotClassAndVersion);
        Files.createDirectories(botDir);

        createJsonFile(botDir, robotProps);
        createJavaWrapper(botDir, className, robotClassAndVersion, robotProps.version, filename);
        createScriptFile(botDir, filename, ':', ".sh");
        createScriptFile(botDir, filename, ';', ".cmd");
        createTransformedClassFile(botDirPath, botDir, className);

        var version = robotProps.version;
        if (version == null) {
            version = "";
        }
        System.out.println((className + " " + version).trim() + " (" + filename + ")");

        return botDir;
    }

    /** Copies the robot's packaged data resources into the runtime data directory. */
    static void copyDataFiles(ZipFile zipFile, RobotProperties robotProps, Path botDir) throws IOException {
        String resourcePrefix = robotProps.classname.replace('.', '/') + ".data/";
        Path dataDir = botDir.resolve(robotProps.name() + ".data").normalize();
        int copied = 0;

        var entries = zipFile.entries();
        while (entries.hasMoreElements()) {
            var entry = entries.nextElement();
            String entryName = entry.getName().replace('\\', '/');
            if (!entryName.startsWith(resourcePrefix)) {
                continue;
            }

            String relativeName = entryName.substring(resourcePrefix.length());
            if (relativeName.isEmpty()) {
                continue;
            }
            Path target = dataDir.resolve(relativeName).normalize();
            if (!target.startsWith(dataDir)) {
                throw new IOException("robot data entry escapes its data directory: " + entry.getName());
            }
            if (entry.isDirectory()) {
                Files.createDirectories(target);
                continue;
            }

            if (target.getParent() != null) {
                Files.createDirectories(target.getParent());
            }
            try (InputStream inputStream = zipFile.getInputStream(entry)) {
                Files.copy(inputStream, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
            copied++;
        }

        if (copied > 0) {
            System.out.println("  copied " + copied + " packaged data file(s)");
        }
    }

    static void createJsonFile(Path botDir, RobotProperties robotProps) throws IOException {
        File file = createOrOverwriteFile(botDir, botDir.getFileName() + ".json");

        String author = robotProps.author;
        if (author == null || author.isBlank()) {
            int dot = robotProps.classname.indexOf('.');
            author = dot < 0 ? robotProps.classname : robotProps.classname.substring(0, dot);
        }
        author = normalizeAuthor(author);

        try (var writer = Files.newBufferedWriter(file.toPath(), StandardCharsets.UTF_8)) {
            writer.write("{\n" +
                    "  \"name\": \"" + escape(robotProps.name()) + "\",\n" +
                    "  \"version\": \"" + escape(replaceIfBlank(robotProps.version, "[n/a]")) + "\",\n" +
                    "  \"authors\": [\"" + escape(replaceIfBlank(author, "[n/a]")) + "\"],\n" +
                    "  \"description\": \"" + escape(replaceIfBlank(robotProps.description, "")) + "\",\n" +
                    "  \"homepage\": \"" + escape(replaceIfBlank(robotProps.webpage, "")) + "\",\n" +
                    "  \"platform\": \"JVM\",\n" +
                    "  \"language\": \"Java\",\n" +
                    "  \"teamMemberName\": \"" + escape(robotProps.classname) + "\"\n" +
                    "}\n"
            );
        }
    }

    static void createJavaWrapper(Path botDir, String robotClass, String robotClassAndVersion, String version,
                                  String filename) throws IOException {
        File file = createOrOverwriteFile(botDir, JAVA_WRAPPER);

        // Classic names a robot by its class and version, e.g. "sample.Corners 1.0"
        String robotName = version == null || version.isBlank() ? robotClass : robotClass + " " + version.trim();

        try (var writer = new FileWriter(file)) {
            writer.write("import dev.robocode.tankroyale.bridge.BotPeer;\n" +
                    "import dev.robocode.tankroyale.bridge.sandbox.RobotLauncher;\n" +
                    "import dev.robocode.tankroyale.botapi.BotInfo;\n\n" +
                    "public class Wrapper {\n" +
                    "\tpublic static void main(String[] args) throws Exception {\n" +
                    "\t\t// Load the robot through the sandbox, which rewrites and verifies its classes as Classic does.\n" +
                    "\t\t// If the wrapper transformed the class to check robot energy in run(), the transformed class\n" +
                    "\t\t// file in this bot directory shadows the one in the robot jar, as it comes first.\n" +
                    "\t\tvar robot = RobotLauncher.load(" + javaString(robotClass) + ", " + javaString(robotName) + ",\n" +
                    "\t\t\t\t\".\", " + javaString(robotClassPath(robotClass, filename)) + ");\n" +
                    "\t\t\n" +
                    "\t\tvar peer = new BotPeer(robot, BotInfo.fromFile(" + javaString(robotClassAndVersion + ".json") + "));\n" +
                    "\t\t// BotPeer attaches the peer after GameStarted supplies battlefield setup.\n" +
                    "\t\tpeer.start();\n" +
                    "\t}\n" +
                    "}"
            );
        }
    }

    /**
     * The robot's own class path entry, relative to its bot directory, which comes after the bot directory itself.
     * A robot in a jar has only its jar, next to the bot directory. A robot kept as class files has its package root:
     * the bot directory sits beside the main class file, so the root is one directory up, and one more for each
     * package level. Nothing else is on the robot's class path, so it cannot load or read other robots' files through
     * a sibling bot directory.
     */
    static String robotClassPath(String robotClass, String filename) {
        if (filename.toLowerCase(Locale.ROOT).endsWith(".jar")) {
            return "../" + filename;
        }
        StringBuilder root = new StringBuilder("..");
        for (int i = robotClass.indexOf('.'); i >= 0; i = robotClass.indexOf('.', i + 1)) {
            root.append("/..");
        }
        return root.toString();
    }

    /** A Java string literal holding the text. */
    static String javaString(String text) {
        StringBuilder literal = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            if (c == '"' || c == '\\') {
                literal.append('\\').append(c);
            } else if (c < 0x20 || c > 0x7e) {
                literal.append(String.format("\\u%04x", (int) c));
            } else {
                literal.append(c);
            }
        }
        return literal.append('"').toString();
    }

    /**
     * Transforms recognized infinite loops in the robot's run() method to check robot energy, and
     * writes the transformed class file into the bot directory, where it shadows
     * the original class by preceding it on the classpath in the boot script.
     */
    static void createTransformedClassFile(Path robotPath, Path botDir, String className) {
        try {
            byte[] classBytes = readRobotClassBytes(robotPath, className);
            if (classBytes == null) {
                return;
            }
            byte[] transformedBytes = RobotMethodReplacer.transformClassBytes(classBytes, className);
            if (transformedBytes == null) {
                return;
            }
            Path classFile = botDir.resolve(className.replace('.', '/') + ".class");
            if (classFile.getParent() != null) {
                Files.createDirectories(classFile.getParent());
            }
            Files.write(classFile, transformedBytes);
            System.out.println("  transformed run(): infinite loop now exits when robot energy is negative");
        } catch (Exception ex) {
            System.err.println("Could not transform robot class " + className + ": " + ex.getMessage());
        }
    }

    static byte[] readRobotClassBytes(Path robotPath, String className) throws IOException {
        if (robotPath.toString().toLowerCase().endsWith(".jar")) {
            try (var zipFile = new ZipFile(robotPath.toFile())) {
                ZipEntry entry = zipFile.getEntry(className.replace('.', '/') + ".class");
                if (entry == null) {
                    return null;
                }
                try (var inputStream = zipFile.getInputStream(entry)) {
                    return inputStream.readAllBytes();
                }
            }
        }
        if (robotPath.toString().toLowerCase().endsWith(".class")) {
            return Files.readAllBytes(robotPath);
        }
        return null;
    }

    static void createScriptFile(Path botDir, String filename, char separator, String fileExt) throws IOException {
        File file = createOrOverwriteFile(botDir, botDir.getFileName() + fileExt);

        try (var writer = new FileWriter(file)) {
            // Only the bridge and its libraries are on the class path; the robot's classes are loaded through the
            // sandbox's class loader, which the generated wrapper creates, so none can load around its checks
            String classpath = "../lib/*";
            String javaCommand;
            if (fileExt.equalsIgnoreCase(".cmd")) {
                javaCommand = "@echo off\r\nsetlocal DisableDelayedExpansion\r\ncd /d \"%~dp0\"\r\n"
                        + "set \"BRIDGE_JAVA=java\"\r\nif defined JAVA_HOME set \"BRIDGE_JAVA=%JAVA_HOME%\\bin\\java.exe\"\r\n"
                        + "\"%BRIDGE_JAVA%\" -cp \"" + classpath + "\" " + JAVA_WRAPPER + " >nul\r\n";
            } else {
                javaCommand = "#!/bin/sh\ncd -- \"$(dirname -- \"$0\")\" || exit 1\n"
                        + "if [ -n \"${JAVA_HOME:-}\" ]; then BRIDGE_JAVA=\"$JAVA_HOME/bin/java\"; else BRIDGE_JAVA=java; fi\n"
                        + "exec \"$BRIDGE_JAVA\" -cp '" + classpath.replace("'", "'\\''") + "' " + JAVA_WRAPPER + "\n";
            }
            writer.write(javaCommand);
        }
        if (!file.setExecutable(true)) {
            System.err.println("Could not set the file " + filename + " as executable");
        }
    }

    static File createOrOverwriteFile(Path botDir, String filename) throws IOException {
        var path = botDir.resolve(filename);
        File file = path.toFile();
        file.delete();
        Files.createFile(path);
        return file;
    }

    static String replaceIfBlank(String str, String replacement) {
        return (str == null || str.isBlank()) ? replacement : str;
    }

    static String normalizeAuthor(String author) {
        if (author == null) {
            return "";
        }
        String normalized = author.trim();
        if (normalized.length() <= MAX_AUTHOR_LENGTH) {
            return normalized;
        }
        int end = MAX_AUTHOR_LENGTH;
        if (Character.isHighSurrogate(normalized.charAt(end - 1))
                && Character.isLowSurrogate(normalized.charAt(end))) {
            end--;
        }
        return normalized.substring(0, end);
    }

    static String escape(String str) {
        var escaped = new StringBuilder();
        for (int i = 0; i < str.length(); i++) {
            char character = str.charAt(i);
            switch (character) {
                case '\\':
                    escaped.append("\\\\");
                    break;
                case '"':
                    escaped.append("\\\"");
                    break;
                case '\n':
                    escaped.append("\\n");
                    break;
                case '\r':
                    escaped.append("\\r");
                    break;
                case '\t':
                    escaped.append("\\t");
                    break;
                case '\f':
                    escaped.append("\\f");
                    break;
                case '\b':
                    escaped.append("\\b");
                    break;
                default:
                    if (character < 0x20 || character > 0x7e) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
                    break;
            }
        }
        return escaped.toString();
    }

    static String toBaseFilename(Path filePath) {
        return filePath.getFileName().toString().split("\\.(?=[^.]+$)")[0];
    }

    static String toFullyQualifiedClassName(Path classPath) throws IOException {
        var classParser = new ClassParser(classPath.getFileName().toString());
        var javaClass = classParser.parse();
        return javaClass.getClassName();
    }

    static class RobotProperties {
        String classname;
        String version;
        String author;
        String description;
        String webpage;
        Boolean includeData; // TODO

        String name() {
            return classname.substring(classname.lastIndexOf(".") + 1);
        }
    }
}
