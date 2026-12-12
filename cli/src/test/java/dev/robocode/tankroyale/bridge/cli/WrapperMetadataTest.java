package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.ByteBuffer;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for PKG-013: the bot and team metadata the wrapper writes is valid JSON in
 * UTF-8 that reads back as the robot's own text, and the author is trimmed and kept within the
 * Bot API's length limit without splitting a character.
 * <p>
 * The expected values are the literal inputs, read back with the tests' own strict JSON reader,
 * so the wrapper's escaping is never used to build what it is checked against.
 */
class WrapperMetadataTest {

    /** Tank Royale's {@code BotInfo.MAX_AUTHOR_LENGTH}. */
    private static final int BOT_API_AUTHOR_LIMIT = 50;

    private static final String AWKWARD = "Says \"hi\" \\ to C:\\robots\nTab\there, bell\u0007, Søren's ☃ and \uD83E\uDD16";

    @TempDir
    Path temp;

    /**
     * Reads a metadata file as strict UTF-8 JSON. The wrapper also escapes every character outside
     * printable ASCII, so the file reads the same whatever charset a reader assumes.
     */
    private static Map<String, Object> readStrictUtf8Json(Path file) throws Exception {
        for (byte b : Files.readAllBytes(file)) {
            assertTrue(b >= 0x20 || b == '\n', file.getFileName() + " holds a raw control or non-ASCII byte " + (b & 0xff));
        }
        String text = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(Files.readAllBytes(file)))
                .toString();
        return JsonReader.object(JsonReader.read(text));
    }

    private Map<String, Object> botJson(String author, String description) throws Exception {
        Path botDir = Files.createDirectories(temp.resolve("sample.Wrïter_1.0"));
        RobotWrapper.RobotProperties properties = new RobotWrapper.RobotProperties();
        // A Java class name may hold non-ASCII letters, and the name and member fields come from it.
        properties.classname = "sample.Wrïter";
        properties.version = "1.0 \"beta\"";
        properties.author = author;
        properties.description = description;
        properties.webpage = "http://example.invalid/robots?a=1&b=\"2\"";
        RobotWrapper.createJsonFile(botDir, properties);
        return readStrictUtf8Json(botDir.resolve("sample.Wrïter_1.0.json"));
    }

    @Test
    @DisplayName("PKG-013 positive: bot and team metadata read back as the robot's own text, with the author trimmed")
    void testPKG013_UnitPositive_MetadataReadsBackAsWrittenWithTrimmedAuthor() throws Exception {
        Map<String, Object> bot = botJson("  \tJürgen Ølstrøm  \n", AWKWARD);

        assertEquals(AWKWARD, bot.get("description"));
        assertEquals("1.0 \"beta\"", bot.get("version"));
        assertEquals("http://example.invalid/robots?a=1&b=\"2\"", bot.get("homepage"));
        assertEquals(List.of("Jürgen Ølstrøm"), bot.get("authors"));
        assertEquals("Wrïter", bot.get("name"));
        assertEquals("sample.Wrïter", bot.get("teamMemberName"));

        Path teamDir = Files.createDirectories(temp.resolve("Crew"));
        RobotWrapper.createTeamJsonFile(teamDir, "Crew", AWKWARD, "2.0", "   Team Ünïcode   ",
                List.of("sample.Writer_1.0", "sample.Writer_1.0-Crew-member-2"));
        Map<String, Object> team = readStrictUtf8Json(teamDir.resolve("Crew.json"));

        assertEquals("Crew", team.get("name"));
        assertEquals(AWKWARD, team.get("description"));
        assertEquals(List.of("Team Ünïcode"), team.get("authors"));
        assertEquals(List.of("sample.Writer_1.0", "sample.Writer_1.0-Crew-member-2"), team.get("teamMembers"));
    }

    @Test
    @DisplayName("PKG-013 negative: a long author is cut to the Bot API's limit without splitting a character, and text cannot add fields")
    void testPKG013_UnitNegative_LongAuthorIsCutWholeAndTextAddsNoFields() throws Exception {
        // Forty-nine letters, then a character outside the basic plane that would straddle the limit.
        String letters = "Abcdefghij".repeat(4) + "Klmnopqrs";
        String author = "  " + letters + "\uD83E\uDD16 and more after the limit  ";

        Map<String, Object> bot = botJson(author, "\", \"injected\": \"yes");

        String written = (String) ((List<?>) bot.get("authors")).get(0);
        assertTrue(written.length() <= BOT_API_AUTHOR_LIMIT, "author is " + written.length() + " chars");
        assertEquals(letters, written, "the cut falls before the character it would have split");
        assertFalse(Character.isSurrogate(written.charAt(written.length() - 1)), "a half character was written");
        assertEquals(Set.of("name", "version", "authors", "description", "homepage", "platform", "language", "teamMemberName"),
                bot.keySet(), "description text added or removed a field");
        assertEquals("\", \"injected\": \"yes", bot.get("description"));
    }
}
