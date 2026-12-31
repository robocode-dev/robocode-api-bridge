#!/usr/bin/env python3
"""
Automated compatibility test for the Robocode -> Tank Royale API bridge.

For every legacy robot jar in the LiteRumble collection, this script:

  1. Runs a classic Robocode battle (robot vs. itself) via the Robocode Control API
     (driven by RcBattleWorker.java in a separate JVM).
  2. Wraps the same jar with the bridge's command and runs the identical setup
     on Tank Royale via the Battle Runner API (driven by TrBattleWorker.java).
  3. Records scores and errors on both sides, writes per-robot error logs to
     errors/robocode/<robot>.log and errors/tank-royale/<robot>.log, and maintains
     a master markdown report (compatibility_report.md).

Progress is checkpointed to test_progress.json after every robot; re-running the
script resumes from the first untested robot. Use --force to re-test everything,
or --retry-failed to re-test only robots that previously failed/errored.

Team jars (teamrumble) are staged as grouped Tank Royale team entries, so the two engines
run the same member roster rather than treating a team as a flat list of bots.

Usage examples:
  python compat_test.py                                # test everything, resume-aware
  python compat_test.py --collections roborumble --limit 20
  python compat_test.py --only Waylander --rounds 5
  python compat_test.py --report-only                  # just regenerate the report
"""

import argparse
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import zipfile
from datetime import datetime, timezone
from pathlib import Path

from parity_registry import (
    add_diagnosis,
    compare_errors,
    diagnosis_for_cause,
    error_signatures,
    is_unresolved,
    load_registry,
    save_registry,
    score_gap_confirmed,
    sha256_file,
    signature_keys,
    sync_state,
)

# ----------------------------------------------------------------------------------
# Configuration (override with CLI options or environment variables)
# ----------------------------------------------------------------------------------

BASE_DIR = Path(__file__).resolve().parent
TANK_ROYALE_HOME = Path(os.environ.get("COMPAT_TANK_ROYALE_HOME", r"C:\Code\tank-royale"))
SKIPPED_TURN_TELEMETRY_PROPERTY = "robocode.bridge.skippedTurnTelemetry"
SKIPPED_TURN_READY_RE = re.compile(r"^BRIDGE_SKIPPED_TURN_TELEMETRY_READY botId=(\d+)\s*$")
SKIPPED_TURN_EVENT_RE = re.compile(
    r"^BRIDGE_SKIPPED_TURN botId=(\d+) round=(\d+) turn=(\d+)\s*$")
SKIPPED_TURN_COMPLETE_RE = re.compile(
    r"^BRIDGE_SKIPPED_TURN_TELEMETRY_COMPLETE botId=(\d+) eventCount=(\d+)\s*$")


BRIDGE_ROOT = BASE_DIR.parent
BRIDGE_VERSION = (BRIDGE_ROOT / "VERSION").read_text(encoding="utf-8").strip()


def local_bot_api_jar():
    """Returns the locally built Bot API jar, or the expected path when it has not been built."""
    libs = TANK_ROYALE_HOME / "bot-api" / "java" / "build" / "libs"
    jars = [path for path in libs.glob("robocode-tankroyale-bot-api-*.jar")
            if not path.name.endswith(("-javadoc.jar", "-sources.jar"))]
    if jars:
        return str(max(jars, key=lambda path: path.stat().st_mtime))
    return str(libs / "robocode-tankroyale-bot-api-local.jar")

DEFAULTS = {
    "collection_dir": os.environ.get("COMPAT_COLLECTION_DIR", r"C:\Code\LiteRumble robots"),
    "robocode_home": os.environ.get("COMPAT_ROBOCODE_HOME", r"C:\robocode"),
    "runner_jar": os.environ.get(
        "COMPAT_RUNNER_JAR",
        str(TANK_ROYALE_HOME / "runner" / "examples" / "lib" / "robocode-tankroyale-runner.jar")),
    # The bridge's runtime library and its released command (`gradlew :runtime:jar :cli:fatJar`).
    "bridge_api_jar": os.environ.get(
        "COMPAT_BRIDGE_API_JAR",
        str(BRIDGE_ROOT / "runtime" / "build" / "libs" / f"robocode-api-bridge-runtime-{BRIDGE_VERSION}.jar")),
    "wrapper_jar": os.environ.get(
        "COMPAT_WRAPPER_JAR",
        str(BRIDGE_ROOT / "cli" / "build" / "libs" / f"robocode-api-bridge-{BRIDGE_VERSION}.jar")),
    # The bridge uses a locally built Bot API and runner from the same Tank Royale revision;
    # override only with another matched local pair. Build the API with
    # `gradlew :bot-api:java:publishToMavenLocal` and runner with `:runner:copyRunnerJar`.
    # (0.33.1 had an event-queue bug dropping deferred same-priority events, e.g. every
    # other scan event for bots that call blocking methods inside onScannedRobot.)
    "bot_api_jar": os.environ.get(
        "COMPAT_BOT_API_JAR",
        local_bot_api_jar()),
    # Classic Robocode installs a SecurityManager to sandbox robots. JDK 24 removed
    # SecurityManager support outright, so -Djava.security.manager=allow is no longer a
    # deprecation warning but a fatal VM error, and the classic side cannot start at all.
    # The classic worker therefore runs on its own JDK; the Tank Royale side does not care.
    "rc_java": os.environ.get("COMPAT_RC_JAVA", ""),
}

# Where a JDK old enough to still support a SecurityManager is likely to be installed.
# Every match is probed and the newest usable one wins, so the order here decides nothing:
# add a location without worrying about where it goes.
RC_JAVA_SEARCH_GLOBS = (
    r"C:\Program Files\Eclipse Adoptium\jdk-*\bin\java.exe",
    r"C:\Program Files\Java\jdk-*\bin\java.exe",
    r"C:\Program Files\Microsoft\jdk-*\bin\java.exe",
    r"C:\Program Files\Zulu\zulu-*\bin\java.exe",
    "/usr/lib/jvm/*/bin/java",
    "/Library/Java/JavaVirtualMachines/*/Contents/Home/bin/java",
    os.path.expanduser("~/.sdkman/candidates/java/*/bin/java"),
)
RC_JAVA_MIN_FEATURE = 12  # the first release that knows -Djava.security.manager=allow; on 11 the robots stand still
RC_JAVA_MAX_FEATURE = 23  # the last release that still allowed a SecurityManager

# LiteRumble currently accepts these classic Robocode client versions. Keep this
# list aligned with robo-code/literumble/structures.py; the collection is ranked
# by the classic client, so an unrecognised install must not create evidence.
LITERUMBLE_ALLOWED_ROBOCODE_CLIENTS = ("1.10.3", "1.11.0", "1.11.1")

DATA_DIR = Path(os.environ.get("COMPAT_DATA_DIR", BASE_DIR))
STATE_FILE = DATA_DIR / "test_progress.json"
REPORT_FILE = DATA_DIR / "compatibility_report.md"
ERRORS_DIR = DATA_DIR / "errors"
WORK_DIR = Path(os.environ.get("COMPAT_WORK_DIR", BASE_DIR / "work"))

RC_WORKER = BASE_DIR / "RcBattleWorker.java"
TR_WORKER = BASE_DIR / "TrBattleWorker.java"

ALL_COLLECTIONS = ["roborumble", "meleerumble", "teamrumble"]

# Official rumble parameters per division, read from the classic installation's rumble
# configuration (roborumble.txt, meleerumble.txt, teamrumble.txt). Constraint C-003: these
# are not ours to choose. A robot is tuned to its division and its ranking was earned at
# these settings, so measuring it at anything else produces a number that describes
# behaviour the robot was never ranked on.
#
# `participants` is how many copies of the robot share the field. Melee robots behave
# differently against nine opponents than against one, which is the whole point of the
# division and the reason a single setup cannot stand in for all three.
DIVISIONS = {
    "roborumble":  {"width": 800,  "height": 600,  "rounds": 35, "participants": 2},
    "meleerumble": {"width": 1000, "height": 1000, "rounds": 35, "participants": 10},
    "teamrumble":  {"width": 1200, "height": 1200, "rounds": 10, "participants": 2, "team": True},
}

# Regression gate (C-004). Scores are averaged over repeats before being judged, and the
# verdict is stated as movement from a recorded baseline rather than as an absolute delta:
# a bot that has always differed by a given margin and still does has not regressed.
REGRESSION_SET_FILE = BASE_DIR / "regression-set.json"
PARITY_REGISTRY_FILE = DATA_DIR / "parity-registry.json"
PARITY_REGISTRY_REPORT = DATA_DIR / "parity-registry.md"
MELEE_OPPONENTS_FILE = BASE_DIR / "melee-opponents.json"
DEFAULT_BATCH_SIZE = 25
REGRESSION_REPEATS = 5
REGRESSION_BAND_POINTS = 15.0

# Matches stack-trace-style error lines, e.g. "java.lang.NullPointerException: ..."
EXCEPTION_RE = re.compile(
    r"\b((?:[a-zA-Z_$][\w$]*\.)+[A-Z][\w$]*(?:Exception|Error))\b")

# Known universal noise that would otherwise flag every robot. These still appear in the
# per-robot error log files, but are not counted as errors.
# - "class redefinition failed": RobotMethodReplacer's while(true) transform fails under
#   bytebuddy class-reloading on modern JVMs for virtually every robot; the wrapper then
#   falls back to the untransformed robot class.
NOISE_PATTERNS = (
    "class redefinition failed",
    "Failed to transform robot class",
)
MAX_LOG_BYTES = 512 * 1024  # cap per captured bot output file


# ----------------------------------------------------------------------------------
# Small helpers
# ----------------------------------------------------------------------------------

def now_iso():
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def split_jar_name(jar_name):
    """'pkg.Robot_1.2b.jar' -> ('pkg.Robot', '1.2b'). Version may be None."""
    base = jar_name[:-4] if jar_name.lower().endswith(".jar") else jar_name
    if "_" in base:
        classname, version = base.rsplit("_", 1)
        return classname, version
    return base, None


def load_melee_opponent_pool(collection_dir):
    """Load and validate the immutable melee opponent pool and its jar hashes."""
    try:
        data = json.loads(MELEE_OPPONENTS_FILE.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as exc:
        raise ValueError(f"cannot read {MELEE_OPPONENTS_FILE}: {exc}") from exc
    if data.get("division") != "meleerumble":
        raise ValueError("melee opponent pool must declare division meleerumble")
    opponents = data.get("opponents")
    if not isinstance(opponents, list) or len(opponents) < DIVISIONS["meleerumble"]["participants"]:
        raise ValueError("melee opponent pool must contain more entries than the selected opponents")
    names = [entry.get("jar") for entry in opponents]
    if any(not isinstance(name, str) or not name.endswith(".jar") for name in names):
        raise ValueError("melee opponent pool contains an invalid jar name")
    if len(set(names)) != len(names):
        raise ValueError("melee opponent pool contains duplicate jar names")
    root = Path(collection_dir) / "meleerumble"
    for entry in opponents:
        jar = root / entry["jar"]
        expected = entry.get("sha256")
        actual = sha256_file(jar)
        if actual != expected:
            raise ValueError(
                f"melee opponent hash mismatch for {entry['jar']}: expected {expected}, got {actual}")
    return opponents


def select_melee_opponent_names(subject_name, pool, count=None):
    """Select a stable fixed-opponent slice without putting the subject in its own list."""
    count = count or DIVISIONS["meleerumble"]["participants"] - 1
    names = [entry["jar"] for entry in pool if entry["jar"] != subject_name]
    if len(names) < count:
        raise ValueError(f"melee opponent pool has only {len(names)} usable entries for {subject_name}")
    return names[:count]


def melee_opponents(subject_name, opts):
    pool = load_melee_opponent_pool(opts.collection_dir)
    selected_names = select_melee_opponent_names(subject_name, pool)
    by_name = {entry["jar"]: entry for entry in pool}
    selected = [by_name[name] for name in selected_names]
    paths = [Path(opts.collection_dir) / "meleerumble" / entry["jar"] for entry in selected]
    selectors = []
    for entry in selected:
        classname, version = split_jar_name(entry["jar"])
        selectors.append(classname if version is None else f"{classname} {version}")
    return paths, selectors, pool, selected


def sanitize(name):
    return re.sub(r'[<>:"/\\|?*]', "_", name)


def clean_dir(path: Path):
    if path.exists():
        shutil.rmtree(path, ignore_errors=True)
    path.mkdir(parents=True, exist_ok=True)


def read_capped(path: Path):
    try:
        size = path.stat().st_size
        with open(path, "rb") as f:
            if size > MAX_LOG_BYTES:
                f.seek(size - MAX_LOG_BYTES)
            return f.read().decode("utf-8", errors="replace")
    except OSError:
        return ""


def extract_errors(text):
    """Returns a list of exception/error signatures found in console/log text."""
    found = []
    for m in EXCEPTION_RE.finditer(text):
        name = m.group(1)
        # Grab the rest of the line for context
        line_start = text.rfind("\n", 0, m.start()) + 1
        line_end = text.find("\n", m.end())
        line = text[line_start:line_end if line_end != -1 else len(text)].strip()
        # Skip pure stack frame lines ("at foo.Bar...") so one trace counts once
        if line.startswith("at ") or line.startswith("Caused by:"):
            continue
        if any(noise in line for noise in NOISE_PATTERNS):
            continue
        found.append(line[:300] if line else name)
    return found


def java_feature_version(java_exe):
    """Returns the feature version of a java executable, or None if it cannot be read."""
    try:
        out = subprocess.run([java_exe, "-version"], capture_output=True, text=True,
                             timeout=30).stderr
    except (OSError, subprocess.SubprocessError):
        return None
    match = re.search(r'version "(\d+)', out or "")
    return int(match.group(1)) if match else None


def resolve_rc_java(opts):
    """Finds a java for the classic side that still supports a SecurityManager.

    Classic Robocode sandboxes robots with a SecurityManager. JDK 24 removed the
    mechanism, so `-Djava.security.manager=allow` became a fatal VM error rather than a
    warning: on a JDK 24+ default the classic side does not merely warn, it never starts."""
    if opts.rc_java:
        return opts.rc_java

    feature = java_feature_version("java")
    if feature is not None and RC_JAVA_MIN_FEATURE <= feature <= RC_JAVA_MAX_FEATURE:
        return "java"

    import glob
    # Every candidate is probed and the newest usable one wins. Ranking within one glob
    # pattern at a time would let the pattern order decide instead, so a machine with both
    # 17 and 21 installed would silently be measured on whichever pattern was written first.
    best = None
    for pattern in RC_JAVA_SEARCH_GLOBS:
        for candidate in sorted(set(glob.glob(pattern))):
            feature = java_feature_version(candidate)
            if feature is not None and RC_JAVA_MIN_FEATURE <= feature <= RC_JAVA_MAX_FEATURE:
                if best is None or feature > best[0]:
                    best = (feature, candidate)
    return best[1] if best else None


def resolve_robocode_version(robocode_home):
    """Return the classic Robocode release installed at *robocode_home*.

    The release notes are the authoritative version marker in a normal install.
    A uniquely versioned engine library is a fallback for stripped-down installs.
    """
    root = Path(robocode_home)
    versions_file = root / "versions.md"
    try:
        text = versions_file.read_text(encoding="utf-8")
    except (OSError, UnicodeError):
        text = ""
    match = re.search(r"(?m)^## Version\s+([^\s(]+)", text)
    if match:
        return match.group(1)

    versions = set()
    for jar in (root / "libs").glob("robocode.*-*.jar"):
        match = re.search(r"-(\d+(?:\.\d+)+)\.jar$", jar.name)
        if match:
            versions.add(match.group(1))
    return next(iter(versions)) if len(versions) == 1 else None


def robocode_version_error(robocode_home, version=None):
    """Return a friendly validation error, or None for a LiteRumble client."""
    version = version or resolve_robocode_version(robocode_home)
    if version is None:
        return (f"classic Robocode version could not be determined at {robocode_home}; "
                "refusing to create unpinned LiteRumble evidence")
    if version not in LITERUMBLE_ALLOWED_ROBOCODE_CLIENTS:
        allowed = ", ".join(LITERUMBLE_ALLOWED_ROBOCODE_CLIENTS)
        return (f"classic Robocode {version} is not in LiteRumble's allowed client list "
                f"({allowed}); use one of those versions for comparable evidence")
    return None


def validate_robocode_version(opts):
    """Resolve and validate the classic client, retaining it on the options object."""
    opts.robocode_version = resolve_robocode_version(opts.robocode_home)
    return robocode_version_error(opts.robocode_home, opts.robocode_version)


PROCESS_TREE_KILL_TIMEOUT_SECONDS = 15


def kill_process_tree(proc: subprocess.Popen, diagnostics=None):
    """Kills a process and its children without allowing cleanup to stall a sweep."""
    diagnostics = diagnostics if diagnostics is not None else []
    if proc.poll() is not None:
        return True
    if sys.platform == "win32":
        try:
            taskkill = subprocess.run(
                ["taskkill", "/PID", str(proc.pid), "/T", "/F"],
                capture_output=True, text=True, errors="replace",
                timeout=PROCESS_TREE_KILL_TIMEOUT_SECONDS)
        except subprocess.TimeoutExpired:
            taskkill = None
            diagnostics.append(
                f"<taskkill timed out after {PROCESS_TREE_KILL_TIMEOUT_SECONDS}s>")
        except OSError as exc:
            taskkill = None
            diagnostics.append(f"<taskkill could not start: {exc}>")
        if taskkill is None or taskkill.returncode != 0:
            if taskkill is not None:
                output = " ".join(
                    value.strip() for value in (taskkill.stdout, taskkill.stderr) if value
                )
                diagnostics.append(
                    f"<taskkill exited {taskkill.returncode}: {output[:600]}>")
            if proc.poll() is not None:
                return True
            try:
                proc.kill()
                proc.wait(timeout=PROCESS_TREE_KILL_TIMEOUT_SECONDS)
            except (OSError, subprocess.TimeoutExpired):
                pass
            return False
    else:
        try:
            proc.kill()
        except OSError:
            pass
    try:
        proc.wait(timeout=PROCESS_TREE_KILL_TIMEOUT_SECONDS)
    except subprocess.TimeoutExpired:
        try:
            proc.kill()
            proc.wait(timeout=PROCESS_TREE_KILL_TIMEOUT_SECONDS)
        except (OSError, subprocess.TimeoutExpired):
            return False
    return proc.poll() is not None


def run_java(cmd, cwd, timeout, abort_when=None, poll_seconds=2.0, env=None):
    """Runs a java command; returns (returncode, stdout+stderr, timed_out).

    `abort_when` is an optional callable polled while the battle runs. When it returns
    true the whole process tree is killed immediately -- the fail-fast half of C-004.

    The child's output is drained by a thread for as long as it runs. Polling `abort_when`
    while nobody reads the pipe would let a chatty battle fill the OS buffer, block the
    worker on its own write, and produce an orchestrator timeout that describes the
    harness rather than the battle."""
    proc = subprocess.Popen(
        cmd, cwd=str(cwd), stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
        text=True, encoding="utf-8", errors="replace", env=env)

    chunks = []
    reader = threading.Thread(target=_drain, args=(proc.stdout, chunks), daemon=True)
    reader.start()

    def collected():
        reader.join(timeout=15)
        return "".join(chunks)

    if abort_when is None:
        try:
            proc.wait(timeout=timeout)
        except subprocess.TimeoutExpired:
            cleanup_diagnostics = []
            tree_killed = kill_process_tree(proc, cleanup_diagnostics)
            details = ["<killed: orchestrator timeout>"]
            details.extend(cleanup_diagnostics)
            if not tree_killed:
                details.append("<process-tree termination incomplete>")
            return -1, collected() + "\n" + "\n".join(details), True
        return proc.returncode, collected(), False

    deadline = time.monotonic() + timeout
    pending_check = None

    def start_abort_check(worker_output):
        result = {}

        def check():
            try:
                result["triggered"] = bool(abort_when(worker_output))
            except Exception as exc:
                result["error"] = exc

        thread = threading.Thread(target=check, daemon=True)
        thread.start()
        return thread, result

    def abort_result(pending):
        thread, result = pending
        if thread.is_alive():
            return None
        if "error" in result:
            raise result["error"]
        return result.get("triggered", False)

    def timeout_result(pending):
        cleanup_diagnostics = []
        tree_killed = kill_process_tree(proc, cleanup_diagnostics)
        watcher_stuck = False
        if pending is not None:
            thread, _ = pending
            thread.join(timeout=0.25)
            watcher_stuck = thread.is_alive()
        details = ["<killed: orchestrator timeout>"]
        details.extend(cleanup_diagnostics)
        if not tree_killed:
            details.append("<process-tree termination incomplete>")
        if watcher_stuck:
            details.append("<abort watcher did not stop before timeout>")
        return -1, collected() + "\n" + "\n".join(details), True

    while True:
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            return timeout_result(pending_check)

        if pending_check is None:
            pending_check = start_abort_check("".join(chunks))

        check_thread, _ = pending_check
        check_thread.join(timeout=min(poll_seconds, remaining))
        triggered = abort_result(pending_check)
        if triggered is None:
            continue
        pending_check = None

        if triggered:
            cleanup_diagnostics = []
            tree_killed = kill_process_tree(proc, cleanup_diagnostics)
            details = ["<stopped: exception with no classic counterpart>"]
            details.extend(cleanup_diagnostics)
            if not tree_killed:
                details.append("<process-tree termination incomplete>")
            return -1, collected() + "\n" + "\n".join(details), False

        if proc.poll() is not None:
            # A short-lived worker can write its final exception and exit between polls.
            # Its output is still a bridge-only failure and must not leave a score.
            pending_check = start_abort_check("".join(chunks))
            while True:
                remaining = deadline - time.monotonic()
                if remaining <= 0:
                    return timeout_result(pending_check)
                thread, _ = pending_check
                thread.join(timeout=min(poll_seconds, remaining))
                triggered = abort_result(pending_check)
                if triggered is None:
                    continue
                if triggered:
                    return -1, collected() + \
                        "\n<stopped: exception with no classic counterpart>", False
                return proc.returncode, collected(), False

        time.sleep(min(poll_seconds, max(0.0, deadline - time.monotonic())))


def _drain(stream, sink):
    """Reads a pipe to EOF so the child never blocks writing to it."""
    try:
        for line in iter(stream.readline, ""):
            sink.append(line)
    except (ValueError, OSError):
        pass  # the pipe was closed under us by a kill; keep whatever arrived
    finally:
        try:
            stream.close()
        except OSError:
            pass


class BridgeOnlyErrorWatcher:
    """Watches the staged bots' log files for an exception signature the classic side did
    not produce.

    This is the asymmetry C-004 describes. A score difference is a quantity that noise can
    explain and repeats can resolve; the same bot throwing only under the bridge is a
    categorical fact about the bridge that no amount of repetition improves. The classic
    side always runs first, so its signatures are already available to compare against."""

    def __init__(self, bot_dirs, rc_signatures):
        self.bot_dirs = list(bot_dirs)
        self.rc_signatures = signature_keys(rc_signatures or [])
        self.rc_exception_types = {exception for exception, _ in self.rc_signatures}
        self.found = set()
        self.triggered = False

    def __call__(self, worker_output=""):
        """Check both bot logs and runner/worker output received so far.

        Runner output arrives through ``run_java`` while the process is live. Looking at
        it here gives C-004 the same fail-fast behavior for exceptions reported by the
        runner or worker as for exceptions written by a staged bot.
        """
        for d in self.bot_dirs:
            for log_name in ("stderr.log", "stdout.log"):
                for signature in error_signatures([], read_capped(d / log_name)):
                    key = (signature["exception"], signature["origin"])
                    if self._is_bridge_only(key):
                        self.found.add(key)
        for signature in error_signatures([], worker_output):
            key = (signature["exception"], signature["origin"])
            if self._is_bridge_only(key):
                self.found.add(key)
        self.triggered = bool(self.found)
        return self.triggered

    def _is_bridge_only(self, key):
        """Return whether a signature has no classic counterpart.

        A legacy robot may catch an IOException from a peer call and print only the
        exception text. That produces an ``unknown`` origin even though the exception
        class is the same one the classic engine reported with a stack frame. Keep
        fail-fast strict for two attributed origins, but do not abort on this lost
        attribution.
        """
        exception, origin = key
        return key not in self.rc_signatures and not (
            origin == "unknown" and exception in self.rc_exception_types)


def classic_signatures(rc):
    """The classic side's error signatures, or None when there is nothing to compare with.

    A classic run that never produced a result carries one synthetic "HARNESS: ..." line
    that names no exception, so it matches nothing. Handing that to the watcher as a
    baseline makes every exception on the bridge side look bridge-only, and the gate then
    fails a bot whose classic side simply did not start."""
    return rc.get("error_signatures", []) if rc.get("ok") else None


def signature_key(error_line):
    """Reduces an error line to the exception type it names, so two occurrences of the same
    fault compare equal despite differing messages, line numbers, or robot names."""
    match = EXCEPTION_RE.search(error_line or "")
    return match.group(1) if match else (error_line or "").strip()[:120]


def attach_error_signatures(result):
    result["error_signatures"] = error_signatures(
        result.get("errors", []), result.get("log_text", ""))
    return result


def registry_manifest(opts):
    """Pins the artifacts that produced a registry observation."""
    manifest = {
        "robocode_version": getattr(opts, "robocode_version", None)
            or resolve_robocode_version(opts.robocode_home),
        "bridge_commit": subprocess.run(
            ["git", "rev-parse", "HEAD"], cwd=BASE_DIR.parent,
            capture_output=True, text=True, check=False).stdout.strip() or None,
        "tank_royale_commit": subprocess.run(
            ["git", "rev-parse", "HEAD"], cwd=TANK_ROYALE_HOME,
            capture_output=True, text=True, check=False).stdout.strip() or None,
        "official_parameters": opts.rounds is None,
        "threshold": opts.threshold,
        "artifacts": {},
    }
    from parity_registry import sha256_file
    for name in ("runner_jar", "bridge_api_jar", "wrapper_jar", "bot_api_jar"):
        path = Path(getattr(opts, name))
        manifest["artifacts"][name] = {"path": str(path), "sha256": sha256_file(path)}
    if opts.registry_manifest:
        supplied = json.loads(opts.registry_manifest.read_text(encoding="utf-8"))
        manifest["supplied"] = supplied
        manifest["bridge_commit"] = supplied.get("bridgeCommit", manifest["bridge_commit"])
        manifest["tank_royale_commit"] = supplied.get("tankRoyaleCommit", manifest["tank_royale_commit"])
        manifest["artifacts"] = supplied.get("artifactSha256", manifest["artifacts"])
    return manifest


def sync_parity_registry(state, opts):
    registry = load_registry(PARITY_REGISTRY_FILE)
    added = sync_state(registry, state, Path(opts.collection_dir), registry_manifest(opts))
    save_registry(registry, PARITY_REGISTRY_FILE, PARITY_REGISTRY_REPORT)
    return added


# ----------------------------------------------------------------------------------
# State (checkpointing)
# ----------------------------------------------------------------------------------

def load_state():
    if STATE_FILE.exists():
        try:
            with open(STATE_FILE, encoding="utf-8") as f:
                return json.load(f)
        except (json.JSONDecodeError, OSError) as e:
            backup = STATE_FILE.with_suffix(".json.corrupt")
            shutil.copyfile(STATE_FILE, backup)
            print(f"WARNING: could not read state file ({e}); backed up to {backup}",
                  file=sys.stderr)
    return {"version": 1, "created": now_iso(), "settings": {}, "robots": {}}


def save_state(state):
    tmp = STATE_FILE.with_suffix(".json.tmp")
    with open(tmp, "w", encoding="utf-8") as f:
        json.dump(state, f, indent=1)
    os.replace(tmp, STATE_FILE)


# ----------------------------------------------------------------------------------
# Classic Robocode side
# ----------------------------------------------------------------------------------

def run_rc_battle(jar_path: Path, classname, version, opts, setup,
                   enemy_jar_path=None, enemy_class=None,
                   enemy_jar_paths=None, enemy_classes=None):
    """Runs one classic Robocode battle for the jar at the division setup; returns a summary."""
    home_dir = WORK_DIR / "rc-home"
    (home_dir / "config").mkdir(parents=True, exist_ok=True)
    (home_dir / "battles").mkdir(parents=True, exist_ok=True)

    if jar_path.is_dir():
        # A directory of compiled robot classes, which is how classic's own test suite
        # presents its test robots -- the repository rejects them packaged as a plain jar.
        # Used as-is: it belongs to another repository and is never written to (C-007).
        robots_dir = jar_path
    else:
        robots_dir = WORK_DIR / "rc-robots"
        clean_dir(robots_dir)
        shutil.copyfile(jar_path, robots_dir / jar_path.name)
    opponent_paths = list(enemy_jar_paths or [])
    opponent_selectors = list(enemy_classes or [])
    if enemy_jar_path is not None:
        opponent_paths.append(enemy_jar_path)
    if enemy_class is not None:
        opponent_selectors.append(enemy_class)
    if opponent_paths and len(opponent_paths) != len(opponent_selectors):
        raise ValueError("classic opponent paths and selectors must have equal lengths")
    for opponent_path in opponent_paths:
        shutil.copyfile(opponent_path, robots_dir / Path(opponent_path).name)

    out_file = WORK_DIR / "rc-result.json"
    out_file.unlink(missing_ok=True)

    select = classname if version is None else f"{classname} {version}"
    cmd = [
        opts.rc_java_exe,
        "-Xmx1024M",
        "-XX:+IgnoreUnrecognizedVMOptions",
        "-Djava.security.manager=allow",  # required by classic Robocode on Java 12-23
        "--add-opens=java.base/sun.net.www.protocol.jar=ALL-UNNAMED",
        "--add-opens=java.base/java.lang.reflect=ALL-UNNAMED",
        "--add-opens=java.desktop/javax.swing.text=ALL-UNNAMED",
        "--add-opens=java.desktop/sun.awt=ALL-UNNAMED",
        f"-DROBOTPATH={robots_dir}",
        "-cp", str(Path(opts.robocode_home) / "libs" / "*"),
        str(RC_WORKER),
        "--home", str(home_dir),
        "--select", select,
        "--rounds", str(setup["rounds"]),
        "--width", str(setup["width"]),
        "--height", str(setup["height"]),
        "--participants", str(setup["participants"]),
        "--out", str(out_file),
        "--timeout", str(max(30, opts.timeout - 15)),
    ]
    if opponent_selectors:
        cmd.extend(["--enemies", ",".join(opponent_selectors), "--deterministic", "true"])
    elif enemy_class:
        cmd.extend(["--enemy-select", enemy_class, "--deterministic", "true"])
    if (opponent_selectors or enemy_class) and getattr(opts, "seed", None) is not None:
        # The observer repeats a case with a different Classic battle each time (HARN-012).
        cmd.extend(["--seed", str(opts.seed)])
    if getattr(opts, "start_positions", None):
        cmd.extend(["--start-positions", opts.start_positions])
    started = time.monotonic()
    returncode, output, timed_out = run_java(cmd, cwd=home_dir, timeout=opts.timeout)
    elapsed = time.monotonic() - started

    return summarize_worker_result(
        out_file, returncode, output, timed_out, elapsed, engine="robocode")


REFUSED_AT_LOAD = re.compile(r"Preventing \S+ from being loaded: .*")


def summarize_worker_result(out_file, returncode, output, timed_out, elapsed, engine):
    result = {
        "ok": False, "completed": False, "score": None, "scores": [], "errors": [],
        "error_count": 0, "elapsed": round(elapsed, 1), "log_text": "",
    }
    cleanup_failures = []
    if "<process-tree termination incomplete>" in output:
        cleanup_failures.append("process-tree termination incomplete")
    if "<abort watcher did not stop before timeout>" in output:
        cleanup_failures.append("abort watcher did not stop before timeout")
    if cleanup_failures:
        result["errors"] = [f"HARNESS: {message}" for message in cleanup_failures]
        result["error_count"] = len(cleanup_failures)
        result["log_text"] = f"=== {engine} worker cleanup failed ===\n\n{output}"
        result["stop_sweep"] = True
        return result

    data = None
    if out_file.exists():
        try:
            with open(out_file, encoding="utf-8") as f:
                data = json.load(f)
        except (json.JSONDecodeError, OSError):
            pass

    if data is None:
        reason = "orchestrator timeout" if timed_out else \
            f"worker produced no result (exit code {returncode})"
        result["errors"] = [f"HARNESS: {reason}"]
        result["error_count"] = 1
        result["log_text"] = f"=== {engine} worker failed: {reason} ===\n\n{output}"
        return result

    result["ok"] = bool(data.get("ok"))
    result["completed"] = bool(data.get("completed"))
    result["selected"] = data.get("selected")
    scores = [p.get("score", 0) for p in data.get("participants", [])]
    result["scores"] = [round(float(s), 1) for s in scores]
    result["score"] = round(sum(float(s) for s in scores), 1) if scores else None

    errors = list(data.get("battleErrors", []))
    if data.get("fatal"):
        errors.insert(0, "FATAL: " + str(data["fatal"]).splitlines()[0])
        # Classic refuses a robot that breaks its security rules while it loads it, says why only in its own log, and
        # then has no such robot. Without the reason, a refused robot looks like a missing one.
        errors.extend(dict.fromkeys(REFUSED_AT_LOAD.findall(output)))

    log_parts = []
    if data.get("fatal"):
        log_parts.append("=== Fatal harness error ===\n" + data["fatal"])
    for i, err in enumerate(data.get("battleErrors", [])):
        log_parts.append(f"=== Battle error {i + 1} ===\n{err}")
    for i, console in enumerate(data.get("consoles", [])):
        console_errors = extract_errors(console)
        errors.extend(console_errors)
        if console_errors:
            log_parts.append(f"=== Robot {i + 1} console ===\n{console}")
    for line in data.get("runnerLog", []):
        for sig in extract_errors(line):
            errors.append(sig)
    if data.get("runnerLog") and any(extract_errors(l) for l in data["runnerLog"]):
        log_parts.append("=== Runner log (tail) ===\n" + "\n".join(data["runnerLog"]))

    result["errors"] = errors[:100]
    result["error_count"] = len(errors)
    result["log_text"] = "\n\n".join(log_parts)
    return result


# ----------------------------------------------------------------------------------
# Tank Royale side
# ----------------------------------------------------------------------------------

def patch_boot_scripts(bot_dir: Path):
    """Redirects the wrapped bot's stdout/stderr into files inside the bot dir."""
    for script in list(bot_dir.glob("*.cmd")) + list(bot_dir.glob("*.sh")):
        content = script.read_text(encoding="utf-8", errors="replace")
        content = content.replace(">nul", "").rstrip()
        if "stdout.log" not in content:
            content += " >stdout.log 2>stderr.log"
        script.write_text(content, encoding="utf-8")


def copy_bot_dir_as(bot_dir: Path, copy_name: str):
    """Copies a generated bot directory under a new name while preserving its launch files."""
    copy_dir = bot_dir.parent / copy_name
    if copy_dir.exists():
        shutil.rmtree(copy_dir, ignore_errors=True)
    shutil.copytree(bot_dir, copy_dir)
    for ext in (".json", ".cmd", ".sh"):
        src = copy_dir / (bot_dir.name + ext)
        if src.exists():
            if ext == ".json":
                shutil.copyfile(src, copy_dir / (copy_name + ext))  # keep original for Wrapper.java
            else:
                src.rename(copy_dir / (copy_name + ext))
    return copy_dir


def duplicate_bot_dir(bot_dir: Path, index=2):
    """Creates a sibling copy of the bot dir so independent processes never share
    stdout/stderr log files. The copy keeps the original .json (read by Wrapper.java)
    and gains <copyname>.json/.cmd/.sh (read by the booter).

    Separate log files are not tidiness: C-004's fail-fast rule needs an exception
    attributed to a participant, and interleaved logs make attribution impossible."""
    return copy_bot_dir_as(bot_dir, f"{bot_dir.name}-{index}")


def team_member_dirs(team_dir: Path):
    """Returns the generated sibling directories named by a team boot entry."""
    config = team_dir / f"{team_dir.name}.json"
    try:
        text = config.read_text(encoding="utf-8")
    except UnicodeDecodeError:
        # Legacy robot metadata can contain Windows-1252 author names even though the
        # wrapper's JSON structure and member names are otherwise ordinary text.
        try:
            text = config.read_text(encoding="cp1252")
        except (OSError, UnicodeError):
            return []
    except OSError:
        return []
    try:
        data = json.loads(text)
    except json.JSONDecodeError:
        return []
    members = data.get("teamMembers")
    if not isinstance(members, list):
        return []
    return [team_dir.parent / name for name in members
            if isinstance(name, str) and (team_dir.parent / name).is_dir()]


def duplicate_team_dir(team_dir: Path, index=2):
    """Copies a team entry and every member occurrence under independent generated names."""
    config = team_dir / f"{team_dir.name}.json"
    data = json.loads(config.read_text(encoding="utf-8"))
    member_names = data.get("teamMembers")
    if not isinstance(member_names, list) or not member_names:
        raise ValueError(f"team entry has no members: {team_dir}")

    copied_names = []
    for occurrence, member_name in enumerate(member_names, start=1):
        source = team_dir.parent / member_name
        if not source.is_dir():
            raise ValueError(f"team member directory not found: {source}")
        copied = copy_bot_dir_as(source, f"{member_name}-team{index}-{occurrence}")
        copied_names.append(copied.name)

    copy_dir = team_dir.parent / f"{team_dir.name}-{index}"
    if copy_dir.exists():
        shutil.rmtree(copy_dir, ignore_errors=True)
    copy_dir.mkdir(parents=True, exist_ok=True)
    copied_data = dict(data)
    copied_data["teamMembers"] = copied_names
    (copy_dir / f"{copy_dir.name}.json").write_text(
        json.dumps(copied_data, indent=2) + "\n", encoding="utf-8")
    return copy_dir


def staged_log_dirs(bot_dirs):
    """Expands team entries to the bot dirs whose processes write stdout/stderr logs."""
    expanded = []
    for bot_dir in bot_dirs:
        members = team_member_dirs(bot_dir)
        expanded.extend(members or [bot_dir])
    return list(dict.fromkeys(expanded))


def staged_bot_name(directory: Path):
    """Returns the display name from a staged bot descriptor, when it is available."""
    config = directory / f"{directory.name}.json"
    try:
        data = json.loads(config.read_text(encoding="utf-8"))
    except (OSError, UnicodeError, json.JSONDecodeError):
        return None
    if not isinstance(data, dict):
        return None

    name = data.get("name")
    version = data.get("version")
    if isinstance(name, str) and name.strip():
        name = name.strip()
        if isinstance(version, str) and version.strip():
            return f"{name} {version.strip()}"
        return name

    member_name = data.get("teamMemberName")
    return member_name.strip() if isinstance(member_name, str) and member_name.strip() else None


def skipped_turn_telemetry(bot_dirs, enabled, completed, expected_bots):
    """Reads the opt-in bridge markers without treating a missing marker as zero skips."""
    if not enabled:
        return {"status": "disabled", "events": None}
    if not completed:
        return {"status": "incomplete", "events": None}

    ready_bot_ids = set()
    bot_names = {}
    completed_event_counts = {}
    events = set()
    directories = staged_log_dirs(bot_dirs)
    if not directories:
        return {"status": "incomplete", "events": None}

    for directory in directories:
        try:
            with open(directory / "stdout.log", encoding="utf-8", errors="replace") as log:
                for line in log:
                    line = line.rstrip("\r\n")
                    ready_match = SKIPPED_TURN_READY_RE.fullmatch(line)
                    if ready_match:
                        bot_id = int(ready_match.group(1))
                        ready_bot_ids.add(bot_id)
                        bot_name = staged_bot_name(directory)
                        if bot_name:
                            bot_names[bot_id] = bot_name
                        continue
                    complete_match = SKIPPED_TURN_COMPLETE_RE.fullmatch(line)
                    if complete_match:
                        bot_id, event_count = (int(value) for value in complete_match.groups())
                        if bot_id in completed_event_counts:
                            return {"status": "incomplete", "events": None}
                        completed_event_counts[bot_id] = event_count
                        continue
                    event_match = SKIPPED_TURN_EVENT_RE.fullmatch(line)
                    if event_match:
                        events.add(tuple(int(value) for value in event_match.groups()))
        except OSError:
            return {"status": "incomplete", "events": None}

    if expected_bots < 1 or len(ready_bot_ids) != expected_bots:
        return {"status": "unavailable", "events": None}

    if any(bot_id not in ready_bot_ids for bot_id, _, _ in events):
        return {"status": "unavailable", "events": None}

    if set(completed_event_counts) != ready_bot_ids:
        return {"status": "incomplete", "events": None}

    events_by_bot = {}
    for bot_id, _, _ in events:
        events_by_bot[bot_id] = events_by_bot.get(bot_id, 0) + 1
    if any(completed_event_counts[bot_id] != events_by_bot.get(bot_id, 0)
           for bot_id in ready_bot_ids):
        return {"status": "incomplete", "events": None}

    ordered_events = []
    for bot_id, round_number, turn_number in sorted(
            events, key=lambda event: (event[1], event[2], event[0])):
        event = {"bot_id": bot_id, "round": round_number, "turn": turn_number}
        if bot_id in bot_names:
            event["bot_name"] = bot_names[bot_id]
        ordered_events.append(event)
    return {"status": "captured", "events": ordered_events}


def java_env_for_skipped_turn_telemetry(enabled):
    """Controls the telemetry property in the runner JVM and any bot JVMs it starts."""
    env = os.environ.copy()
    options = env.get("JAVA_TOOL_OPTIONS", "")
    property_option = re.compile(
        rf"(?<!\S)-D{re.escape(SKIPPED_TURN_TELEMETRY_PROPERTY)}(?:=[^\s]*)?(?=\s|$)")
    options = property_option.sub(" ", options).strip()
    if enabled:
        options = " ".join(
            value for value in (options, f"-D{SKIPPED_TURN_TELEMETRY_PROPERTY}=true") if value)
    if options:
        env["JAVA_TOOL_OPTIONS"] = options
    else:
        env.pop("JAVA_TOOL_OPTIONS", None)
    return env


def tank_royale_position(classic_position):
    """Turns Classic's "x,y,heading" into Tank Royale's "x,y,direction". Classic counts clockwise from north and
    Tank Royale counterclockwise from east."""
    x, y, heading = (float(value) for value in classic_position.split(","))
    return f"{x:g},{y:g},{(90 - heading) % 360:g}"


def place_bots(bot_dirs, start_positions):
    """Writes each bot's start position into its JSON files. A copy has two: one the booter reads and one the
    wrapped robot reads."""
    positions = start_positions.split(";")
    if len(positions) != len(bot_dirs):
        raise ValueError(f"{len(positions)} start positions for {len(bot_dirs)} robots")
    for bot_dir, position in zip(bot_dirs, positions):
        for config in bot_dir.glob("*.json"):
            data = json.loads(config.read_text(encoding="utf-8"))
            data["initialPosition"] = tank_royale_position(position)
            config.write_text(json.dumps(data, indent=2, ensure_ascii=False), encoding="utf-8")


def stage_bot_dirs(bot_dir: Path, participants):
    """Returns the list of bot directories for a battle: the original plus enough copies
    to reach the division's participant count."""
    dirs = [bot_dir]
    for index in range(2, max(2, participants) + 1):
        dirs.append(duplicate_bot_dir(bot_dir, index))
    return dirs


def wrap_jar_for_tr(jar_path: Path, classname, version, opts, staging_name="tr-bots", team=False):
    """Stages the jar and wraps it with the bridge's released command in its staging mode.

    The command replaces the staging directory's lib/ with the bridge runtime and Bot API given here, so a
    locally built Bot API matched to the runner (PDR-002) is used instead of the embedded one, and a library
    from an earlier run can never shadow it on the generated wildcard classpath.
    Returns (bot_dir, error_message)."""
    staging = WORK_DIR / staging_name
    staging.mkdir(parents=True, exist_ok=True)

    # Remove artifacts from the previous robot
    for entry in staging.iterdir():
        if entry.is_dir():
            shutil.rmtree(entry, ignore_errors=True)
        else:
            entry.unlink(missing_ok=True)

    shutil.copyfile(jar_path, staging / jar_path.name)

    returncode, output, timed_out = run_java(
        ["java", "-jar", opts.wrapper_jar, "--staging", str(staging),
         "--runtime-jar", opts.bridge_api_jar, "--bot-api-jar", opts.bot_api_jar],
        cwd=staging, timeout=120, env=java_env_for_skipped_turn_telemetry(False))
    if returncode != 0:
        return None, f"bridge command failed (exit {returncode}):\n{output}"

    bot_dirs = [d for d in staging.iterdir() if d.is_dir() and d.name != "lib"]
    if not bot_dirs:
        return None, ("bridge command produced no bot directory "
                      "(no robot .properties in jar?):\n" + output)

    if team:
        team_dirs = []
        for candidate in staging.iterdir():
            if not candidate.is_dir() or candidate.name == "lib":
                continue
            config = candidate / f"{candidate.name}.json"
            if not config.exists():
                continue
            try:
                data = json.loads(config.read_text(encoding="utf-8"))
            except (OSError, json.JSONDecodeError):
                continue
            if isinstance(data.get("teamMembers"), list) and data["teamMembers"]:
                team_dirs.append(candidate)
        if len(team_dirs) != 1:
            return None, f"bridge command produced {len(team_dirs)} team entries, expected one"
        team_dir = team_dirs[0]
        for member_dir in team_member_dirs(team_dir):
            patch_boot_scripts(member_dir)
        return team_dir, None

    expected = f"{classname}_{version}" if version else classname
    chosen = next((d for d in bot_dirs if d.name == expected), None)
    if chosen is None:
        chosen = next((d for d in bot_dirs if d.name.startswith(classname)), bot_dirs[0])

    patch_boot_scripts(chosen)
    return chosen, None


def run_tr_battle(jar_path: Path, classname, version, opts, setup, rc_signatures=None,
                  enemy_jar_path=None, enemy_class=None,
                  enemy_jar_paths=None, enemy_classes=None):
    """Wraps the jar and runs one Tank Royale battle at the division setup.

    `rc_signatures` is the set of exception signatures the classic side produced for this
    robot. When the Tank Royale side emits one that is not in it, C-004 says to stop: the
    same bot misbehaving only under the bridge is a categorical fact, and finishing the
    battle to produce a score for it spends minutes to learn nothing further."""
    capture_skipped_turns = getattr(opts, "capture_skipped_turns", False)
    unavailable_telemetry = {"status": "incomplete", "events": None} \
        if capture_skipped_turns else {"status": "disabled", "events": None}
    bot_dir, wrap_error = wrap_jar_for_tr(
        jar_path, classname, version, opts, team=setup.get("team", False))
    if wrap_error:
        return {
            "ok": False, "score": None, "scores": [], "elapsed": 0.0,
            "errors": ["HARNESS: " + wrap_error.splitlines()[0]],
            "error_count": 1, "log_text": "=== Wrapping failed ===\n" + wrap_error,
            "skipped_turn_telemetry": unavailable_telemetry,
        }

    if setup.get("team", False):
        bot_dirs = [bot_dir]
        for index in range(2, max(2, setup["participants"]) + 1):
            bot_dirs.append(duplicate_team_dir(bot_dir, index))
    elif enemy_jar_path is not None or enemy_jar_paths:
        bot_dirs = [bot_dir]
    else:
        bot_dirs = stage_bot_dirs(bot_dir, setup["participants"])
    opponent_paths = list(enemy_jar_paths or [])
    opponent_selectors = list(enemy_classes or [])
    if enemy_jar_path is not None:
        opponent_paths.append(enemy_jar_path)
    if enemy_class is not None:
        opponent_selectors.append(enemy_class)
    if opponent_paths and len(opponent_paths) != len(opponent_selectors):
        raise ValueError("Tank Royale opponent paths and selectors must have equal lengths")
    for index, (opponent_path, opponent_selector) in enumerate(
            zip(opponent_paths, opponent_selectors), start=1):
        opponent_class, opponent_version = split_jar_name(Path(opponent_path).name)
        enemy_dir, enemy_error = wrap_jar_for_tr(
            opponent_path, opponent_class, opponent_version, opts,
            staging_name=f"tr-bots-enemy-{index}")
        if enemy_error:
            return {
                "ok": False, "score": None, "scores": [], "elapsed": 0.0,
                "errors": ["HARNESS: " + enemy_error.splitlines()[0]],
                "error_count": 1, "log_text": "=== Wrapping opponent failed ===\n" + enemy_error,
                "skipped_turn_telemetry": unavailable_telemetry,
            }
        bot_dirs.append(enemy_dir)
    out_file = WORK_DIR / "tr-result.json"
    out_file.unlink(missing_ok=True)

    cmd = [
        "java",
        "-cp", opts.runner_jar,
        str(TR_WORKER),
        "--bots", os.pathsep.join(str(d) for d in bot_dirs),
        "--rounds", str(setup["rounds"]),
        "--width", str(setup["width"]),
        "--height", str(setup["height"]),
        "--out", str(out_file),
        "--timeout", str(max(30, opts.timeout - 15)),
    ]
    if opts.turn_timeout_micros is not None:
        cmd.extend(["--turn-timeout", str(opts.turn_timeout_micros)])
    if getattr(opts, "start_positions", None):
        place_bots(bot_dirs, opts.start_positions)
        cmd.extend(["--initial-positions", "true"])
    started = time.monotonic()
    watcher = None
    if rc_signatures is not None:
        watcher = BridgeOnlyErrorWatcher(staged_log_dirs(bot_dirs), rc_signatures)
    java_env = java_env_for_skipped_turn_telemetry(capture_skipped_turns)
    returncode, output, timed_out = run_java(
        cmd, cwd=WORK_DIR, timeout=opts.timeout, abort_when=watcher, env=java_env)
    elapsed = time.monotonic() - started

    result = summarize_worker_result(
        out_file, returncode, output, timed_out, elapsed, engine="tank-royale")

    # Bot processes write stdout/stderr into their bot dirs; scan them for errors.
    bot_logs = []
    for d in staged_log_dirs(bot_dirs):
        for log_name in ("stderr.log", "stdout.log"):
            text = read_capped(d / log_name)
            if not text.strip():
                continue
            errors = extract_errors(text)
            result["errors"].extend(errors)
            result["error_count"] += len(errors)
            if errors or log_name == "stderr.log":
                bot_logs.append(f"=== {d.name}/{log_name} ===\n{text}")
    if bot_logs:
        result["log_text"] = (result["log_text"] + "\n\n" if result["log_text"] else "") \
            + "\n\n".join(bot_logs)
    result["errors"] = result["errors"][:100]

    if watcher is not None and watcher.triggered:
        # The battle was stopped rather than finishing. Say so plainly: the result is a
        # verdict about the bridge, not a score that happens to be missing.
        result["ok"] = False
        result["aborted_on_bridge_only_error"] = True
        result["bridge_only_signatures"] = sorted(watcher.found)
        result["score"] = None
        result["scores"] = []
    result["skipped_turn_telemetry"] = skipped_turn_telemetry(
        bot_dirs, capture_skipped_turns, result.get("completed", False),
        len(staged_log_dirs(bot_dirs)))
    test_status = opts.test_skipped_turn_status
    if test_status is not None:
        if not capture_skipped_turns:
            raise ValueError("invalid compatibility-test skipped-turn telemetry status")
        # Let the JVM integration test send a synthetic status through the same checkpoint
        # and registry write path after separately checking how the status is produced.
        result["skipped_turn_telemetry"] = {"status": test_status, "events": None}
    return result


# ----------------------------------------------------------------------------------
# Evaluation & reporting
# ----------------------------------------------------------------------------------

def evaluate(rc, tr, threshold, tr_skipped):
    if tr_skipped:
        return "SKIPPED-TR", None
    rc_ok, tr_ok = rc["ok"], tr["ok"]
    errors = compare_errors(rc.get("error_signatures", []), tr.get("error_signatures", []))
    equivalent_errors = not errors["classic_only"] and not errors["tank_royale_only"]
    if not rc_ok and not tr_ok:
        return ("MATCHED (failure)" if equivalent_errors else "DISCREPANCY (outcome)"), None
    if not rc_ok or not tr_ok:
        return "DISCREPANCY (outcome)", None

    delta = None
    if rc["score"] and rc["score"] > 0 and tr["score"] is not None:
        delta = round((tr["score"] - rc["score"]) / rc["score"] * 100.0, 1)

    if not equivalent_errors:
        return "DISCREPANCY (errors)", delta
    if delta is not None and abs(delta) > threshold:
        return "DISCREPANCY (score)", delta
    if delta is None:
        return "DISCREPANCY (no score)", None
    return "PASS", delta


def write_error_log(engine_dir_name, robot_name, log_text):
    log_dir = ERRORS_DIR / engine_dir_name
    log_dir.mkdir(parents=True, exist_ok=True)
    log_file = log_dir / (sanitize(robot_name) + ".log")
    if log_text.strip():
        log_file.write_text(log_text, encoding="utf-8")
        return True
    log_file.unlink(missing_ok=True)
    return False


def fmt_score(value):
    return "-" if value is None else f"{value:,.0f}"


def fmt_errors(count, engine_dir_name, robot_name, has_log):
    if count == 0:
        return "0"
    if has_log:
        rel = f"errors/{engine_dir_name}/{sanitize(robot_name)}.log"
        return f"[{count}]({rel.replace(' ', '%20')})"
    return str(count)


def describe_setup(entry):
    """How a stored row was actually measured.

    Returns "official" when the row matches its division's official parameters, a compact
    description of the difference when it does not, and "unrecorded" for a row stored before
    the harness recorded per-row setups.

    This exists because the report is regenerated from the state file long after the battles
    ran. A single header describing the current configuration would silently restate every
    stored row as though it had been measured under today's settings -- which is how a stale
    result stops looking stale. The state file holds the truth per row, so the report says it
    per row.
    """
    setup = entry.get("setup")
    division = entry.get("division")
    if not setup:
        return "unrecorded"
    official = DIVISIONS.get(division)
    if official and all(setup.get(k) == official.get(k) for k in
                        ("width", "height", "rounds", "participants")):
        return "official"
    return (f"{setup.get('rounds', '?')} rounds, "
            f"{setup.get('width', '?')}×{setup.get('height', '?')}, "
            f"{setup.get('participants', '?')} bots")


def regenerate_report(state):
    robots = state.get("robots", {})
    counts = {}
    for entry in robots.values():
        status = entry.get("status", "?").split(" ")[0]
        counts[status] = counts.get(status, 0) + 1

    lines = []
    lines.append("# Robocode API Bridge — Compatibility Report")
    lines.append("")
    lines.append(f"Generated: {now_iso()}  ")
    settings = state.get("settings", {})
    divisions = settings.get("divisions") or DIVISIONS
    setup_text = "; ".join(
        f"{name} {d['participants']}× {'team' if d.get('team') else 'robot'}, "
        f"{d['rounds']} rounds, "
        f"{d['width']}×{d['height']}"
        for name, d in sorted(divisions.items()))
    lines.append(f"Battle: robot against itself. Score delta threshold: "
                 f"±{settings.get('threshold', '?')}%.")
    lines.append("")
    lines.append(f"Official division parameters are {setup_text}. **Each row states the setup "
                 f"it was actually measured at**, because a report regenerated after the "
                 f"parameters changed would otherwise describe every stored result as though "
                 f"it had been measured under today's settings (C-003).")
    stale = sorted({describe_setup(e) for e in robots.values()
                    if describe_setup(e) != "official"})
    if stale:
        lines.append("")
        lines.append("Rows not measured at official parameters are not comparable with the "
                     "rumble and must be re-measured before anything is concluded from them: "
                     + ", ".join(f"`{d}`" for d in stale) + ".")
    lines.append("")
    lines.append(f"**Tested: {len(robots)}** — " + ", ".join(
        f"{k}: {v}" for k, v in sorted(counts.items())))
    lines.append("")
    lines.append("| Robot (JAR) | Measured at | RC Score | TR Score | Score Delta (%) "
                 "| RC Errors | TR Errors | Status |")
    lines.append("|---|---|---:|---:|---:|---:|---:|---|")

    for key in sorted(robots):
        entry = robots[key]
        rc = entry.get("rc", {})
        tr = entry.get("tr", {})
        robot_name = Path(key).name[:-4] if key.lower().endswith(".jar") else key
        delta = entry.get("delta_pct")
        delta_str = "-" if delta is None else f"{delta:+.1f}"
        rc_err = fmt_errors(rc.get("error_count", 0), "robocode", robot_name,
                            rc.get("has_log", False))
        tr_err = fmt_errors(tr.get("error_count", 0), "tank-royale", robot_name,
                            tr.get("has_log", False))
        tr_score = fmt_score(tr.get("score"))
        lines.append(f"| {key} | {describe_setup(entry)} | {fmt_score(rc.get('score'))} "
                     f"| {tr_score} | {delta_str} | {rc_err} | {tr_err} "
                     f"| {entry.get('status', '?')} |")

    lines.append("")
    lines.append("Legend: **RC** = classic Robocode, **TR** = Tank Royale (via bridge). "
                 "Scores are the sum of all staged participants' total scores. "
                 "Rows retained as SKIPPED-TR predate team support and are historical only.")
    lines.append("")
    REPORT_FILE.write_text("\n".join(lines), encoding="utf-8")


# ----------------------------------------------------------------------------------
# Main driver
# ----------------------------------------------------------------------------------

def discover_jars(opts):
    jars = []
    collection_root = Path(opts.collection_dir)
    for collection in opts.collections:
        col_dir = collection_root / collection
        if not col_dir.is_dir():
            print(f"WARNING: collection dir not found: {col_dir}", file=sys.stderr)
            continue
        for jar in sorted(col_dir.glob("*.jar")):
            if opts.only and opts.only.lower() not in jar.name.lower():
                continue
            jars.append((collection, jar))
    return jars


def should_run(entry, opts, registry=None, key=None):
    if opts.retest_cause:
        if registry is None or not key:
            return False
        subject = registry.get("subjects", {}).get(key, {})
        diagnosis = diagnosis_for_cause(subject, opts.retest_cause)
        status = subject.get("status") or (entry or {}).get("status", "")
        return is_unresolved(status) and diagnosis is not None
    if entry is None or opts.force:
        return True
    if opts.retry_unresolved and is_unresolved(entry.get("status", "")):
        return True
    if opts.confirm_score and entry.get("status") == "DISCREPANCY (score)":
        return True
    if opts.retry_failed:
        return entry.get("status", "").startswith(("FAIL", "ERROR", "HARNESS", "DISCREPANCY"))
    return False


def retest_option_error(opts, todo=None):
    """Return an actionable invalid-retetest message, or None when selection is valid."""
    if opts.repair and not opts.retest_cause:
        return "--repair requires --retest-cause so it can be linked to a diagnosis."
    if opts.retest_cause and not opts.repair:
        return "--retest-cause requires --repair to preserve repair evidence."
    if todo is not None and opts.retest_cause and not todo:
        return f"No unresolved registry subject is diagnosed with cause: {opts.retest_cause}"
    return None


def check_prerequisites(opts):
    problems = []
    for label, path in [
        ("robot collection", opts.collection_dir),
        ("classic Robocode home", opts.robocode_home),
        ("Tank Royale runner jar", opts.runner_jar),
        ("bridge runtime jar", opts.bridge_api_jar),
        ("bridge command jar", opts.wrapper_jar),
        ("Tank Royale bot-api jar", opts.bot_api_jar),
    ]:
        if not Path(path).exists():
            problems.append(f"  - {label} not found: {path}")
    version_error = validate_robocode_version(opts)
    if version_error:
        problems.append(f"  - {version_error}")
    if shutil.which("java") is None:
        problems.append("  - 'java' not found on PATH (JDK 17+ required)")
    if "meleerumble" in opts.collections:
        try:
            load_melee_opponent_pool(opts.collection_dir)
        except ValueError as exc:
            problems.append(f"  - melee opponent pool invalid: {exc}")

    # Resolved once and reused: the classic side needs a JDK that still has a
    # SecurityManager, and failing here beats failing as a worker that never starts.
    opts.rc_java_exe = resolve_rc_java(opts)
    if opts.rc_java_exe is None:
        problems.append(
            f"  - no JDK {RC_JAVA_MIN_FEATURE} to {RC_JAVA_MAX_FEATURE} found for the classic side. Classic "
            f"Robocode installs a SecurityManager, which JDK 24 removed entirely, so "
            f"-Djava.security.manager=allow is now a fatal VM error rather than a warning. "
            f"Auto-detection only looks on PATH and in the usual install locations, so an "
            f"installed JDK elsewhere will not be found: point --rc-java (or COMPAT_RC_JAVA) "
            f"at it.")

    if problems:
        print("Missing prerequisites:\n" + "\n".join(problems), file=sys.stderr)
        sys.exit(2)


def parse_args():
    p = argparse.ArgumentParser(
        description="Robocode vs. Tank Royale bridge compatibility test",
        formatter_class=argparse.ArgumentDefaultsHelpFormatter)
    p.add_argument("--collections", default=",".join(ALL_COLLECTIONS),
                   help="comma-separated collection subdirectories to test")
    p.add_argument("--rounds", type=int, default=None,
                   help="override the division's official round count (makes results "
                        "incomparable with the rumble; for quick local runs)")
    p.add_argument("--timeout", type=int, default=600,
                   help="max seconds per engine run (battle + JVM startup)")
    p.add_argument("--threshold", type=float, default=25.0,
                   help="score delta %% beyond which a robot is flagged as discrepancy")
    p.add_argument("--only", help="only test jars whose name contains this substring")
    p.add_argument("--limit", type=int, default=DEFAULT_BATCH_SIZE,
                   help="stop after testing N subjects in this checkpoint")
    p.add_argument("--force", action="store_true",
                   help="re-run robots that already have results")
    p.add_argument("--retry-failed", action="store_true",
                   help="re-run failed or discrepant robots (compatibility alias)")
    p.add_argument("--retry-unresolved", action="store_true",
                   help="re-run only currently unresolved parity cases")
    p.add_argument("--confirm-score", action="store_true",
                   help="run five official repeats for score-review cases")
    p.add_argument("--retest-cause",
                   help="re-run unresolved registry cases tagged with this diagnosis cause")
    p.add_argument("--repair",
                   help="repair reference recorded on observations made by --retest-cause")
    p.add_argument("--set-cause", nargs=3, metavar=("SUBJECT", "CAUSE", "OWNER"),
                   help="tag a registry subject with its diagnosed cause and owner")
    p.add_argument("--sync-registry", action="store_true",
                   help="import checkpoint state into the tracked parity registry and exit")
    p.add_argument("--registry-manifest", type=Path,
                   help="JSON manifest for imported observations and local artifact pinning")
    p.add_argument("--report-only", action="store_true",
                   help="regenerate compatibility_report.md from the state file and exit")
    p.add_argument("--collection-dir", default=DEFAULTS["collection_dir"])
    p.add_argument("--robocode-home", default=DEFAULTS["robocode_home"])
    p.add_argument("--runner-jar", default=DEFAULTS["runner_jar"])
    p.add_argument("--bridge-api-jar", default=DEFAULTS["bridge_api_jar"])
    p.add_argument("--wrapper-jar", default=DEFAULTS["wrapper_jar"])
    p.add_argument("--bot-api-jar", default=DEFAULTS["bot_api_jar"])
    p.add_argument("--rc-java", default=DEFAULTS["rc_java"],
                   help="java executable for the classic side; must be JDK 12 to 23, "
                        "since newer releases removed the SecurityManager classic needs "
                        "(auto-detected when not given)")
    p.add_argument("--capture-skipped-turns", action="store_true",
                   help="record Tank Royale bridge skipped-turn events, including warm-up turns")
    p.add_argument("--turn-timeout-micros", type=int, default=None,
                   help="override Tank Royale's turn timeout in microseconds for local probes")
    p.add_argument("--test-skipped-turn-status", choices=("unavailable", "incomplete"),
                   default=None, help=argparse.SUPPRESS)

    gate = p.add_argument_group("regression gate (C-004)")
    gate.add_argument("--regression", action="store_true",
                      help="re-measure the pinned watch list and report movement from "
                           "each recorded baseline; exits non-zero on a regression")
    gate.add_argument("--repeats", type=int, default=None,
                      help=f"battles per side to average (default {REGRESSION_REPEATS})")
    gate.add_argument("--band", type=float, default=None,
                      help="percentage points of movement from baseline that counts as a "
                           f"regression (default {REGRESSION_BAND_POINTS})")

    conf = p.add_argument_group("conformance mode (tier 2)")
    conf.add_argument("--conformance", metavar="JAR",
                      help="run one robot jar on one engine and print the result, "
                           "including each participant's console output, as JSON")
    conf.add_argument("--conformance-source", type=Path,
                      help="compile this bridge-owned robot source against classic before running it")
    conf.add_argument("--conformance-team-source", type=Path,
                      help="compile this bridge-owned team source directory against classic before running it")
    conf.add_argument("--team-class",
                      help="fully qualified team descriptor name for --conformance-team-source")
    conf.add_argument("--engine", choices=("rc", "tr"), default="rc",
                      help="which engine --conformance drives")
    conf.add_argument("--robot-class",
                      help="robot class to select, when it cannot be derived from the "
                           "jar name (classic's test robot jars hold many robots)")
    conf.add_argument("--enemy-class",
                      help="run the selected robot against this opponent fixture instead of copies")
    conf.add_argument("--participants", type=int, default=None,
                      help="participant count for --conformance")
    conf.add_argument("--seed", type=int, default=None,
                      help="Classic's random seed for a battle against --enemy-class (default 0)")
    conf.add_argument("--start-positions", metavar="X,Y,HEADING;...",
                      help="where each robot starts in every round, with Classic's heading. On Tank Royale it needs a "
                           "runner newer than 1.7.0; an older one starts the robots at random")

    trace = p.add_argument_group("trace mode (HARN-005)")
    trace.add_argument("--trace", action="store_true",
                       help="run a state-reporting robot on both engines and print the two "
                            "per-turn streams side by side")
    trace.add_argument("--trace-turns", type=int, default=40,
                       help="how many traced turns to print")

    opts = p.parse_args()
    opts.collections = [c.strip() for c in opts.collections.split(",") if c.strip()]
    return opts


# ----------------------------------------------------------------------------------
# Regression gate (C-004)
# ----------------------------------------------------------------------------------

def load_regression_set():
    if not REGRESSION_SET_FILE.exists():
        return None
    with open(REGRESSION_SET_FILE, encoding="utf-8") as f:
        return json.load(f)


def mean(values):
    values = [v for v in values if v is not None]
    return sum(values) / len(values) if values else None


def measure_repeatedly(jar, classname, version, opts, setup, repeats,
                       enemy_jar_paths=None, enemy_classes=None):
    """Runs the pair of battles `repeats` times and returns the averaged delta.

    Averaging is what makes the comparison mean anything: one watched bot has swung by a
    factor of forty between runs on the classic engine alone (AN-001)."""
    rc_scores, tr_scores, deltas = [], [], []
    bridge_only = []
    telemetry_runs = []
    attempts = 0
    for attempt in range(repeats):
        attempts += 1
        rc = run_rc_battle(jar, classname, version, opts, setup,
                           enemy_jar_paths=enemy_jar_paths,
                           enemy_classes=enemy_classes)
        attach_error_signatures(rc)
        tr = run_tr_battle(jar, classname, version, opts, setup,
                           rc_signatures=classic_signatures(rc),
                           enemy_jar_paths=enemy_jar_paths,
                           enemy_classes=enemy_classes)
        attach_error_signatures(tr)
        if getattr(opts, "capture_skipped_turns", False):
            telemetry_runs.append({
                "attempt": attempts,
                **tr.get("skipped_turn_telemetry", {"status": "incomplete", "events": None}),
            })
        if tr.get("aborted_on_bridge_only_error"):
            bridge_only = tr.get("bridge_only_signatures", [])
            break
        rc_scores.append(rc.get("score"))
        tr_scores.append(tr.get("score"))
        _, delta = evaluate(rc, tr, opts.threshold, False)
        # A repeat where either side failed yields no delta. Counting it as a sample would
        # claim a measurement that was never taken.
        if delta is not None:
            deltas.append(delta)
        print(f"      repeat {attempt + 1}/{repeats}: RC={fmt_score(rc.get('score'))} "
              f"TR={fmt_score(tr.get('score'))} "
              f"delta={'-' if delta is None else f'{delta:+.1f}%'}", flush=True)
    measured = {
        "rc_mean": mean(rc_scores), "tr_mean": mean(tr_scores),
        "delta_mean": mean(deltas), "samples": len(deltas), "attempts": attempts,
        "deltas": deltas,
        "bridge_only_signatures": bridge_only,
    }
    if getattr(opts, "capture_skipped_turns", False):
        measured["skipped_turn_telemetry_runs"] = telemetry_runs
    return measured


def run_regression(opts):
    """Re-measures the pinned watch list and reports movement from each baseline."""
    watch = load_regression_set()
    if watch is None:
        print(f"No regression set at {REGRESSION_SET_FILE}.", file=sys.stderr)
        return 2

    check_prerequisites(opts)
    WORK_DIR.mkdir(parents=True, exist_ok=True)
    repeats = opts.repeats or REGRESSION_REPEATS
    band = opts.band if opts.band is not None else REGRESSION_BAND_POINTS

    regressions, reported = [], []
    for entry in watch["bots"]:
        collection, jar_name = entry["jar"].split("/", 1)
        jar = Path(opts.collection_dir) / collection / jar_name
        if not jar.exists():
            print(f"  MISSING {entry['jar']}", file=sys.stderr)
            continue

        classname, version = split_jar_name(jar_name)
        setup = division_setup(collection, opts, jar_name)
        enemy_jar_paths, enemy_classes = opponent_args(collection, setup, opts)
        print(f"  {entry['jar']} [{entry['state']}] ...", flush=True)
        measured = measure_repeatedly(
            jar, classname, version, opts, setup, repeats,
            enemy_jar_paths=enemy_jar_paths, enemy_classes=enemy_classes)
        if "skipped_turn_telemetry_runs" in measured:
            print("    skipped-turn telemetry runs: " + json.dumps(
                measured["skipped_turn_telemetry_runs"], separators=(",", ":")), flush=True)

        if measured["bridge_only_signatures"]:
            verdict = "BRIDGE-ONLY ERROR"
            print("    bridge-only signatures: " + json.dumps([
                {"exception": exception, "origin": origin}
                for exception, origin in measured["bridge_only_signatures"]
            ], separators=(",", ":")), flush=True)
            regressions.append((entry, measured, verdict))
        elif measured["samples"] == 0:
            # Not the same as "no baseline". Nothing was measured at all, and a gate that
            # reports green for a bot it could not run is worse than no gate (C-004).
            verdict = (f"NOT MEASURED ({measured['attempts']} attempt(s), "
                       f"no comparable score)")
            regressions.append((entry, measured, verdict))
        elif entry["state"] == "noise":
            # Reported, never fails the run. A gate that fires on the same bot every time
            # is a gate people learn to ignore (C-004).
            verdict = "noise (reported, not gated)"
        elif measured["delta_mean"] is None or entry.get("baseline_delta_pct") is None:
            verdict = "NO BASELINE"
        else:
            movement = abs(measured["delta_mean"] - entry["baseline_delta_pct"])
            if movement > band:
                verdict = f"REGRESSED (moved {movement:.1f} points)"
                regressions.append((entry, measured, verdict))
            else:
                verdict = f"ok (moved {movement:.1f} points)"
        reported.append((entry, measured, verdict))
        print(f"    -> {verdict}", flush=True)

    print("\nRegression summary:")
    for entry, measured, verdict in reported:
        mean_str = "-" if measured["delta_mean"] is None else f"{measured['delta_mean']:+.1f}%"
        print(f"  {entry['jar']:<50} {mean_str:>8}  {verdict}")

    if regressions:
        print(f"\n{len(regressions)} regression(s).", file=sys.stderr)
        return 1
    print("\nNo regressions.")
    return 0


# ----------------------------------------------------------------------------------
# Trace mode (HARN-005)
# ----------------------------------------------------------------------------------

TRACE_ROBOT_DIR = BASE_DIR / "trace-robot"
TRACE_ROBOT_CLASS = "tracing.TraceRobot"
TRACE_PREFIX = "TRACE "


def compile_trace_robot(opts):
    """Compiles the trace robot against the classic API. Returns (class_dir, error).

    Compiled once against classic's `robocode.jar` and then run on both engines: the bridge
    reproduces that same API, so one class file is a valid robot for either. That is the
    same property the rumble jars rely on, applied deliberately."""
    out_dir = WORK_DIR / "trace-classes"
    clean_dir(out_dir)
    source = TRACE_ROBOT_DIR / "tracing" / "TraceRobot.java"
    if not source.exists():
        return None, f"trace robot source not found: {source}"

    classpath = str(Path(opts.robocode_home) / "libs" / "*")
    cmd = [javac_beside(opts.rc_java_exe),
           "-cp", classpath, "-d", str(out_dir), str(source)]
    try:
        completed = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
    except (OSError, subprocess.SubprocessError) as e:
        return None, f"could not run javac: {e}"
    if completed.returncode != 0:
        return None, f"trace robot did not compile:\n{completed.stdout}\n{completed.stderr}"
    return out_dir, None


def compile_conformance_robot(opts, source: Path):
    """Compiles a bridge-owned conformance probe against the classic API."""
    out_dir = WORK_DIR / "conformance-probe-classes"
    clean_dir(out_dir)
    if not source.exists():
        return None, f"conformance probe source not found: {source}"

    classpath = str(Path(opts.robocode_home) / "libs" / "*")
    cmd = [javac_beside(opts.rc_java_exe), "-cp", classpath, "-d", str(out_dir), str(source)]
    try:
        completed = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
    except (OSError, subprocess.SubprocessError) as e:
        return None, f"could not compile conformance probe: {e}"
    if completed.returncode != 0:
        return None, f"conformance probe did not compile:\n{completed.stdout}\n{completed.stderr}"
    return out_dir, None


def compile_conformance_team(opts, source_dir: Path):
    """Compiles all bridge-owned team probe sources against the classic API."""
    out_dir = WORK_DIR / "conformance-team-classes"
    clean_dir(out_dir)
    if not source_dir.is_dir():
        return None, f"conformance team source directory not found: {source_dir}"
    sources = sorted(source_dir.rglob("*.java"))
    if not sources:
        return None, f"conformance team source directory has no Java sources: {source_dir}"

    classpath = str(Path(opts.robocode_home) / "libs" / "*")
    cmd = [javac_beside(opts.rc_java_exe), "-cp", classpath, "-d", str(out_dir)]
    cmd.extend(str(source) for source in sources)
    try:
        completed = subprocess.run(cmd, capture_output=True, text=True, timeout=180)
    except (OSError, subprocess.SubprocessError) as e:
        return None, f"could not run javac: {e}"
    if completed.returncode != 0:
        return None, f"conformance team did not compile:\n{completed.stdout}\n{completed.stderr}"
    return out_dir, None


def javac_beside(java_exe):
    """The javac that ships next to a given java executable.

    Derived from the path rather than substituted into it: `str.replace` rewrites every
    occurrence, so a JDK installed under a directory whose own name contains "java" would
    yield a javac path that does not exist."""
    if java_exe == "java":
        return "javac"
    exe = Path(java_exe)
    return str(exe.with_name("javac" + exe.suffix))


def trace_lines(consoles):
    """The trace lines one participant printed, in order."""
    for console in consoles:
        lines = [ln.strip() for ln in console.splitlines() if ln.strip().startswith(TRACE_PREFIX.strip())]
        if lines:
            return lines
    return []


def run_trace(opts):
    """Runs the trace robot on both engines and prints the two per-turn streams side by side.

    This is the diagnostic M-002 and M-003 ask for. Those milestones say to compare
    behaviour for bots that score differently with no errors, and until now there was no
    tool that could show behaviour at all -- only the score at the end."""
    check_prerequisites(opts)
    WORK_DIR.mkdir(parents=True, exist_ok=True)

    class_dir, error = compile_trace_robot(opts)
    if error:
        print(error, file=sys.stderr)
        return 2

    setup = dict(DIVISIONS["roborumble"])
    setup["rounds"] = opts.rounds or 1

    streams = {}
    for engine in ("rc", "tr"):
        print(f"  tracing on {engine} ...", flush=True)
        jar = class_dir
        version = None
        if engine == "tr":
            packaged, pack_error = package_test_robot_jar(
                class_dir, TRACE_ROBOT_CLASS, WORK_DIR / "conformance")
            if pack_error:
                print(pack_error, file=sys.stderr)
                return 2
            jar, version = packaged, "1.0"
        if engine == "rc":
            result = run_rc_battle(jar, TRACE_ROBOT_CLASS, version, opts, setup)
            consoles = result.get("consoles") or read_worker_consoles(WORK_DIR / "rc-result.json")
        else:
            result = run_tr_battle(jar, TRACE_ROBOT_CLASS, version, opts, setup)
            consoles = collect_bot_consoles()
        streams[engine] = trace_lines(consoles)

    limit = opts.trace_turns
    rc_lines, tr_lines = streams["rc"][:limit], streams["tr"][:limit]
    if not rc_lines or not tr_lines:
        print("No trace output captured. classic lines: "
              f"{len(streams['rc'])}, bridge lines: {len(streams['tr'])}", file=sys.stderr)
        return 1

    print(f"\nFirst {min(len(rc_lines), len(tr_lines))} traced turns. "
          f"'|' marks a line where the two engines disagree.\n")
    print(f"{'':2} {'classic Robocode':<95} bridge")
    for index in range(max(len(rc_lines), len(tr_lines))):
        rc = rc_lines[index] if index < len(rc_lines) else ""
        tr = tr_lines[index] if index < len(tr_lines) else ""
        mark = " " if rc == tr else "|"
        print(f"{mark:2} {rc:<95} {tr}")

    differing = sum(1 for a, b in zip(rc_lines, tr_lines) if a != b)
    print(f"\n{differing} of {min(len(rc_lines), len(tr_lines))} compared lines differ.")
    print("A divergence is expected to grow once the robots interact -- Tank Royale has no "
          "seed, so the battles are not the same battle (AN-002). The early turns, before "
          "anything is scanned, are where a real mapping fault shows.")
    return 0


# ----------------------------------------------------------------------------------
# Conformance mode (tier 2 of PDR-001)
# ----------------------------------------------------------------------------------

def package_test_robot_jar(class_dir: Path, robot_class, out_dir: Path):
    """Packages one robot from a directory of compiled classes into a valid Robocode
    robot jar.

    Classic reads a directory of classes directly, but the bridge command needs a real
    robot jar: it locates robots by their `.properties` descriptor, and a plain classes
    jar has none. Classic's test robots ship as compiled classes without descriptors, so
    the descriptor is generated here rather than expected in the source tree -- which
    also keeps the other repository untouched (C-007).

    Only the selected robot's own classes are included, so one battle cannot accidentally
    pick up a sibling test robot."""
    package, _, simple_name = robot_class.rpartition(".")
    package_path = package.replace(".", "/")
    source_pkg_dir = class_dir / package_path
    if not source_pkg_dir.is_dir():
        return None, f"no package directory for {robot_class} under {class_dir}"

    # The robot class plus its inner classes (Robot$1.class and friends).
    members = sorted(p for p in source_pkg_dir.iterdir()
                     if p.is_file() and p.suffix == ".class"
                     and (p.stem == simple_name or p.stem.startswith(simple_name + "$")))
    if not members:
        return None, f"no compiled classes for {robot_class} in {source_pkg_dir}"

    staging = out_dir / "robot-src"
    clean_dir(staging)
    target_pkg_dir = staging / package_path
    target_pkg_dir.mkdir(parents=True, exist_ok=True)
    for member in members:
        shutil.copyfile(member, target_pkg_dir / member.name)

    (target_pkg_dir / f"{simple_name}.properties").write_text(
        "#Robocode Robot\n"
        f"robot.classname={robot_class}\n"
        "robot.version=1.0\n"
        f"robot.description=Conformance test robot {robot_class}\n"
        "robot.author.name=Robocode\n"
        "robocode.version=1.8.3.0\n",
        encoding="utf-8")

    jar_path = out_dir / f"{robot_class}_1.0.jar"
    if jar_path.exists():
        jar_path.unlink()
    shutil.make_archive(str(jar_path.with_suffix("")), "zip", root_dir=str(staging))
    Path(str(jar_path.with_suffix("")) + ".zip").rename(jar_path)
    return jar_path, None


def package_test_team_jar(class_dir: Path, team_class, source_dir: Path, out_dir: Path):
    """Packages a bridge-owned team probe and its descriptor for both engines."""
    package, _, simple_name = team_class.rpartition(".")
    descriptor_source = source_dir / f"{simple_name}.team"
    if not descriptor_source.exists():
        return None, f"conformance team descriptor not found: {descriptor_source}"

    properties = {}
    for line in descriptor_source.read_text(encoding="utf-8").splitlines():
        stripped = line.strip()
        if stripped and not stripped.startswith("#") and "=" in stripped:
            key, value = stripped.split("=", 1)
            properties[key.strip()] = value.strip()
    members = []
    for token in properties.get("team.members", "").split(","):
        member = token.strip().split(" ", 1)[0]
        if member:
            members.append(member)
    if not members:
        return None, f"conformance team descriptor has no members: {descriptor_source}"

    staging = out_dir / "team-src"
    clean_dir(staging)
    for class_file in class_dir.rglob("*.class"):
        target = staging / class_file.relative_to(class_dir)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(class_file, target)

    package_dir = staging / package.replace(".", "/")
    package_dir.mkdir(parents=True, exist_ok=True)
    for member in members:
        member_package, _, member_simple_name = member.rpartition(".")
        member_dir = staging / member_package.replace(".", "/")
        member_dir.mkdir(parents=True, exist_ok=True)
        (member_dir / f"{member_simple_name}.properties").write_text(
            "#Robocode Robot\n"
            f"robot.classname={member}\n"
            "robot.version=1.0\n"
            f"robot.description=Conformance team member {member}\n"
            "robot.author.name=Robocode\n"
            "robocode.version=1.8.3.0\n",
            encoding="utf-8")

    descriptor_target = package_dir / descriptor_source.name
    shutil.copyfile(descriptor_source, descriptor_target)
    jar_path = out_dir / f"{team_class}_1.0.jar"
    if jar_path.exists():
        jar_path.unlink()
    shutil.make_archive(str(jar_path.with_suffix("")), "zip", root_dir=str(staging))
    Path(str(jar_path.with_suffix("")) + ".zip").rename(jar_path)
    return jar_path, None


def battle_log(out_file: Path):
    """When the bots joined, were ready and left, and the game started and ended, with every warning.

    A robot that never acted leaves nothing in its own console, so this is what tells whether it had a battle."""
    try:
        with open(out_file, encoding="utf-8") as f:
            lines = json.load(f).get("runnerLog", [])
    except (json.JSONDecodeError, OSError):
        return []
    plain = [re.sub(r"\x1b\[[0-9;]*m", "", line) for line in lines]
    return [line for line in plain if re.search(r"Bot (joined|ready|left)|[Gg]ame|WARN|ERROR|SEVERE", line)]


def runner_version(runner_jar):
    """The Tank Royale release a runner jar was built as, from its manifest, or None when unreadable."""
    try:
        with zipfile.ZipFile(runner_jar) as jar:
            manifest = jar.read("META-INF/MANIFEST.MF").decode("utf-8", "replace")
    except (OSError, KeyError, zipfile.BadZipFile):
        return None
    for line in manifest.splitlines():
        if line.startswith("Implementation-Version:"):
            return line.split(":", 1)[1].strip() or None
    return None


def run_conformance(opts):
    """Runs one robot on one engine and prints the result, including each participant's
    console output, as JSON on stdout.

    This is what the conformance test beds drive. They need the same staging the sweep
    uses -- wrapper invocation, boot-script patching, per-instance log files -- and a
    second implementation of that in Java would be the duplication most likely to drift,
    so the beds call this instead of reimplementing it."""
    jar = Path(opts.conformance)
    if not jar.exists():
        print(json.dumps({"ok": False, "fatal": f"robot source not found: {jar}"}))
        return 2

    check_prerequisites(opts)
    WORK_DIR.mkdir(parents=True, exist_ok=True)

    classname, version = split_jar_name(jar.name)
    if opts.robot_class:
        classname, version = opts.robot_class, None
    enemy_jar = None

    if opts.conformance_team_source:
        if not opts.team_class:
            print(json.dumps({"ok": False, "fatal": "--team-class is required with --conformance-team-source"}))
            return 2
        class_dir, error = compile_conformance_team(opts, opts.conformance_team_source)
        if error:
            print(json.dumps({"ok": False, "fatal": error}))
            return 2
        packaged, error = package_test_team_jar(
            class_dir, opts.team_class, opts.conformance_team_source, WORK_DIR / "conformance-team")
        if error:
            print(json.dumps({"ok": False, "fatal": error}))
            return 2
        jar, classname, version = packaged, opts.team_class, "1.0"
        setup = dict(DIVISIONS["teamrumble"])
        setup["team"] = True
        if opts.rounds is not None:
            setup["rounds"] = opts.rounds
    else:
        if opts.robot_class:
            classname, version = opts.robot_class, None
        setup = dict(DIVISIONS["roborumble"])
        if opts.rounds is not None:
            setup["rounds"] = opts.rounds
        if opts.participants is not None:
            setup["participants"] = opts.participants
        if opts.enemy_class:
            # An explicit opponent is a 1-vs-1 fixture, matching classic Robocode's test bed.
            setup["participants"] = 2

    if opts.conformance_source:
        class_dir, error = compile_conformance_robot(opts, opts.conformance_source)
        if error:
            print(json.dumps({"ok": False, "fatal": error}))
            return 2
        packaged, error = package_test_robot_jar(class_dir, classname, WORK_DIR / "conformance")
        if error:
            print(json.dumps({"ok": False, "fatal": error}))
            return 2
        jar, version = packaged, "1.0"
    elif not opts.conformance_team_source and jar.is_dir():
        # Package the one robot under test, for both engines.
        #
        # The bridge side needs a real robot jar because the wrapper finds robots by their
        # .properties descriptor. The classic side would read the class directory directly,
        # but that directory holds classic's whole test-robot suite -- including robots that
        # are deliberately invalid, to test the repository's own error handling. Scanning
        # them reports errors that have nothing to do with the robot under test, and a
        # conformance run cannot tell those apart from a real fault.
        #
        # Packaging one robot means the repository contains exactly what is being tested.
        packaged, error = package_test_robot_jar(jar, classname, WORK_DIR / "conformance")
        if error:
            print(json.dumps({"ok": False, "fatal": error}))
            return 2
        jar, version = packaged, "1.0"

    if opts.enemy_class:
        # The installed classic robots are an external, read-only fixture (C-007). Package
        # only the requested opponent into a temporary jar so both engines receive the same
        # class and descriptor without modifying the installation.
        enemy_classes = Path(opts.robocode_home) / "robots"
        packaged, error = package_test_robot_jar(
            enemy_classes, opts.enemy_class, WORK_DIR / "conformance-enemy")
        if error:
            print(json.dumps({"ok": False, "fatal": error}))
            return 2
        enemy_jar = packaged

    if opts.engine == "rc":
        result = run_rc_battle(jar, classname, version, opts, setup,
                               enemy_jar, opts.enemy_class)
        consoles = result.pop("consoles", None)
        if consoles is None:
            consoles = read_worker_consoles(WORK_DIR / "rc-result.json")
        result["consoles"] = consoles
    else:
        result = run_tr_battle(jar, classname, version, opts, setup,
                               enemy_jar_path=enemy_jar, enemy_class=opts.enemy_class)
        # The bridge side's console output is whatever the bot processes wrote.
        staging_dirs = [WORK_DIR / "tr-bots"]
        if opts.enemy_class:
            staging_dirs.append(WORK_DIR / "tr-bots-enemy")
        result["consoles"] = collect_bot_consoles(staging_dirs)
        result["runner_version"] = runner_version(opts.runner_jar)
        result["battle_log"] = battle_log(WORK_DIR / "tr-result.json")
    if "skipped_turn_telemetry" not in result:
        result["skipped_turn_telemetry"] = {
            "status": "unavailable" if opts.capture_skipped_turns else "disabled",
            "events": None,
        }
    result.pop("log_text", None)
    result["setup"] = setup
    print(json.dumps(result))
    return 0 if result.get("ok") else 1


def read_worker_consoles(out_file: Path):
    try:
        with open(out_file, encoding="utf-8") as f:
            return json.load(f).get("consoles", [])
    except (OSError, ValueError):
        return []


def collect_bot_consoles(staging_dirs=None):
    """Each staged bot instance writes its own stdout/stderr; return them per instance."""
    consoles = []
    for staging in staging_dirs or [WORK_DIR / "tr-bots"]:
        if not staging.exists():
            continue
        dirs = sorted({path.parent for path in staging.rglob("*.log")})
        for d in dirs:
            text = read_capped(d / "stdout.log") + read_capped(d / "stderr.log")
            if text.strip():
                consoles.append(text)
    return consoles


def division_setup(collection, opts, subject_name=None):
    """The official parameters for a division (C-003), with --rounds as a deliberate
    override for quick local runs. Overriding makes the result incomparable with the
    rumble, so the report records the setup each row was measured at."""
    setup = dict(DIVISIONS.get(collection, DIVISIONS["roborumble"]))
    if opts.rounds is not None:
        setup["rounds"] = opts.rounds
    if collection == "meleerumble":
        pool = load_melee_opponent_pool(opts.collection_dir)
        setup["opponent_pool"] = pool
        if subject_name is not None:
            selected_names = select_melee_opponent_names(subject_name, pool)
            by_name = {entry["jar"]: entry for entry in pool}
            setup["opponents"] = [by_name[name] for name in selected_names]
    return setup


def opponent_args(collection, setup, opts):
    """Resolve the exact opponent jars recorded in a subject's setup."""
    if collection != "meleerumble":
        return [], []
    entries = setup.get("opponents", [])
    paths = [Path(opts.collection_dir) / collection / entry["jar"] for entry in entries]
    selectors = []
    for entry in entries:
        classname, version = split_jar_name(entry["jar"])
        selectors.append(classname if version is None else f"{classname} {version}")
    return paths, selectors


def main():
    opts = parse_args()

    option_error = retest_option_error(opts)
    if option_error:
        print(option_error, file=sys.stderr)
        return 2

    if opts.conformance:
        return run_conformance(opts)
    if opts.regression:
        return run_regression(opts)
    if opts.trace:
        return run_trace(opts)

    DATA_DIR.mkdir(parents=True, exist_ok=True)
    state = load_state()
    state["settings"] = {"rounds": opts.rounds, "threshold": opts.threshold,
                         "divisions": DIVISIONS}

    if opts.report_only:
        regenerate_report(state)
        print(f"Report regenerated: {REPORT_FILE}")
        return 0

    if opts.sync_registry:
        version_error = validate_robocode_version(opts)
        if version_error:
            print(version_error, file=sys.stderr)
            return 2
        added = sync_parity_registry(state, opts)
        print(f"Parity registry synchronized: {added} observation(s) added.")
        return 0

    if opts.set_cause:
        subject_key, cause, owner = opts.set_cause
        registry = load_registry(PARITY_REGISTRY_FILE)
        subject = registry.get("subjects", {}).get(subject_key)
        if subject is None:
            print(f"Registry subject not found: {subject_key}", file=sys.stderr)
            return 2
        add_diagnosis(subject, cause, owner, now_iso())
        save_registry(registry, PARITY_REGISTRY_FILE, PARITY_REGISTRY_REPORT)
        print(f"Tagged {subject_key} with cause {cause} ({owner}).")
        return 0

    check_prerequisites(opts)
    WORK_DIR.mkdir(parents=True, exist_ok=True)

    jars = discover_jars(opts)
    registry = load_registry(PARITY_REGISTRY_FILE)
    todo = [(c, j) for c, j in jars
            if should_run(state["robots"].get(f"{c}/{j.name}"), opts, registry, f"{c}/{j.name}")]
    option_error = retest_option_error(opts, todo)
    if option_error:
        print(option_error, file=sys.stderr)
        return 2
    print(f"Found {len(jars)} jars; {len(jars) - len(todo)} already tested, "
          f"{len(todo)} to test.")

    tested = 0
    checkpoint_state = {"robots": {}}
    session_started = time.monotonic()
    try:
        for collection, jar in todo:
            if opts.limit is not None and tested >= opts.limit:
                break
            key = f"{collection}/{jar.name}"
            robot_name = jar.name[:-4]
            classname, version = split_jar_name(jar.name)
            index = f"[{tested + 1}/{min(len(todo), opts.limit or len(todo))}]"
            print(f"{index} {key} ...", flush=True)

            setup = division_setup(collection, opts, jar.name)
            enemy_jar_paths, enemy_classes = opponent_args(collection, setup, opts)
            diagnosis = diagnosis_for_cause(
                registry.get("subjects", {}).get(key, {}), opts.retest_cause) \
                if opts.retest_cause else None
            retest = ({"cause": diagnosis["cause"], "owner": diagnosis.get("owner"),
                       "diagnosis_id": diagnosis["id"], "repair": opts.repair}
                      if diagnosis else None)
            if opts.confirm_score:
                measured = measure_repeatedly(
                    jar, classname, version, opts, setup, REGRESSION_REPEATS,
                    enemy_jar_paths=enemy_jar_paths, enemy_classes=enemy_classes)
                if measured["bridge_only_signatures"]:
                    status = "DISCREPANCY (errors)"
                elif measured["samples"] < REGRESSION_REPEATS:
                    status = "DISCREPANCY (outcome)"
                elif score_gap_confirmed(measured["deltas"], REGRESSION_BAND_POINTS):
                    status = "CONFIRMED (score)"
                else:
                    status = "MATCHED (score noise)"
                state["robots"][key] = {
                    "status": status,
                    "delta_pct": measured["delta_mean"],
                    "division": collection,
                    "setup": setup,
                    "rc": {"ok": measured["samples"] == REGRESSION_REPEATS, "score": measured["rc_mean"], "errors": []},
                    "tr": {"ok": measured["samples"] == REGRESSION_REPEATS, "score": measured["tr_mean"], "errors": []},
                    "confirmation": measured,
                    "completed_at": now_iso(),
                }
                if retest:
                    state["robots"][key]["retest"] = retest
                checkpoint_state["robots"][key] = state["robots"][key]
                save_state(state)
                regenerate_report(state)
                tested += 1
                print(f"    confirmation delta={measured['delta_mean']!s} -> {status}", flush=True)
                continue
            rc = run_rc_battle(
                jar, classname, version, opts, setup,
                enemy_jar_paths=enemy_jar_paths, enemy_classes=enemy_classes)
            attach_error_signatures(rc)
            rc["has_log"] = write_error_log("robocode", robot_name, rc.pop("log_text", ""))

            # The classic side has already run, so its signatures are the baseline the
            # bridge side is judged against (C-004).
            if rc.get("stop_sweep"):
                tr = {
                    "ok": False, "score": None, "scores": [], "error_count": 1,
                    "elapsed": 0.0,
                    "errors": ["HARNESS: Tank Royale side skipped after classic process cleanup failed"],
                    "error_signatures": [], "bridge_only_signatures": None,
                    "has_log": False, "skipped": None, "stop_sweep": True,
                    "skipped_turn_telemetry": {
                        "status": "incomplete" if opts.capture_skipped_turns else "disabled",
                        "events": None,
                    },
                }
            else:
                tr = run_tr_battle(
                    jar, classname, version, opts, setup,
                    rc_signatures=classic_signatures(rc),
                    enemy_jar_paths=enemy_jar_paths, enemy_classes=enemy_classes)
            attach_error_signatures(tr)
            tr["has_log"] = write_error_log("tank-royale", robot_name,
                                            tr.pop("log_text", ""))

            status, delta = evaluate(rc, tr, opts.threshold, False)
            state["robots"][key] = {
                "status": status,
                "delta_pct": delta,
                "division": collection,
                "setup": setup,
                "rc": {k: rc.get(k) for k in
                       ("ok", "score", "scores", "error_count", "elapsed",
                        "errors", "error_signatures", "has_log", "selected")},
                "tr": {k: tr.get(k) for k in
                       ("ok", "score", "scores", "error_count", "elapsed",
                        "errors", "error_signatures", "bridge_only_signatures", "has_log",
                        "skipped", "skipped_turn_telemetry")},
                "completed_at": now_iso(),
            }
            if retest:
                state["robots"][key]["retest"] = retest
            checkpoint_state["robots"][key] = state["robots"][key]
            save_state(state)
            regenerate_report(state)
            tested += 1

            delta_str = "-" if delta is None else f"{delta:+.1f}%"
            tr_str = (f"{fmt_score(tr['score'])} ({tr['error_count']} err, "
                      f"{tr['elapsed']:.0f}s)")
            print(f"    RC={fmt_score(rc['score'])} ({rc['error_count']} err, "
                  f"{rc['elapsed']:.0f}s)  TR={tr_str}  delta={delta_str}  -> {status}",
                  flush=True)
            if rc.get("stop_sweep") or tr.get("stop_sweep"):
                sync_parity_registry(checkpoint_state, opts)
                print("Stopped this checkpoint because process cleanup did not complete.",
                      file=sys.stderr)
                return 2
    except KeyboardInterrupt:
        print("\nInterrupted — progress saved. Re-run to resume.", file=sys.stderr)
        save_state(state)
        regenerate_report(state)
        sync_parity_registry(checkpoint_state, opts)
        return 130

    save_state(state)
    regenerate_report(state)
    sync_parity_registry(checkpoint_state, opts)
    elapsed_min = (time.monotonic() - session_started) / 60
    print(f"\nDone. Tested {tested} robots in {elapsed_min:.1f} min. "
          f"Report: {REPORT_FILE}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
