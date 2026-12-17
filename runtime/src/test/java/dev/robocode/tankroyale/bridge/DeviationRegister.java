package dev.robocode.tankroyale.bridge;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Reads the deviation register (REG-001) and reports where it disagrees with the analyses, the parity registry, the
 * user-facing limits or itself (HARN-009). The register page states its format in prose; a change here changes it.
 */
final class DeviationRegister {

    static final String ENTRIES = "Entries";
    static final String NO_DIFFERENCE = "Analyses that record no difference";
    /** The page's other sections; any further section is reported, so entries under it cannot be skipped unseen. */
    static final Set<String> PROSE_SECTIONS = Set.of("Format");
    static final String UNDIAGNOSED = "undiagnosed unresolved cases";
    static final String NOT_USER_FACING = "not user-facing:";

    /** Registry owners whose causes are outside the engines, so their cases need no register entry. */
    static final Set<String> OUTSIDE_OWNERS = Set.of("robot", "harness", "collection");

    /** The parity registry's unresolved statuses, as {@code parity_registry.UNRESOLVED_STATUSES} defines them. */
    static final Set<String> UNRESOLVED_STATUSES = Set.of(
            "DISCREPANCY (errors)", "DISCREPANCY (score)", "DISCREPANCY (no score)", "DISCREPANCY (outcome)",
            "CONFIRMED (score)", "FAIL (RC)", "FAIL (TR)", "FAIL (both)");

    private static final Pattern SECTION = Pattern.compile("^## (.+?)\\s*$");
    private static final Pattern HEADING = Pattern.compile("^### `([a-z0-9]+(?:-[a-z0-9.]+)*)` — \\S.*$");
    private static final Pattern FIELD = Pattern.compile("^- ([A-Z][a-z]+(?: [a-z]+)*):(?: (.*)|)$");
    private static final Pattern ANALYSIS = Pattern.compile("AN-\\d{3}");
    private static final Pattern CHANGE = Pattern.compile("CH-\\d{3}");
    private static final Pattern COMMIT = Pattern.compile("`[0-9a-f]{7,40}`");
    private static final Pattern TEST = Pattern.compile("`(\\w+)\\.(\\w+)`");
    private static final Pattern DECISION = Pattern.compile("(?:ADR|IDR|PDR)-\\d{3}");
    private static final Pattern CAUSE = Pattern.compile("`([^`]+)`");
    private static final Pattern WORDING = Pattern.compile("^\"([^\"]+)\"$");
    private static final Pattern REPRODUCTION = Pattern.compile(
            "deterministic|intermittent \\(cause: (AN-\\d{3})\\)|not established");
    private static final Pattern SENTENCE_BREAK = Pattern.compile("[.!?] +[A-Z`(]");

    private static final Set<String> ENTRY_FIELDS = Set.of(
            "Status", "Analyses", "Registry causes", "Reproduction", "Closed by", "Decision", "Users see", "Lesson");

    /** Everything the register is checked against. */
    record Sources(Set<String> activeAnalyses, Set<String> changes, Set<String> decisions, Set<String> tests,
                   Map<String, String> registryCauses, boolean undiagnosedUnresolvedCases,
                   String guideLimits, String changelogLimits) {
    }

    private DeviationRegister() {
    }

    /** Every disagreement between the register and its sources, and every malformed or inconsistent entry. */
    static List<String> problems(String register, Sources sources) {
        List<String> problems = new ArrayList<>();
        Map<String, Map<String, String>> entries = new LinkedHashMap<>();
        Map<String, Map<String, String>> reasons = new LinkedHashMap<>();
        parse(register, entries, reasons, problems);

        Map<String, List<String>> citedBy = new TreeMap<>();
        Set<String> coveredCauses = new HashSet<>();
        boolean undiagnosedCovered = false;
        for (Map.Entry<String, Map<String, String>> entry : entries.entrySet()) {
            String key = entry.getKey();
            Map<String, String> fields = entry.getValue();
            String where = "entry " + key;
            for (String field : fields.keySet()) {
                if (!ENTRY_FIELDS.contains(field)) problems.add(where + " has an unknown field: " + field);
            }
            String status = fields.getOrDefault("Status", "");
            if (!Set.of("open", "closed", "deliberate").contains(status)) {
                problems.add(where + " has status '" + status + "', not open, closed or deliberate");
            }
            List<String> cited = analyses(where, fields.get("Analyses"), sources, problems);
            for (String analysis : cited) {
                citedBy.computeIfAbsent(analysis, a -> new ArrayList<>()).add(where);
            }
            checkReproduction(where, status, fields.get("Reproduction"), cited, problems);
            String lesson = fields.get("Lesson");
            if (lesson == null || lesson.isBlank()) {
                problems.add(where + " has no lesson");
            } else if (!lesson.endsWith(".") || SENTENCE_BREAK.matcher(lesson).find()) {
                problems.add(where + " has a lesson that is not one sentence");
            }
            String causes = fields.get("Registry causes");
            if (causes == null) {
                problems.add(where + " has no registry causes field; write none if no registry case has its cause");
            } else if (!causes.equals("none")) {
                if (causes.contains(UNDIAGNOSED)) undiagnosedCovered = true;
                Matcher cause = CAUSE.matcher(causes);
                if (!causes.matches("(?:`[^`]+`|" + UNDIAGNOSED + ")(?:, (?:`[^`]+`|" + UNDIAGNOSED + "))*")) {
                    problems.add(where + " has registry causes that are not a list of `cause` names: " + causes);
                }
                while (cause.find()) {
                    if (!sources.registryCauses().containsKey(cause.group(1))) {
                        problems.add(where + " names a registry cause no diagnosis records: " + cause.group(1));
                    }
                    coveredCauses.add(cause.group(1));
                }
            }
            checkStatusFields(where, status, fields, sources, problems);
        }

        for (Map.Entry<String, Map<String, String>> reason : reasons.entrySet()) {
            String where = "reason " + reason.getKey();
            for (String field : reason.getValue().keySet()) {
                if (!field.equals("Analyses")) problems.add(where + " has a field other than Analyses: " + field);
            }
            for (String analysis : analyses(where, reason.getValue().get("Analyses"), sources, problems)) {
                citedBy.computeIfAbsent(analysis, a -> new ArrayList<>()).add(where);
            }
        }

        for (String analysis : sources.activeAnalyses()) {
            List<String> places = citedBy.getOrDefault(analysis, List.of());
            long asReason = places.stream().filter(p -> p.startsWith("reason ")).count();
            if (places.isEmpty()) {
                problems.add(analysis + " is neither cited by an entry nor classified under a reason");
            } else if (asReason > 0 && places.size() > 1) {
                problems.add(analysis + " is classified as recording no difference but is also in " + places);
            }
        }
        for (Map.Entry<String, String> cause : new TreeMap<>(sources.registryCauses()).entrySet()) {
            if (!OUTSIDE_OWNERS.contains(cause.getValue()) && !coveredCauses.contains(cause.getKey())) {
                problems.add("registry cause " + cause.getKey() + " (owner " + cause.getValue()
                        + ") has no entry; add it to an entry's registry causes");
            }
        }
        if (sources.undiagnosedUnresolvedCases() && !undiagnosedCovered) {
            problems.add("the parity registry has unresolved cases with no diagnosis, and no entry's registry causes is "
                    + UNDIAGNOSED);
        }
        return problems;
    }

    /**
     * A difference enters the register only after it reproduces (PDR-009), so every open and
     * deliberate entry says how: every repetition, or only some with the analysis of the cause.
     * Whether that analysis names a cause rather than load alone, and whether "not established"
     * is used only for cases without a located cause, is checked in review.
     */
    private static void checkReproduction(String where, String status, String reproduction, List<String> cited,
                                          List<String> problems) {
        if (reproduction == null) {
            if (status.equals("open") || status.equals("deliberate")) {
                problems.add(where + " is " + status + " but does not say how it reproduces");
            }
            return;
        }
        Matcher form = REPRODUCTION.matcher(reproduction);
        if (!form.matches()) {
            problems.add(where + " says how it reproduces neither as deterministic, intermittent (cause: AN-xxx)"
                    + " nor not established: " + reproduction);
        } else if (form.group(1) != null && !cited.contains(form.group(1))) {
            problems.add(where + " is intermittent with a cause analysis it does not cite: " + form.group(1));
        }
    }

    private static void checkStatusFields(String where, String status, Map<String, String> fields, Sources sources,
                                          List<String> problems) {
        String closedBy = fields.get("Closed by");
        String decision = fields.get("Decision");
        String usersSee = fields.get("Users see");
        if (status.equals("closed")) {
            if (closedBy == null) {
                problems.add(where + " is closed but names no change and test");
            } else {
                Matcher change = CHANGE.matcher(closedBy);
                boolean named = COMMIT.matcher(closedBy).find();
                while (change.find()) {
                    named = true;
                    if (!sources.changes().contains(change.group())) {
                        problems.add(where + " names a change that does not exist: " + change.group());
                    }
                }
                if (!named) problems.add(where + " is closed but names no change or commit");
                Matcher test = TEST.matcher(closedBy);
                boolean tested = false;
                while (test.find()) {
                    tested = true;
                    String name = test.group(1) + "." + test.group(2);
                    if (!sources.tests().contains(name)) problems.add(where + " names a test that does not exist: " + name);
                }
                if (!tested) problems.add(where + " is closed but names no test");
            }
            if (usersSee != null) problems.add(where + " is closed, so it is not a user-facing limit");
        } else if (closedBy != null) {
            problems.add(where + " is " + status + " but names what closed it");
        }
        if (status.equals("deliberate")) {
            if (decision == null || !DECISION.matcher(decision).find()) {
                problems.add(where + " is deliberate but names no decision");
            } else {
                Matcher id = DECISION.matcher(decision);
                while (id.find()) {
                    if (!sources.decisions().contains(id.group())) {
                        problems.add(where + " names a decision that does not exist: " + id.group());
                    }
                }
            }
        }
        if (status.equals("open") || status.equals("deliberate")) {
            if (usersSee == null) {
                problems.add(where + " is " + status + " but does not say what users see");
            } else if (usersSee.startsWith(NOT_USER_FACING)) {
                if (usersSee.substring(NOT_USER_FACING.length()).isBlank()) {
                    problems.add(where + " is not user-facing without a reason");
                }
            } else {
                Matcher wording = WORDING.matcher(usersSee);
                if (!wording.matches()) {
                    problems.add(where + " says what users see neither as \"quoted wording\" nor as "
                            + NOT_USER_FACING + " with a reason");
                } else {
                    String phrase = normalize(wording.group(1));
                    if (!normalize(sources.guideLimits()).contains(phrase)) {
                        problems.add(where + "'s wording is not in the guide's compatibility limits: " + phrase);
                    }
                    if (!normalize(sources.changelogLimits()).contains(phrase)) {
                        problems.add(where + "'s wording is not in the changelog's known limitations: " + phrase);
                    }
                }
            }
        }
    }

    private static List<String> analyses(String where, String field, Sources sources, List<String> problems) {
        List<String> analyses = new ArrayList<>();
        if (field == null || field.isBlank()) {
            problems.add(where + " names no analysis");
            return analyses;
        }
        for (String item : field.split(",")) {
            String id = item.trim();
            if (!ANALYSIS.matcher(id).matches()) {
                problems.add(where + " has an analysis that is not an AN identity: " + id);
            } else if (!sources.activeAnalyses().contains(id)) {
                problems.add(where + " names an analysis that is not active: " + id);
            } else {
                analyses.add(id);
            }
        }
        return analyses;
    }

    private static void parse(String register, Map<String, Map<String, String>> entries,
                              Map<String, Map<String, String>> reasons, List<String> problems) {
        Map<String, Map<String, String>> section = null;
        Map<String, String> current = null;
        String currentKey = null;
        for (String line : register.split("\\R")) {
            Matcher sectionHeading = SECTION.matcher(line);
            if (sectionHeading.matches()) {
                String name = sectionHeading.group(1);
                section = name.equals(ENTRIES) ? entries : name.equals(NO_DIFFERENCE) ? reasons : null;
                if (section == null && !PROSE_SECTIONS.contains(name)) {
                    problems.add("unexpected section, expected " + ENTRIES + ", " + NO_DIFFERENCE + " or " + PROSE_SECTIONS
                            + ": " + line);
                }
                current = null;
                continue;
            }
            if (section == null) continue;
            if (line.startsWith("### ")) {
                Matcher heading = HEADING.matcher(line);
                if (!heading.matches()) {
                    problems.add("malformed heading, expected ### `key` — title: " + line);
                    current = null;
                    continue;
                }
                currentKey = heading.group(1);
                if (entries.containsKey(currentKey) || reasons.containsKey(currentKey)) {
                    problems.add(currentKey + " has more than one heading");
                }
                current = new LinkedHashMap<>();
                section.put(currentKey, current);
                continue;
            }
            if (current == null || !line.startsWith("- ")) continue;
            Matcher field = FIELD.matcher(line);
            if (!field.matches()) {
                problems.add(currentKey + " has a malformed field line: " + line);
            } else if (current.put(field.group(1), Objects.toString(field.group(2), "").trim()) != null) {
                problems.add(currentKey + " has more than one " + field.group(1) + " field");
            }
        }
        if (entries.isEmpty()) problems.add("the register has no " + ENTRIES + " section with entries");
    }

    private static String normalize(String text) {
        return text.replaceAll("\\s+", " ").trim();
    }

    /** Reads every source from a repository checkout. */
    static Sources read(Path root) throws IOException {
        Set<String> active = new TreeSet<>();
        try (Stream<Path> files = Files.list(root.resolve("docs/analysis"))) {
            for (Path file : (Iterable<Path>) files.filter(f -> f.getFileName().toString().matches("AN-\\d{3}-.*\\.md"))::iterator) {
                String text = Files.readString(file);
                String frontMatter = text.startsWith("---") ? text.substring(0, text.indexOf("\n---", 3)) : "";
                if (frontMatter.contains("\nstatus: active")) active.add(file.getFileName().toString().substring(0, 6));
            }
        }
        Set<String> changes = new HashSet<>();
        Matcher ledger = Pattern.compile("\\{id: (CH-\\d{3}), kind: numeric, state: (?:live|retired)")
                .matcher(Files.readString(root.resolve(".clue/id-ledger.yaml")));
        while (ledger.find()) changes.add(ledger.group(1));
        Set<String> decisions = new HashSet<>();
        try (Stream<Path> files = Files.list(root.resolve("docs/decisions"))) {
            files.map(f -> f.getFileName().toString()).filter(n -> DECISION.matcher(n).lookingAt())
                    .forEach(n -> decisions.add(n.substring(0, 7)));
        }
        Map<String, String> causes = new HashMap<>();
        boolean undiagnosed = false;
        JSONObject subjects = new JSONObject(Files.readString(root.resolve("compat-test/parity-registry.json")))
                .getJSONObject("subjects");
        for (String name : subjects.keySet()) {
            JSONObject subject = subjects.getJSONObject(name);
            JSONArray events = subject.optJSONArray("diagnosis_events");
            if (events == null || events.isEmpty()) {
                if (UNRESOLVED_STATUSES.contains(subject.optString("status"))) undiagnosed = true;
                continue;
            }
            for (int i = 0; i < events.length(); i++) {
                JSONObject event = events.getJSONObject(i);
                // A cause any event places inside the engines needs an entry, whatever its other events say.
                causes.merge(event.getString("cause"), event.getString("owner"),
                        (known, owner) -> OUTSIDE_OWNERS.contains(known) ? owner : known);
            }
        }
        return new Sources(active, changes, decisions, ObservableSurfaceMap.testsIn(root), causes, undiagnosed,
                section(Files.readString(root.resolve("guide/README.md")), "## Compatibility limits", "## "),
                changelogLimits(Files.readString(root.resolve("CHANGELOG.md"))));
    }

    /**
     * The known limitations of the changelog's newest entry: the Unreleased entry between releases, and the dated entry
     * of the version being released while a release is prepared, which takes the Unreleased entry's place at the top.
     */
    static String changelogLimits(String changelog) {
        String text = changelog.replace("\r\n", "\n");
        int start = text.indexOf("\n## ");
        if (start < 0) return "";
        int headingEnd = text.indexOf('\n', start + 1);
        if (headingEnd < 0) return "";
        int end = text.indexOf("\n## ", headingEnd);
        String newestEntry = end < 0 ? text.substring(headingEnd) : text.substring(headingEnd, end);
        return section(newestEntry, "### Known limitations", "### ");
    }

    /** The text after a heading line up to the next heading that starts with {@code next}, or empty. */
    static String section(String text, String heading, String next) {
        int start = text.indexOf("\n" + heading + "\n");
        if (start < 0) return "";
        start += heading.length() + 2;
        int end = text.indexOf("\n" + next, start);
        return end < 0 ? text.substring(start) : text.substring(start, end);
    }
}
