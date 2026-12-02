package build.release

import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeParseException

/** The top entry of CHANGELOG.md: `## [X.Y.Z] - YYYY-MM-DD - Short release title`, followed by its notes. */
data class ChangelogEntry(val version: String, val date: LocalDate, val title: String, val notes: String)

private val DATED_HEADING = Regex("""^## \[(\d+\.\d+\.\d+)] - (\d{4}-\d{2}-\d{2}) - (.+)$""")

/**
 * Reads the changelog's top entry and checks that it is a dated release entry for [version].
 * A release must never go out under an "Unreleased" heading or with notes written for another version.
 */
fun readReleaseEntry(changelog: File, version: String): ChangelogEntry {
    val lines = changelog.readLines(Charsets.UTF_8)
    val start = lines.indexOfFirst { it.startsWith("## ") }
    check(start >= 0) { "$changelog has no version entry" }
    val heading = lines[start].trim()
    val match = DATED_HEADING.matchEntire(heading) ?: throw IllegalStateException(
        "$changelog must start with a dated release entry for $version: " +
            "## [$version] - YYYY-MM-DD - Short release title. Found: $heading"
    )
    val (entryVersion, dateText, title) = match.destructured
    check(entryVersion == version) {
        "The top entry of $changelog is for $entryVersion, but the release version is $version"
    }
    val date = try {
        LocalDate.parse(dateText)
    } catch (invalid: DateTimeParseException) {
        throw IllegalStateException("The release date in $changelog is not a valid calendar date: $dateText", invalid)
    }
    val end = (start + 1 until lines.size).firstOrNull { lines[it].startsWith("## ") } ?: lines.size
    val notes = lines.subList(start + 1, end).joinToString("\n").trim()
    check(notes.isNotEmpty()) { "The $version entry in $changelog has no notes" }
    return ChangelogEntry(entryVersion, date, title.trim(), notes)
}
