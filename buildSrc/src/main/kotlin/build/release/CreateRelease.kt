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

const val REPOSITORY = "robocode-dev/robocode-api-bridge"
private const val JAR_MIME_TYPE = "application/java-archive"
private const val TEXT_MIME_TYPE = "text/plain"

/**
 * Creates or reuses the draft GitHub release `v<version>` and attaches [jar], unchanged, with a SHA-256 file.
 *
 * The jar is the one already published to Maven Central, so the GitHub asset and the Maven artifact are the same
 * bytes. When [expectedSha256] is given, a jar with any other hash is refused before anything is uploaded.
 */
fun createRelease(projectDir: File, version: String, token: String, jar: File, expectedSha256: String?) {
    val expectedName = "robocode-api-bridge-$version.jar"
    check(jar.name == expectedName) { "The release asset must be named $expectedName, but is ${jar.name}" }
    check(jar.isFile) { "The release jar does not exist: $jar" }
    val sha256 = sha256(jar)
    if (!expectedSha256.isNullOrBlank()) {
        check(sha256.equals(expectedSha256.trim(), ignoreCase = true)) {
            "The release jar's SHA-256 is $sha256, but the published jar's is $expectedSha256"
        }
    }

    val release = prepareRelease(projectDir, version, token)
    val releaseId = JSONObject(release).getInt("id")

    uploadAsset(releaseId, token, expectedName, jar.readBytes(), JAR_MIME_TYPE, "Robocode API bridge (executable jar)")
    uploadAsset(
        releaseId, token, "$expectedName.sha256", "$sha256  $expectedName\n".toByteArray(Charsets.UTF_8),
        TEXT_MIME_TYPE, "SHA-256 of the executable jar"
    )
    println("Draft release v$version has $expectedName with SHA-256 $sha256")
}

fun sha256(file: File): String =
    MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

private fun prepareRelease(projectDir: File, version: String, token: String): String /* JSON result */ {
    val releaseNotes = generateReleaseNotes(projectDir, version)
    val tag = "v$version"
    val client = HttpClient.newBuilder().build()

    val getRequest = request("https://api.github.com/repos/$REPOSITORY/releases/tags/$tag", token).GET().build()
    var response = client.send(getRequest, HttpResponse.BodyHandlers.ofString())
    println("GET release by tag statusCode: ${response.statusCode()}")
    if (response.statusCode() == 200) {
        return response.body()
    }

    if (response.statusCode() == 404) {
        val body = JSONObject()
            .put("tag_name", tag)
            .put("target_commitish", "main")
            .put("name", version)
            .put("body", releaseNotes)
            .put("draft", true)
            .put("prerelease", false)
            .put("generate_release_notes", false)
            .toString()
        val postRequest = request("https://api.github.com/repos/$REPOSITORY/releases", token)
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build()
        response = client.send(postRequest, HttpResponse.BodyHandlers.ofString())
        println("POST create release statusCode: ${response.statusCode()}")
        check(response.statusCode() == 201) { "Could not create release: ${response.body()}" }
        return response.body()
    }

    throw IllegalStateException("Failed to query or create release for tag '$tag'. status=${response.statusCode()}, body=${response.body()}")
}

private fun uploadAsset(releaseId: Int, token: String, name: String, bytes: ByteArray, contentType: String, label: String) {
    deleteExistingAsset(releaseId, name, token)
    val uploadUrl = "https://uploads.github.com/repos/$REPOSITORY/releases/$releaseId/assets" +
        "?name=${urlEncode(name)}&label=${urlEncode(label)}"
    println("Uploading $name")
    val response = HttpClient.newBuilder().build().send(
        request(uploadUrl, token)
            .header("Content-Type", contentType)
            .POST(HttpRequest.BodyPublishers.ofByteArray(bytes))
            .build(),
        HttpResponse.BodyHandlers.ofString()
    )
    check(response.statusCode() == 201) { "Could not upload release asset '$name'. status=${response.statusCode()}, body=${response.body()}" }
}

private fun deleteExistingAsset(releaseId: Int, name: String, token: String) {
    val client = HttpClient.newBuilder().build()
    val response = client.send(
        request("https://api.github.com/repos/$REPOSITORY/releases/$releaseId/assets", token).GET().build(),
        HttpResponse.BodyHandlers.ofString()
    )
    if (response.statusCode() != 200) return
    val assets = JSONArray(response.body())
    for (i in 0 until assets.length()) {
        val asset = assets.getJSONObject(i)
        if (asset.getString("name").equals(name, ignoreCase = true)) {
            val deleteResponse = client.send(
                request("https://api.github.com/repos/$REPOSITORY/releases/assets/${asset.getInt("id")}", token).DELETE().build(),
                HttpResponse.BodyHandlers.ofString()
            )
            check(deleteResponse.statusCode() == 204) { "Could not replace existing asset '$name'. status=${deleteResponse.statusCode()}" }
        }
    }
}

private fun request(url: String, token: String): HttpRequest.Builder =
    HttpRequest.newBuilder()
        .uri(URI(url))
        .header("Accept", "application/vnd.github+json")
        .header("Authorization", "Bearer $token")

private fun urlEncode(value: String) = URLEncoder.encode(value, StandardCharsets.UTF_8)
