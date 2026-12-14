package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for SBX-003: the generated wrapper gives the robot class loader only the robot's own files, its
 * bot directory and then its jar or package root, so a robot cannot load or read another robot's bot directory and
 * data through a sibling directory on its class path.
 */
class RobotClassPathTest {

    @TempDir
    Path temp;

    @Test
    @DisplayName("SBX-003 negative: a robot in a jar gets only its bot directory and its jar, not the directories around them")
    void testSBX003_UnitNegative_AJarRobotsClassPathHoldsOnlyItsOwnFiles() throws Exception {
        Path botDir = Files.createDirectories(temp.resolve("sample.Corners_1.0"));

        RobotWrapper.createJavaWrapper(botDir, "sample.Corners", "sample.Corners_1.0", "1.0", "sample.Corners_1.0.jar");

        String wrapper = Files.readString(botDir.resolve("Wrapper.java"));
        assertTrue(wrapper.contains("\".\", \"../sample.Corners_1.0.jar\");"), wrapper);
        assertFalse(wrapper.contains("\"..\","), "the directory holding every bot directory: " + wrapper);
        assertFalse(wrapper.contains("\"../..\""), "the directory above it: " + wrapper);
    }

    @Test
    @DisplayName("SBX-003 positive: a robot kept as class files gets its package root, however deep its package")
    void testSBX003_UnitPositive_AClassFileRobotsClassPathIsItsPackageRoot() {
        assertEquals("..", RobotWrapper.robotClassPath("Corners", "Corners"));
        assertEquals("../..", RobotWrapper.robotClassPath("sample.Corners", "Corners"));
        assertEquals("../../..", RobotWrapper.robotClassPath("my.sample.Corners", "Corners"));
        assertEquals("../team.jar", RobotWrapper.robotClassPath("my.sample.Corners", "team.jar"));
        assertEquals("../TEAM.JAR", RobotWrapper.robotClassPath("Corners", "TEAM.JAR"));
    }
}
