package build.release

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.time.LocalDate

class ChangelogTest {
    @TempDir
    lateinit var temp: File

    private fun changelog(text: String) = File(temp, "CHANGELOG.md").apply { writeText(text) }

    @Test
    fun `reads the dated top entry and only its notes`() {
        val entry = readReleaseEntry(
            changelog("# Changelog\n\n## [1.0.0] - 2026-12-02 - First public release\n\n- Added A.\n- Fixed B.\n\n## [0.9.0] - 2026-01-01 - Old\n\n- Old note.\n"),
            "1.0.0"
        )
        assertEquals("1.0.0", entry.version)
        assertEquals(LocalDate.of(2026, 12, 2), entry.date)
        assertEquals("First public release", entry.title)
        assertTrue(entry.notes.contains("Fixed B."))
        assertFalse(entry.notes.contains("Old note."))
    }

    @Test
    fun `refuses an unreleased, undated, mismatched or invalid top entry`() {
        assertThrows<IllegalStateException> { readReleaseEntry(changelog("## Unreleased\n\n- A.\n"), "1.0.0") }
        assertThrows<IllegalStateException> { readReleaseEntry(changelog("## [1.0.0]\n\n- A.\n"), "1.0.0") }
        assertThrows<IllegalStateException> { readReleaseEntry(changelog("## [1.0.1] - 2026-12-02 - Patch\n\n- A.\n"), "1.0.0") }
        assertThrows<IllegalStateException> { readReleaseEntry(changelog("## [1.0.0] - 2026-02-30 - Release\n\n- A.\n"), "1.0.0") }
        assertThrows<IllegalStateException> { readReleaseEntry(changelog("## [1.0.0] - 2026-12-02 - Empty\n\n## [0.9.0] - 2026-01-01 - Old\n- B.\n"), "1.0.0") }
    }

    @Test
    fun `release notes combine the entry with the installation template`() {
        File(temp, "CHANGELOG.md").writeText("## [1.0.0] - 2026-12-02 - First public release\n\n- Added A.\n")
        File(temp, "buildSrc/src/main/resources/release").mkdirs()
        File(temp, "buildSrc/src/main/resources/release/release-docs-template.md").writeText("Download robocode-api-bridge-{VERSION}.jar")
        val notes = generateReleaseNotes(temp, "1.0.0")
        assertTrue(notes.startsWith("## First public release"))
        assertTrue(notes.contains("- Added A."))
        assertTrue(notes.endsWith("Download robocode-api-bridge-1.0.0.jar"))
    }
}
