package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** HARN-009: the deviation register (REG-001) accounts for every known difference and agrees with the user-facing limits. */
class DeviationRegisterTest {

    @Test
    void testHARN009_UnitPositive_RegisterAccountsForEveryAnalysisAndRegistryCauseAndAgreesWithTheLimits() throws Exception {
        Path root = Path.of(System.getProperty("repository.root"));
        DeviationRegister.Sources sources = DeviationRegister.read(root);

        List<String> problems = DeviationRegister.problems(
                Files.readString(root.resolve("docs/parity/deviation-register.md")), sources);

        assertFalse(sources.activeAnalyses().isEmpty(), "no active analysis was found, so none could be checked");
        assertFalse(sources.registryCauses().isEmpty(), "no registry diagnosis was found, so none could be checked");
        assertFalse(sources.guideLimits().isBlank(), "the guide has no Compatibility limits section");
        assertFalse(sources.changelogLimits().isBlank(), "the changelog's Unreleased section has no Known limitations");
        assertTrue(sources.tests().contains("DeviationRegisterTest.testHARN009_UnitPositive_RegisterAccountsForEveryAnalysisAndRegistryCauseAndAgreesWithTheLimits"),
                "the repository's tests were not found, so no named test could be checked");
        assertTrue(problems.isEmpty(), "The deviation register disagrees with its sources:\n" + String.join("\n", problems));
    }

    @Test
    void testHARN009_UnitNegative_ReportsMissingStrayMalformedAndInconsistentEntries() {
        DeviationRegister.Sources sources = new DeviationRegister.Sources(
                Set.of("AN-001", "AN-002", "AN-003", "AN-004", "AN-005", "AN-006"),
                Set.of("CH-010"),
                Set.of("PDR-006"),
                Set.of("KnownTest.testA"),
                Map.of("bridge-fixed", "bridge", "engine-gap", "tank-royale", "unlisted-bridge", "wrapper",
                        "robot-bug", "robot", "pool", "harness"),
                true,
                "Robots that read an opponent's real name behave differently.",
                "- Scores can differ.\n- Robots that use an opponent's real name differ.");
        String register = String.join("\n",
                "# REG-001",
                "### `ignored-before-sections` — Not inside a section",
                "- Status: whatever",
                "## Entries",
                "### `bridge-fixed` — A fixed bridge defect",
                "- Status: closed",
                "- Analyses: AN-001",
                "- Registry causes: `bridge-fixed`",
                "- Closed by: CH-010, `KnownTest.testA`",
                "- Lesson: Check the order of positional arguments.",
                "### `closed-badly` — A closed entry that names nothing that exists",
                "- Status: closed",
                "- Analyses: AN-001, AN-999, AN 2",
                "- Registry causes: none",
                "- Closed by: CH-404, `NoSuchTest.testB`",
                "- Users see: \"Scores can differ.\"",
                "- Lesson: First sentence. Second sentence.",
                "### `closed-without-test` — Closed by a commit alone",
                "- Status: closed",
                "- Analyses: AN-002",
                "- Registry causes: `engine-gap`, `invented-cause`",
                "- Closed by: `abc1234`",
                "- Lesson: no full stop",
                "### `names` — A deliberate entry with its wording in both limits",
                "- Status: deliberate",
                "- Analyses: AN-002",
                "- Registry causes: none",
                "- Decision: PDR-006",
                "- Users see: \"an opponent's real   name\"",
                "- Lesson: Hidden names are the engine's choice.",
                "### `deliberate-badly` — A deliberate entry without a decision or wording",
                "- Status: deliberate",
                "- Analyses: AN-003",
                "- Registry causes: none",
                "- Decision: PDR-999",
                "- Users see: \"only in the changelog: Scores can differ.\"",
                "- Owner: someone",
                "- Lesson: Decisions must exist.",
                "### `open-gap` — An open entry with no wording and a stray closing change",
                "- Status: open",
                "- Analyses: AN-004",
                "- Registry causes: `engine-gap`",
                "- Closed by: CH-010",
                "- Lesson: Open gaps say what users see.",
                "### `open-quiet` — An entry with an unknown status, a malformed field and a repeated lesson",
                "- Status: maybe",
                "- Analyses:",
                "- Registry causes: engine-gap",
                "- Users see: not user-facing:",
                "- Lesson: Reasons are required.",
                "- Lesson: Twice.",
                "- Lesson Twice",
                "### `no-causes-field` — An open entry that omits its registry causes",
                "- Status: open",
                "- Analyses: AN-004",
                "- Users see: not user-facing: affects only measurement",
                "- Lesson: The field is required.",
                "### Bad heading without a key",
                "- Status: open",
                "this line is prose and is ignored",
                "-Status: malformed",
                "## Analyses that record no difference",
                "### `robot-own-error` — The robot's own error",
                "- Analyses: AN-001, AN-005",
                "- Status: open",
                "### `names` — A reason reusing an entry's key",
                "- Analyses: AN-005");

        List<String> problems = DeviationRegister.problems(register, sources).stream().sorted().toList();

        assertEquals(List.of(
                "AN-001 is classified as recording no difference but is also in [entry bridge-fixed, entry closed-badly, reason robot-own-error]",
                "AN-005 is classified as recording no difference but is also in [reason robot-own-error, reason names]",
                "AN-006 is neither cited by an entry nor classified under a reason",
                "entry closed-badly has a lesson that is not one sentence",
                "entry closed-badly has an analysis that is not an AN identity: AN 2",
                "entry closed-badly is closed, so it is not a user-facing limit",
                "entry closed-badly names a change that does not exist: CH-404",
                "entry closed-badly names a test that does not exist: NoSuchTest.testB",
                "entry closed-badly names an analysis that is not active: AN-999",
                "entry closed-without-test has a lesson that is not one sentence",
                "entry closed-without-test is closed but names no test",
                "entry closed-without-test names a registry cause no diagnosis records: invented-cause",
                "entry deliberate-badly has an unknown field: Owner",
                "entry deliberate-badly names a decision that does not exist: PDR-999",
                "entry deliberate-badly's wording is not in the changelog's known limitations: only in the changelog: Scores can differ.",
                "entry deliberate-badly's wording is not in the guide's compatibility limits: only in the changelog: Scores can differ.",
                "entry no-causes-field has no registry causes field; write none if no registry case has its cause",
                "entry open-gap is open but does not say what users see",
                "entry open-gap is open but names what closed it",
                "entry open-quiet has registry causes that are not a list of `cause` names: engine-gap",
                "entry open-quiet has status 'maybe', not open, closed or deliberate",
                "entry open-quiet names no analysis",
                "malformed heading, expected ### `key` — title: ### Bad heading without a key",
                "names has more than one heading",
                "open-quiet has a malformed field line: - Lesson Twice",
                "open-quiet has more than one Lesson field",
                "reason robot-own-error has a field other than Analyses: Status",
                "registry cause unlisted-bridge (owner wrapper) has no entry; add it to an entry's registry causes",
                "the parity registry has unresolved cases with no diagnosis, and no entry's registry causes is undiagnosed unresolved cases"),
                problems);
    }

    @Test
    void testHARN009_UnitNegative_ReportsMissingFieldsUnquotedWordingAndUnexpectedSections() {
        DeviationRegister.Sources sources = new DeviationRegister.Sources(
                Set.of("AN-001"), Set.of(), Set.of("PDR-006"), Set.of("KnownTest.testA"), Map.of(), false,
                "Some limits.", "- Some limits.");
        String register = String.join("\n",
                "## Format",
                "### `format-example` — Headings in the format section are prose",
                "- Status: whatever",
                "## Entries",
                "### `no-lesson` — An open entry without a lesson",
                "- Status: open",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Users see: not user-facing:",
                "### `closed-bare` — A closed entry without its closing field",
                "- Status: closed",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Lesson: Closing needs evidence.",
                "### `closed-test-only` — A closed entry that names a test but no change",
                "- Status: closed",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Closed by: `KnownTest.testA`",
                "- Lesson: Closing needs a change.",
                "### `deliberate-bare` — A deliberate entry without a decision field",
                "- Status: deliberate",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Users see: Some limits.",
                "- Lesson: Deliberate needs a decision.",
                "## Notes",
                "### `hidden` — An entry under a section the check does not read",
                "- Status: open");

        List<String> problems = DeviationRegister.problems(register, sources).stream().sorted().toList();

        assertEquals(List.of(
                "entry closed-bare is closed but names no change and test",
                "entry closed-test-only is closed but names no change or commit",
                "entry deliberate-bare is deliberate but names no decision",
                "entry deliberate-bare says what users see neither as \"quoted wording\" nor as not user-facing: with a reason",
                "entry no-lesson has no lesson",
                "entry no-lesson is not user-facing without a reason",
                "unexpected section, expected Entries, Analyses that record no difference or [Format]: ## Notes"),
                problems);
    }

    @Test
    void testHARN009_UnitNegative_ReportsARegisterWithoutEntries() {
        DeviationRegister.Sources sources = new DeviationRegister.Sources(
                Set.of(), Set.of(), Set.of(), Set.of(), Map.of(), false, "", "");

        assertEquals(List.of("the register has no Entries section with entries"),
                DeviationRegister.problems("# REG-001\n\nNo sections yet.", sources));
    }
}
