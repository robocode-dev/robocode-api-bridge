package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.Member;
import java.lang.reflect.Modifier;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * API-009: the runtime offers every member a compiled robot can reference in Classic's published robot API. The
 * reference is Classic's robocode.api jar at the version pinned in the version catalog; raising that version and
 * running this test shows what a new Classic release added.
 */
class ClassicApiCoverageTest {

    @TempDir
    Path temp;

    @Test
    void testAPI009_UnitPositive_RuntimeOffersEveryRobotFacingMemberOfThePinnedClassicApi() throws Exception {
        Path reference = ClassicApiReference.pinnedJar();
        List<String> missing = missingFromRuntime(reference);
        assertTrue(missing.isEmpty(), "Members of " + reference.getFileName() + " missing from the runtime:\n"
                + String.join("\n", missing));
    }

    @Test
    void testAPI009_UnitNegative_ReportsAMissingMemberAndIgnoresOnlyTheNamedExclusions() throws Exception {
        Path reference = ClassicApiReference.compileReference(temp, Map.of(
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
        try (URLClassLoader reference = ClassicApiReference.isolatedLoader(referenceJar)) {
            for (Class<?> expected : ClassicApiReference.robotFacingClasses(referenceJar, reference)) {
                String name = expected.getName();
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
        List<String> signatures = new ArrayList<>();
        for (Member member : ClassicApiReference.robotFacingMembers(type)) signatures.add(member.toString());
        return signatures;
    }
}
