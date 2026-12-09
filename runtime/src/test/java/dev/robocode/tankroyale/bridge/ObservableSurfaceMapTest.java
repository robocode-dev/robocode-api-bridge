package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** API-010: the observable-surface map (MAP-001) has one consistent row for every robot-facing Classic member. */
class ObservableSurfaceMapTest {

    @TempDir
    Path temp;

    @Test
    void testAPI010_UnitPositive_MapHasAConsistentRowForEveryRobotFacingMemberOfThePinnedClassicApi() throws Exception {
        Path map = Path.of(System.getProperty("observable.surface.map"));
        Set<String> tests = ObservableSurfaceMap.testsIn(Path.of(System.getProperty("repository.root")));

        List<String> problems = ObservableSurfaceMap.problems(ClassicApiReference.pinnedJar(), Files.readString(map), tests);

        assertTrue(tests.contains("ObservableSurfaceMapTest.testAPI010_UnitPositive_MapHasAConsistentRowForEveryRobotFacingMemberOfThePinnedClassicApi"),
                "the repository's tests were not found, so no named test could be checked");
        assertTrue(problems.isEmpty(), "The observable-surface map disagrees with "
                + ClassicApiReference.pinnedJar().getFileName() + ":\n" + String.join("\n", problems));
    }

    @Test
    void testAPI010_UnitNegative_ReportsMissingStrayMalformedAndInconsistentRows() throws Exception {
        Path reference = ClassicApiReference.compileReference(temp, Map.of(
                "robocode/_RobotBase.java", "package robocode; public class _RobotBase {"
                        + " public static final int LIMIT = 1;"
                        + " public double energy;"
                        + " public void ahead(double distance) { }"
                        + " public void back(double distance) { }"
                        + " public void onHit(int damage) { }"
                        + " public double getEnergy() { return 0; } }",
                "robocode/Thing.java", "package robocode; public class Thing {"
                        + " public int value() { return 0; }"
                        + " public int other() { return 0; } }",
                "robocode/control/HostOnly.java", "package robocode.control; public class HostOnly { public void host() { } }"));
        String map = String.join("\n",
                "## Members",
                "### `robocode._RobotBase`",
                "| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |",
                "|---|---|---|---|---|---|---|",
                "| `_RobotBase()` | `KnownTest.testA` | — | — | — | — | covered |",
                "| `energy` | uncovered | — | — | uncovered | uncovered | uncovered |",
                "| `LIMIT` | `KnownTest.testA` | uncovered | — | — | — | covered |",
                "| `ahead(double)` | `KnownTest.testA` | `NoSuchTest.testB` | — | uncovered | uncovered | partly covered |",
                "| `back(double)` | `KnownTest.testA` | out of scope: | — | uncovered | uncovered | covered |",
                "| `getEnergy()` | `KnownTest.testA` | `KnownTest.testA` | — | `KnownTest.testA` | `KnownTest.testA` | covered |",
                "### `robocode.Thing`",
                "| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |",
                "|---|---|---|---|---|---|---|",
                "| `Thing()` | uncovered | — | — | — | — | uncovered |",
                "| `value()` | maybe | — | — | — | — | uncovered |",
                "| `other()` | uncovered | — | — | — | — | uncovered |",
                "| `other()` | uncovered | — | — | — | — | uncovered |",
                "| `gone()` | uncovered | — | — | — | — | uncovered |",
                "### `robocode.control.HostOnly`",
                "| `host()` | uncovered | — | — | — | — | uncovered |");

        List<String> problems = ObservableSurfaceMap.problems(reference, map, Set.of("KnownTest.testA"));

        assertEquals(List.of(
                "robocode._RobotBase :: LIMIT :: turn point does not apply to this member and must be —, but is: uncovered",
                "robocode._RobotBase :: back(double) :: turn point is out of scope without a reason",
                "robocode._RobotBase :: back(double) :: status is covered but its cells make it partly covered",
                "robocode._RobotBase :: ahead(double) :: turn point names a test that does not exist: NoSuchTest.testB",
                "robocode._RobotBase :: onHit(int) has no row; add under ### `robocode._RobotBase`: "
                        + "| `onHit(int)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |",
                "robocode.Thing :: value() :: value is not a test list, uncovered or out of scope: with a reason: maybe",
                "robocode.Thing :: gone() has a row but is not a robot-facing member",
                "robocode._RobotBase :: energy :: turn point applies to this member, so it cannot be —",
                "robocode.Thing :: other() has more than one row",
                "robocode.control.HostOnly has rows but declares no robot-facing member"
        ).stream().sorted().toList(), problems.stream().sorted().toList());
    }
}
