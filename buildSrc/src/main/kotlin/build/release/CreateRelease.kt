package build.release

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Duration
import java.util.jar.JarFile

const val REPOSITORY = "robocode-dev/robocode-api-bridge"
private const val JAR_MIME_TYPE = "application/java-archive"
private const val TEXT_MIME_TYPE = "text/plain"
private val TIMEOUT: Duration = Duration.ofMinutes(2)
private val client: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).build()

/**
 * Creates or reuses the draft GitHub release `v<version>` and attaches [jar], unchanged, with a SHA-256 file.
 *
 * The jar must be the one published to Maven Central, identified by [expectedSha256], so the GitHub asset and the
 * Maven artifact are the same bytes. The release targets the source revision recorded in the jar's manifest, so the
 * tag created on publication points at the commit the jar was built from. A release that is already published is
 * never changed.
 */
fun createRelease(projectDir: File, version: String, token: String, jar: File, expectedSha256: String) {
    val expectedName = "robocode-api-bridge-$version.jar"
    check(jar.name == expectedName) { "The release asset must be named $expectedName, but is ${jar.name}" }
    check(jar.isFile) { "The release jar does not exist: $jar" }
    val sha256 = sha256(jar)
    check(sha256.equals(expectedSha256.trim(), ignoreCase = true)) {
        "The release jar's SHA-256 is $sha256, but the published jar's is $expectedSha256"
    }
    val revision = JarFile(jar).use { it.manifest.mainAttributes.getValue("Source-Revision") }
    check(revision != null && revision.matches(Regex("[0-9a-f]{40}"))) {
        "The release jar records no source revision in its manifest; it is not a release build"
    }

    val releaseId = prepareRelease(projectDir, version, token, revision)
    uploadAsset(releaseId, token, expectedName, jar.readBytes(), JAR_MIME_TYPE, "Robocode API bridge (executable jar)")
    uploadAsset(
        releaseId, token, "$expectedName.sha256", "$sha256  $expectedName\n".toByteArray(Charsets.UTF_8),
        TEXT_MIME_TYPE, "SHA-256 of the executable jar"
    )
    println("Draft release v$version targets $revision and has $expectedName with SHA-256 $sha256")
}

fun sha256(file: File): String =
    MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

/** Returns the id of the draft release for the tag, creating it when there is none. */
private fun prepareRelease(projectDir: File, version: String, token: String, revision: String): Long {
    val tag = "v$version"
    // The tag endpoint does not return drafts, so list the releases and match the tag name.
    val existing = findRelease(tag, token)
    if (existing != null) {
        check(existing.getBoolean("draft")) {
            "Release $tag is already published; a published release is never changed. Prepare a new version instead."
        }
        println("Reusing draft release $tag")
        return existing.getLong("id")
    }

    val body = JSONObject()
        .put("tag_name", tag)
        .put("target_commitish", revision)
        .put("name", version)
        .put("body", generateReleaseNotes(projectDir, version))
        .put("draft", true)
        .put("prerelease", false)
        .put("generate_release_notes", false)
        .toString()
    val response = send(request("https://api.github.com/repos/$REPOSITORY/releases", token)
        .POST(HttpRequest.BodyPublishers.ofString(body)))
    check(response.statusCode() == 201) { "Could not create release: ${response.statusCode()} ${response.body()}" }
    println("Created draft release $tag")
    return JSONObject(response.body()).getLong("id")
}

private fun findRelease(tag: String, token: String): JSONObject? {
    var page = 1
    while (true) {
        val response = send(request("https://api.github.com/repos/$REPOSITORY/releases?per_page=100&page=$page", token).GET())
        check(response.statusCode() == 200) { "Could not list releases: ${response.statusCode()} ${response.body()}" }
        val releases = JSONArray(response.body())
        if (releases.length() == 0) return null
        for (i in 0 until releases.length()) {
            val release = releases.getJSONObject(i)
            if (release.getString("tag_name") == tag) return release
        }
        page++
    }
}

private fun uploadAsset(releaseId: Long, token: String, name: String, bytes: ByteArray, contentType: String, label: String) {
    deleteExistingAsset(releaseId, name, token)
    val uploadUrl = "https://uploads.github.com/repos/$REPOSITORY/releases/$releaseId/assets" +
        "?name=${urlEncode(name)}&label=${urlEncode(label)}"
    println("Uploading $name")
    val response = send(request(uploadUrl, token)
        .header("Content-Type", contentType)
        .POST(HttpRequest.BodyPublishers.ofByteArray(bytes)))
    check(response.statusCode() == 201) { "Could not upload release asset '$name'. status=${response.statusCode()}, body=${response.body()}" }
}

private fun deleteExistingAsset(releaseId: Long, name: String, token: String) {
    val response = send(request("https://api.github.com/repos/$REPOSITORY/releases/$releaseId/assets", token).GET())
    check(response.statusCode() == 200) { "Could not list release assets: ${response.statusCode()} ${response.body()}" }
    val assets = JSONArray(response.body())
    for (i in 0 until assets.length()) {
        val asset = assets.getJSONObject(i)
        if (asset.getString("name").equals(name, ignoreCase = true)) {
            val deleteResponse = send(request("https://api.github.com/repos/$REPOSITORY/releases/assets/${asset.getLong("id")}", token).DELETE())
            check(deleteResponse.statusCode() == 204) { "Could not replace existing asset '$name'. status=${deleteResponse.statusCode()}" }
        }
    }
}

private fun send(builder: HttpRequest.Builder): HttpResponse<String> =
    client.send(builder.timeout(TIMEOUT).build(), HttpResponse.BodyHandlers.ofString())

private fun request(url: String, token: String): HttpRequest.Builder =
    HttpRequest.newBuilder()
        .uri(URI(url))
        .header("Accept", "application/vnd.github+json")
        .header("Authorization", "Bearer $token")

private fun urlEncode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8)
