package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Member;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * API-009: the runtime offers every member a compiled robot can reference in Classic's published robot API. The
 * reference is Classic's robocode.api jar at the version pinned in the version catalog; raising that version and
 * running this test shows what a new Classic release added.
 */
class ClassicApiCoverageTest {

    /** Classic's battle-control API, used by programs that host battles; a robot never references it. */
    private static final String EXCLUDED_PACKAGE = "robocode.control.";

    /**
     * Classic's own launcher and the classes Classic substitutes for Java's file, reflection, threading and random
     * calls when it loads a robot. Classic rewrites the robot's bytecode at load time and documents that robots must
     * not use these classes, so no compiled robot jar references them.
     */
    private static final Set<String> EXCLUDED_CLASSES = Set.of(
            "robocode.Robocode",
            "robocode.util.RobotCompat",
            "robocode.util.RobotFileAccess",
            "robocode.util.RobotFileInputStream",
            "robocode.util.RobotFileOutputStream",
            "robocode.util.RobotFileReader",
            "robocode.util.RobotFileWriter",
            "robocode.util.RobotMath",
            "robocode.util.RobotObjectInputStream",
            "robocode.util.RobotReflection",
            "robocode.util.RobotZipFile");

    @TempDir
    Path temp;

    @Test
    void testAPI009_UnitPositive_RuntimeOffersEveryRobotFacingMemberOfThePinnedClassicApi() throws Exception {
        Path reference = Path.of(System.getProperty("classic.api.jar"));
        List<String> missing = missingFromRuntime(reference);
        assertTrue(missing.isEmpty(), "Members of " + reference.getFileName() + " missing from the runtime:\n"
                + String.join("\n", missing));
    }

    @Test
    void testAPI009_UnitNegative_ReportsAMissingMemberAndIgnoresOnlyTheNamedExclusions() throws Exception {
        Path reference = compileReference(Map.of(
                "robocode/Robot.java", "package robocode; public class Robot { public void notInTheBridge(int turns) { } }",
                "robocode/control/HostOnly.java", "package robocode.control; public class HostOnly { public void host() { } }",
                "robocode/util/RobotMath.java", "package robocode.util; public final class RobotMath { public static double random() { return 0; } }",
                "robocode/util/RobotOnlyHelper.java", "package robocode.util; public final class RobotOnlyHelper { public static int help() { return 0; } }"));

        List<String> missing = missingFromRuntime(reference);

        assertTrue(missing.contains("robocode.Robot :: public void robocode.Robot.notInTheBridge(int)"), String.join("\n", missing));
        assertTrue(missing.contains("robocode.util.RobotOnlyHelper :: class is missing"),
                "a robocode.util class that is not named as a Classic internal is still required:\n" + String.join("\n", missing));
        assertTrue(missing.stream().noneMatch(line -> line.startsWith("robocode.control.") || line.startsWith("robocode.util.RobotMath ")),
                String.join("\n", missing));
    }

    /** Every public or protected member of the reference's robot-facing classes that the runtime lacks. */
    private static List<String> missingFromRuntime(Path referenceJar) throws Exception {
        List<String> missing = new ArrayList<>();
        ClassLoader runtime = ClassicApiCoverageTest.class.getClassLoader();
        try (URLClassLoader reference = new URLClassLoader(new URL[]{referenceJar.toUri().toURL()}, null);
             JarFile jar = new JarFile(referenceJar.toFile())) {
            List<String> names = new ArrayList<>();
            for (JarEntry entry : Collections.list(jar.entries())) {
                String path = entry.getName();
                if (!path.startsWith("robocode/") || !path.endsWith(".class")) continue;
                String name = path.substring(0, path.length() - ".class".length()).replace('/', '.');
                if (name.startsWith(EXCLUDED_PACKAGE) || EXCLUDED_CLASSES.contains(name.replaceAll("\\$.*", ""))) continue;
                names.add(name);
            }
            Collections.sort(names);
            for (String name : names) {
                Class<?> expected = Class.forName(name, false, reference);
                if (!Modifier.isPublic(expected.getModifiers())) continue;
                Class<?> actual;
                try {
                    actual = Class.forName(name, false, runtime);
                } catch (ClassNotFoundException absent) {
                    missing.add(name + " :: class is missing");
                    continue;
                }
                if (!classSignature(expected).equals(classSignature(actual))) {
                    missing.add(name + " :: declared as " + classSignature(expected) + " but the runtime has " + classSignature(actual));
                }
                Set<String> offered = new HashSet<>(memberSignatures(actual));
                for (String member : memberSignatures(expected)) {
                    if (!offered.contains(member)) missing.add(name + " :: " + member);
                }
            }
        }
        return missing;
    }

    private static String classSignature(Class<?> type) {
        return Modifier.toString(type.getModifiers()) + " " + (type.isInterface() ? "interface" : "class")
                + " extends " + type.getSuperclass() + " implements " + Arrays.toString(type.getInterfaces());
    }

    private static List<String> memberSignatures(Class<?> type) {
        List<Member> members = new ArrayList<>();
        members.addAll(Arrays.asList(type.getDeclaredMethods()));
        members.addAll(Arrays.asList(type.getDeclaredConstructors()));
        members.addAll(Arrays.asList(type.getDeclaredFields()));
        List<String> signatures = new ArrayList<>();
        for (Member member : members) {
            int modifiers = member.getModifiers();
            if (member.isSynthetic() || !(Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers))) continue;
            signatures.add(member.toString());
        }
        return signatures;
    }

    private Path compileReference(Map<String, String> sources) throws Exception {
        Path sourceDir = Files.createDirectories(temp.resolve("src"));
        Path classes = Files.createDirectories(temp.resolve("classes"));
        List<String> arguments = new ArrayList<>(List.of("-d", classes.toString()));
        for (Map.Entry<String, String> source : sources.entrySet()) {
            Path file = sourceDir.resolve(source.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, source.getValue());
            arguments.add(file.toString());
        }
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int result = ToolProvider.getSystemJavaCompiler().run(null, errors, errors, arguments.toArray(new String[0]));
        assertEquals(0, result, errors.toString(StandardCharsets.UTF_8));
        Path jar = temp.resolve("reference.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar));
             var files = Files.walk(classes)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                output.putNextEntry(new JarEntry(classes.relativize(file).toString().replace('\\', '/')));
                output.write(Files.readAllBytes(file));
                output.closeEntry();
            }
        }
        return jar;
    }
}
