package dev.robocode.tankroyale.bridge;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Modifier;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads the observable-surface map (MAP-001) and reports where it disagrees with Classic's robot API or with itself
 * (API-010). The page's "Which dimensions apply" section states in prose the rules {@link #applicable} applies.
 */
final class ObservableSurfaceMap {

    /** The five dimensions, in the order of the map's columns after the member. */
    enum Dimension { VALUE, TURN_POINT, ORDER, ROUND_TRANSITIONS, SKIPPED_TURNS }

    static final String NOT_APPLICABLE = "—";
    static final String UNCOVERED = "uncovered";
    static final String OUT_OF_SCOPE = "out of scope:";

    private static final Pattern CLASS_HEADING = Pattern.compile("^### `([\\w.$]+)`\\s*$");
    private static final Pattern TEST_REFERENCE = Pattern.compile("`(\\w+)\\.(\\w+)`");
    private static final Pattern TEST_LIST = Pattern.compile("`\\w+\\.\\w+`(, `\\w+\\.\\w+`)*");
    /** An annotation's arguments, whose string literals may hold parentheses, as a display name often does. */
    private static final String ANNOTATION_ARGUMENTS = "(?:\\((?:\"(?:[^\"\\\\]|\\\\.)*\"|[^)\"])*\\))?";
    private static final Pattern TEST_METHOD = Pattern.compile(
            "@(?:Test|ParameterizedTest|RepeatedTest)\\b" + ANNOTATION_ARGUMENTS
                    + "(?:\\s*@\\w+" + ANNOTATION_ARGUMENTS + ")*\\s*"
                    + "(?:public\\s+|protected\\s+|private\\s+)?void\\s+(\\w+)\\s*\\(");

    private ObservableSurfaceMap() {
    }

    /**
     * Every disagreement between the map and the reference jar's robot-facing members, and every malformed or
     * inconsistent row. {@code knownTests} holds the tests a cell may name, as {@code TestClass.testMethod}.
     */
    static List<String> problems(Path referenceJar, String map, Set<String> knownTests) throws Exception {
        List<String> problems = new ArrayList<>();
        Map<String, Map<String, List<String>>> rows = parse(map, problems);
        try (URLClassLoader reference = ClassicApiReference.isolatedLoader(referenceJar)) {
            Set<String> mappedClasses = new HashSet<>();
            for (Class<?> type : ClassicApiReference.robotFacingClasses(referenceJar, reference)) {
                Map<String, List<String>> classRows = rows.getOrDefault(type.getName(), Map.of());
                Set<String> members = new HashSet<>();
                for (Member member : ClassicApiReference.robotFacingMembers(type)) {
                    String key = ClassicApiReference.mapKey(member);
                    members.add(key);
                    Set<Dimension> applicable = applicable(type, member);
                    List<String> cells = classRows.get(key);
                    if (cells == null) {
                        problems.add(type.getName() + " :: " + key + " has no row; add under ### `" + type.getName()
                                + "`: " + newRow(key, applicable));
                    } else {
                        checkRow(type.getName() + " :: " + key, cells, applicable, knownTests, problems);
                    }
                }
                if (!members.isEmpty()) mappedClasses.add(type.getName());
                for (String key : classRows.keySet()) {
                    if (!members.contains(key)) {
                        problems.add(type.getName() + " :: " + key + " has a row but is not a robot-facing member");
                    }
                }
            }
            for (String className : rows.keySet()) {
                if (!mappedClasses.contains(className)) {
                    problems.add(className + " has rows but declares no robot-facing member");
                }
            }
        }
        return problems;
    }

    /**
     * The dimensions a robot can observe through a member, by the kind of member. Prose for these rules is on the
     * map page; a change here changes that page's meaning.
     */
    static Set<Dimension> applicable(Class<?> type, Member member) {
        boolean robotClass = inHierarchy(type, "robocode._RobotBase");
        if (member instanceof Field && robotClass && !Modifier.isStatic(member.getModifiers())) {
            // A robot's own instance fields, such as JuniorRobot's energy, are state the engine rewrites as the
            // battle runs, so a robot sees when they change and what they hold across rounds and skipped turns.
            return EnumSet.of(Dimension.VALUE, Dimension.TURN_POINT, Dimension.ROUND_TRANSITIONS, Dimension.SKIPPED_TURNS);
        }
        if (member instanceof Field || member instanceof Constructor || Modifier.isStatic(member.getModifiers())) {
            return EnumSet.of(Dimension.VALUE);
        }
        String className = type.getName();
        boolean peer = className.startsWith("robocode.robotinterfaces.peer.");
        if (peer || robotClass) {
            return !peer && member.getName().startsWith("on")
                    ? EnumSet.allOf(Dimension.class)
                    : EnumSet.of(Dimension.VALUE, Dimension.TURN_POINT, Dimension.ROUND_TRANSITIONS, Dimension.SKIPPED_TURNS);
        }
        if (className.startsWith("robocode.robotinterfaces.I") && className.contains("Events")) {
            return EnumSet.allOf(Dimension.class);
        }
        if (inHierarchy(type, "robocode.Condition")) {
            return member.getName().equals("test")
                    ? EnumSet.of(Dimension.VALUE, Dimension.TURN_POINT)
                    : EnumSet.of(Dimension.VALUE);
        }
        if (className.equals("robocode.Bullet")) {
            return EnumSet.of(Dimension.VALUE, Dimension.TURN_POINT);
        }
        return EnumSet.of(Dimension.VALUE);
    }

    /** Every test method in the repository's Java test sources, as {@code TestClass.testMethod}. */
    static Set<String> testsIn(Path repositoryRoot) throws IOException {
        Set<String> tests = new HashSet<>();
        try (Stream<Path> modules = Files.list(repositoryRoot)) {
            for (Path module : (Iterable<Path>) modules::iterator) {
                Path sources = module.resolve("src/test/java");
                if (!Files.isDirectory(sources)) continue;
                try (Stream<Path> files = Files.walk(sources)) {
                    for (Path file : (Iterable<Path>) files.filter(f -> f.toString().endsWith(".java"))::iterator) {
                        String className = file.getFileName().toString().replace(".java", "");
                        Matcher method = TEST_METHOD.matcher(Files.readString(file));
                        while (method.find()) tests.add(className + "." + method.group(1));
                    }
                }
            }
        }
        return tests;
    }

    private static Map<String, Map<String, List<String>>> parse(String map, List<String> problems) {
        Map<String, Map<String, List<String>>> rows = new LinkedHashMap<>();
        String currentClass = null;
        for (String line : map.split("\\R")) {
            Matcher heading = CLASS_HEADING.matcher(line);
            if (heading.matches()) {
                currentClass = heading.group(1);
                if (rows.containsKey(currentClass)) problems.add(currentClass + " has more than one heading");
                rows.putIfAbsent(currentClass, new LinkedHashMap<>());
                continue;
            }
            if (line.startsWith("## ")) currentClass = null;
            if (currentClass == null || !line.startsWith("| `")) continue;
            List<String> cells = new ArrayList<>();
            for (String cell : line.substring(1, line.lastIndexOf('|')).split("\\|", -1)) cells.add(cell.trim());
            if (cells.size() != Dimension.values().length + 2) {
                problems.add(currentClass + " :: malformed row, expected the member, five dimensions and a status: " + line);
                continue;
            }
            String key = cells.get(0).replace("`", "");
            if (rows.get(currentClass).put(key, cells.subList(1, cells.size())) != null) {
                problems.add(currentClass + " :: " + key + " has more than one row");
            }
        }
        return rows;
    }

    private static void checkRow(String where, List<String> cells, Set<Dimension> applicable, Set<String> knownTests,
                                 List<String> problems) {
        int tested = 0;
        for (Dimension dimension : Dimension.values()) {
            String cell = cells.get(dimension.ordinal());
            String column = dimension.name().toLowerCase(Locale.ROOT).replace('_', ' ');
            if (!applicable.contains(dimension)) {
                if (!cell.equals(NOT_APPLICABLE)) {
                    problems.add(where + " :: " + column + " does not apply to this member and must be " + NOT_APPLICABLE
                            + ", but is: " + cell);
                }
                continue;
            }
            if (cell.equals(UNCOVERED)) continue;
            if (cell.startsWith(OUT_OF_SCOPE)) {
                if (cell.substring(OUT_OF_SCOPE.length()).isBlank()) {
                    problems.add(where + " :: " + column + " is out of scope without a reason");
                }
                continue;
            }
            if (cell.equals(NOT_APPLICABLE)) {
                problems.add(where + " :: " + column + " applies to this member, so it cannot be " + NOT_APPLICABLE);
                continue;
            }
            if (!TEST_LIST.matcher(cell).matches()) {
                problems.add(where + " :: " + column + " is not a test list, " + UNCOVERED + " or " + OUT_OF_SCOPE
                        + " with a reason: " + cell);
                continue;
            }
            Matcher reference = TEST_REFERENCE.matcher(cell);
            while (reference.find()) {
                String test = reference.group(1) + "." + reference.group(2);
                if (!knownTests.contains(test)) problems.add(where + " :: " + column + " names a test that does not exist: " + test);
            }
            tested++;
        }
        String expected = tested == applicable.size() ? "covered" : tested == 0 ? "uncovered" : "partly covered";
        String status = cells.get(cells.size() - 1);
        if (!status.equals(expected)) {
            problems.add(where + " :: status is " + status + " but its cells make it " + expected);
        }
    }

    private static boolean inHierarchy(Class<?> type, String className) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            if (current.getName().equals(className)) return true;
        }
        return false;
    }

    private static String newRow(String key, Set<Dimension> applicable) {
        StringJoiner row = new StringJoiner(" | ", "| `" + key + "` | ", " | uncovered |");
        for (Dimension dimension : Dimension.values()) row.add(applicable.contains(dimension) ? UNCOVERED : NOT_APPLICABLE);
        return row.toString();
    }
}
