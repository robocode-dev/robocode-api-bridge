package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for FIO-006: {@code getDataFile()} leaves a missing file missing for a robot
 * built for a Classic version before 1.8.2, as that Classic did, and creates it otherwise.
 * <p>
 * Each robot class below has a properties file beside it in the test resources stating the
 * Classic version it was built for. 1.8.1.0 sits just below the threshold and 1.10.0 is above it
 * only when the version is compared number by number, not as text.
 */
class LegacyMissingDataFileTest {

    @BeforeAll
    static void ensureRobotNameIsSet() {
        RobotName.setName("LegacyMissingDataFileTest");
    }

    private static File resolve(Path temp, Class<?> robotClass) {
        File dataDirectory = temp.resolve(robotClass.getSimpleName() + ".data").toFile();
        return RobotData.resolveAndCreate(dataDirectory, "memory.dat", robotClass);
    }

    @Test
    @DisplayName("FIO-006 positive: a robot built for Classic before 1.8.2 finds its missing data file still missing")
    void testFIO006_UnitPositive_PreClassic182RobotKeepsMissingFileMissing(@TempDir Path temp) {
        File for17 = resolve(temp, BuiltFor1_7Robot.class);
        File for181 = resolve(temp, BuiltFor1_8_1Robot.class);

        assertFalse(for17.exists(), "a robot built for 1.7.4.4 expects the FileNotFoundException of its Classic");
        assertFalse(for181.exists(), "1.8.1.0 is still before 1.8.2");
        assertEquals("memory.dat", for17.getName());
    }

    @Test
    @DisplayName("FIO-006 negative: a robot built for Classic 1.8.2 or later gets the missing file created")
    void testFIO006_UnitNegative_LaterClassicRobotGetsMissingFileCreated(@TempDir Path temp) {
        File for182 = resolve(temp, BuiltFor1_8_2Robot.class);
        File for110 = resolve(temp, BuiltFor1_10Robot.class);

        assertTrue(for182.isFile(), "from 1.8.2 Classic creates a missing data file");
        assertTrue(for110.isFile(), "1.10.0 is later than 1.8.2 when compared number by number");
        assertEquals(0L, for110.length());
    }
}

class BuiltFor1_7Robot { }

class BuiltFor1_8_1Robot { }

class BuiltFor1_8_2Robot { }

class BuiltFor1_10Robot { }
