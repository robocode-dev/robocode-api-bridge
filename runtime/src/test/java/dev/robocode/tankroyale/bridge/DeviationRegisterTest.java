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
        assertFalse(sources.changelogLimits().isBlank(), "the changelog's newest entry has no Known limitations");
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
                "- Reproduction: deterministic",
                "- Lesson: Hidden names are the engine's choice.",
                "### `deliberate-badly` — A deliberate entry without a decision or wording",
                "- Status: deliberate",
                "- Analyses: AN-003",
                "- Registry causes: none",
                "- Decision: PDR-999",
                "- Reproduction: deterministic",
                "- Users see: \"only in the changelog: Scores can differ.\"",
                "- Owner: someone",
                "- Lesson: Decisions must exist.",
                "### `open-gap` — An open entry with no wording and a stray closing change",
                "- Status: open",
                "- Analyses: AN-004",
                "- Registry causes: `engine-gap`",
                "- Closed by: CH-010",
                "- Reproduction: deterministic",
                "- Lesson: Open gaps say what users see.",
                "### `open-quiet` — An entry with an unknown status, a malformed field and a repeated lesson",
                "- Status: maybe",
                "- Analyses:",
                "- Registry causes: engine-gap",
                "- Users see: not user-facing:",
                "- Reproduction: deterministic",
                "- Lesson: Reasons are required.",
                "- Lesson: Twice.",
                "- Lesson Twice",
                "### `no-causes-field` — An open entry that omits its registry causes",
                "- Status: open",
                "- Analyses: AN-004",
                "- Users see: not user-facing: affects only measurement",
                "- Reproduction: deterministic",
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
                "- Reproduction: deterministic",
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
                "- Reproduction: deterministic",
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
    void testHARN009_UnitNegative_ReportsAMissingOrMalformedReproductionAndAnUncitedCause() {
        DeviationRegister.Sources sources = new DeviationRegister.Sources(
                Set.of("AN-001", "AN-002"), Set.of("CH-010"), Set.of("PDR-006"), Set.of("KnownTest.testA"), Map.of(),
                false, "Some limits.", "- Some limits.");
        String register = String.join("\n",
                "## Entries",
                "### `open-unstated` — An open entry that does not say how it reproduces",
                "- Status: open",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Users see: not user-facing: measurement only",
                "- Lesson: Say how it reproduces.",
                "### `deliberate-vague` — A deliberate entry with an unknown reproduction",
                "- Status: deliberate",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Reproduction: sometimes, under load",
                "- Decision: PDR-006",
                "- Users see: not user-facing: measurement only",
                "- Lesson: Load is not a cause.",
                "### `intermittent-uncited` — An intermittent entry whose cause analysis it does not cite",
                "- Status: open",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Reproduction: intermittent (cause: AN-002)",
                "- Users see: not user-facing: measurement only",
                "- Lesson: Cite the cause.",
                "### `intermittent-cited` — An intermittent entry that cites its cause",
                "- Status: open",
                "- Analyses: AN-001, AN-002",
                "- Registry causes: none",
                "- Reproduction: intermittent (cause: AN-002)",
                "- Users see: not user-facing: measurement only",
                "- Lesson: A cited cause is enough for the check.",
                "### `not-established` — An entry that collects cases without a located cause",
                "- Status: open",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Reproduction: not established",
                "- Users see: not user-facing: measurement only",
                "- Lesson: Collected cases stay visible.",
                "### `closed-unstated` — A closed entry need not say how it reproduced",
                "- Status: closed",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Closed by: CH-010, `KnownTest.testA`",
                "- Lesson: The test proves the fix.",
                "### `closed-malformed` — A closed entry that says it badly",
                "- Status: closed",
                "- Analyses: AN-001",
                "- Registry causes: none",
                "- Reproduction: flaky",
                "- Closed by: CH-010, `KnownTest.testA`",
                "- Lesson: The form holds for every entry that has the field.");

        List<String> problems = DeviationRegister.problems(register, sources).stream().sorted().toList();

        assertEquals(List.of(
                "entry closed-malformed says how it reproduces neither as deterministic, intermittent (cause: AN-xxx) nor not established: flaky",
                "entry deliberate-vague says how it reproduces neither as deterministic, intermittent (cause: AN-xxx) nor not established: sometimes, under load",
                "entry intermittent-uncited is intermittent with a cause analysis it does not cite: AN-002",
                "entry open-unstated is open but does not say how it reproduces"),
                problems);
    }

    @Test
    void testHARN009_UnitNegative_ReportsARegisterWithoutEntries() {
        DeviationRegister.Sources sources = new DeviationRegister.Sources(
                Set.of(), Set.of(), Set.of(), Set.of(), Map.of(), false, "", "");

        assertEquals(List.of("the register has no Entries section with entries"),
                DeviationRegister.problems("# REG-001\n\nNo sections yet.", sources));
    }

    @Test
    void testHARN009_UnitPositive_ReadsTheKnownLimitationsOfTheChangelogsNewestEntry() {
        String dated = "# Changelog\n\n## [1.1.0] - 2026-12-17 - A release\n\n### Fixed\n\n- A fix.\n\n"
                + "### Known limitations\n\n- A limit of 1.1.0.\n\n## [1.0.0] - 2026-12-05 - First\n\n"
                + "### Known limitations\n\n- A limit of 1.0.0.\n";
        String unreleased = "# Changelog\n\n## [Unreleased]\n\n### Known limitations\n\n- A coming limit.\n\n"
                + "## [1.0.0] - 2026-12-05 - First\n\n### Known limitations\n\n- A limit of 1.0.0.\n";

        assertEquals("- A limit of 1.1.0.", DeviationRegister.changelogLimits(dated).trim(),
                "a release being prepared states its limits in its dated entry");
        assertEquals("- A coming limit.", DeviationRegister.changelogLimits(unreleased).trim());
        assertEquals("- A coming limit.", DeviationRegister.changelogLimits(unreleased.replace("\n", "\r\n")).trim(),
                "a changelog checked out with Windows line endings is read too");
    }

    @Test
    void testHARN009_UnitNegative_DoesNotReadTheKnownLimitationsOfAnOlderEntry() {
        String withoutLimits = "# Changelog\n\n## [1.1.0] - 2026-12-17 - A release\n\n### Fixed\n\n- A fix.\n\n"
                + "## [1.0.0] - 2026-12-05 - First\n\n### Known limitations\n\n- A limit of 1.0.0.\n";

        assertEquals("", DeviationRegister.changelogLimits(withoutLimits),
                "an older release's limits do not count as stated for the newest entry");
        assertEquals("", DeviationRegister.changelogLimits("# Changelog\n\nNo entries yet.\n"));
    }
}
