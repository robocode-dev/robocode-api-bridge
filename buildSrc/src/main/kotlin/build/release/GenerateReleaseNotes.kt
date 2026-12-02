package build.release

import java.io.File

/** The GitHub release notes: the changelog's dated entry for [version], followed by the installation template. */
fun generateReleaseNotes(projectDir: File, version: String): String {
    val entry = readReleaseEntry(File(projectDir, "CHANGELOG.md"), version)
    val template = File(projectDir, "buildSrc/src/main/resources/release/release-docs-template.md")
        .readText(Charsets.UTF_8)
        .replace("{VERSION}", version)
    return "## ${entry.title}\n\n${entry.notes}\n\n$template"
}
