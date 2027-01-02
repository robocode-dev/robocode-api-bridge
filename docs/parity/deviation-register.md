---
id: REG-001
type: deviation-register
status: active
links: [P-001, M-155, CAP-007, CRIT-007, PDR-003, PDR-008, PDR-006, IDR-012, IDR-009]
title: Deviation register of the differences between Classic Robocode and the bridge
---

# REG-001 — Deviation register

This page holds every known difference between Classic Robocode and the bridge running on Tank Royale, one entry per cause rather than per robot, with its status, the analyses that describe it and the lesson it taught. The guide's compatibility limits and the changelog's known limitations are written from its open and deliberate entries.

HARN-009's tests keep the page honest. They fail when an active analysis is neither cited by an entry nor classified below as recording no difference, when a cause in the parity registry's diagnosis events whose owner is not the robot, the harness or the collection has no entry, when an entry names an analysis, change, decision or test that does not exist, or when the wording of an open or deliberate entry is missing from the guide's limits or the changelog's known limitations.

## Format

Each entry is a heading with the entry's key and a short title, followed by these fields:

| Field | Content |
|---|---|
| Status | `open`, `closed` or `deliberate`. |
| Analyses | The analyses that describe the difference, as `AN` identities. |
| Registry causes | The parity registry's diagnosis causes the entry covers, as `` `cause` `` names; `undiagnosed unresolved cases` for the registry's unresolved cases that carry no diagnosis; or `none`. |
| Reproduction | For an open or deliberate entry: `deterministic`, `intermittent (cause: AN-xxx)` naming the analysis of its cause, which the entry also cites, or `not established` for an entry whose cause nobody has located. |
| Closed by | For a closed entry only: the change that closed it, as a `CH` identity or, for a fix made directly or upstream, the commit; and at least one test that proves the fix, as `` `TestClass.testMethod` ``. |
| Decision | For a deliberate entry only: the decision that makes the difference deliberate. |
| Users see | For an open or deliberate entry: the quoted wording that appears in both the guide's compatibility limits and the changelog's known limitations, or `not user-facing:` with the reason. |
| Lesson | One sentence. |

[`PDR-008`](../decisions/PDR-008-deviation-register-judgment-rules.md) decides when an entry is closed: only when a test proves the fix, and only when every Tank Royale release the bridge supports has it. A difference that a commit fixed but no test proves stays open, and its "Users see" field names the fix. A robot's own error that occurs on one engine only, for a reason nobody has located, is an open entry rather than a robot fault. The register does not change the parity registry's own statuses; a bridge-owned case that is still marked unresolved after its fix is refreshed by the harness's next retest.

[`PDR-009`](../decisions/PDR-009-register-admission-requires-reproduction.md) decides when a difference enters the register: only after it reproduces, either in every repetition of the situation that triggers it or, when only in some, with an analysis that names the cause. Host load alone is not a cause. A conformance case is repeated with the suite's `conformance.repeats` property, which reports each difference as deterministic or intermittent.

Commits named for a direct or upstream fix are checked for form only, because continuous integration clones without history.

The order is open entries first, then deliberate, then closed.

## Entries

### `confirmed-score-gap-without-located-cause` — Score gaps confirmed by repeated pairs without a located cause

- Status: open
- Analyses: AN-021, AN-031, AN-036, AN-102, AN-105, AN-110, AN-111, AN-114, AN-115, AN-116, AN-118, AN-119, AN-121, AN-122, AN-124, AN-125, AN-126, AN-127, AN-136, AN-138, AN-139, AN-147, AN-148, AN-149, AN-150, AN-151, AN-152, AN-154, AN-157, AN-158, AN-159, AN-161, AN-163, AN-164, AN-165, AN-166, AN-167, AN-169, AN-174, AN-175, AN-176, AN-178, AN-179, AN-180, AN-181, AN-253, AN-254, AN-255, AN-256, AN-257, AN-258, AN-259, AN-260, AN-261, AN-262, AN-263, AN-268, AN-270, AN-271, AN-276, AN-277, AN-278, AN-279, AN-280, AN-281, AN-286, AN-287, AN-288, AN-289, AN-290, AN-291, AN-292, AN-293, AN-295, AN-296, AN-297, AN-300, AN-301, AN-302, AN-304, AN-305, AN-378, AN-381, AN-382, AN-383, AN-386, AN-387, AN-390, AN-391, AN-393, AN-394, AN-395, AN-396, AN-397, AN-400, AN-401, AN-402, AN-403, AN-404, AN-405, AN-408, AN-410, AN-411, AN-412, AN-413, AN-415, AN-417, AN-418, AN-419, AN-420, AN-421, AN-422, AN-423, AN-424, AN-426, AN-429, AN-431, AN-432, AN-434, AN-436, AN-437, AN-438, AN-439, AN-440, AN-441, AN-443, AN-444, AN-445, AN-446, AN-447, AN-448, AN-449, AN-450, AN-451, AN-452, AN-453, AN-456, AN-458, AN-459, AN-461, AN-462, AN-463, AN-470, AN-473, AN-476, AN-477, AN-491, AN-493, AN-494, AN-495, AN-497, AN-498, AN-499, AN-500, AN-501, AN-502, AN-503, AN-505, AN-506, AN-507, AN-508, AN-509, AN-510, AN-511, AN-513, AN-514, AN-515, AN-517, AN-518, AN-519, AN-520, AN-521, AN-522, AN-523, AN-524, AN-525, AN-526, AN-527, AN-529, AN-530, AN-531, AN-532, AN-533, AN-535, AN-536, AN-538, AN-539, AN-540, AN-543, AN-544, AN-546, AN-547, AN-548, AN-549, AN-550, AN-551, AN-553, AN-554, AN-555, AN-556, AN-557, AN-558, AN-559, AN-560, AN-561, AN-562, AN-563, AN-564, AN-565, AN-566, AN-569, AN-570, AN-571, AN-572, AN-574, AN-576, AN-577, AN-578, AN-579, AN-580, AN-581, AN-582, AN-583, AN-584, AN-587, AN-588, AN-589, AN-590, AN-592, AN-593, AN-595, AN-596, AN-597, AN-598, AN-599, AN-600, AN-601, AN-602, AN-603, AN-604, AN-605, AN-606, AN-607, AN-608, AN-609, AN-610, AN-611, AN-612, AN-614, AN-615, AN-616, AN-617, AN-618, AN-619, AN-620, AN-622, AN-623, AN-625, AN-626, AN-627, AN-628, AN-629, AN-630, AN-631, AN-632, AN-633, AN-634, AN-635, AN-636, AN-638, AN-639, AN-641, AN-643, AN-644, AN-645, AN-647, AN-648, AN-649, AN-650, AN-651, AN-652, AN-653, AN-654, AN-655, AN-656, AN-662, AN-663, AN-664, AN-665, AN-667, AN-671, AN-672, AN-673, AN-674, AN-675, AN-676, AN-677, AN-678, AN-679, AN-680, AN-681, AN-682, AN-683, AN-684, AN-687, AN-688, AN-689, AN-690, AN-691, AN-692, AN-695, AN-754, AN-755, AN-756, AN-757
- Registry causes: undiagnosed unresolved cases, `unresolved-confirmed-team-score-gap`
- Reproduction: not established
- Users see: "not every robot behaves or scores exactly the same"
- Lesson: A score gap that repeated pairs confirm names no cause, so locating one takes per-turn evidence from both engines rather than more score runs.

### `outcome-discrepancy-without-located-cause` — Missing scores and outcome or error asymmetries without a located cause

- Status: open
- Analyses: AN-022, AN-108, AN-109, AN-134, AN-137, AN-140, AN-142, AN-156, AN-173, AN-266, AN-269, AN-272, AN-273, AN-282, AN-299, AN-385, AN-407, AN-409, AN-427, AN-430, AN-433, AN-442, AN-455, AN-460, AN-479, AN-485, AN-496, AN-534, AN-552, AN-613, AN-699, AN-702
- Registry causes: `unresolved-phoenix-melee-position-history`, `unresolved-xmen-comparator-contract`, `unresolved-firestarter-wave-history`, `unresolved-tidalwave-target-lifecycle`
- Reproduction: not established
- Users see: "not every robot behaves or scores exactly the same"
- Lesson: An outcome that differs between the engines stays a parity case until someone names the input that differs, even when the failing frame is in the robot.

### `robot-error-on-one-engine-without-located-trigger` — A robot's own error that occurs on one engine only, for a reason nobody located

- Status: open
- Analyses: AN-026, AN-043, AN-046, AN-065, AN-070, AN-112, AN-129, AN-132, AN-135, AN-144, AN-145, AN-153, AN-171, AN-177, AN-220, AN-232, AN-251, AN-252, AN-264, AN-265, AN-267, AN-275, AN-303, AN-307, AN-337, AN-341, AN-346, AN-347, AN-350, AN-356, AN-358, AN-377, AN-380, AN-425, AN-528, AN-697, AN-698, AN-701, AN-705, AN-752
- Registry causes: none
- Reproduction: not established
- Users see: "not every robot behaves or scores exactly the same"
- Lesson: A robot's own bug that fires on only one engine still points to an input the engines deliver differently, so naming the robot as owner does not end the diagnosis.

### `tank-royale-round-wins-exceed-rounds` — Tank Royale lets every robot that dies in the last turn of a round win it

- Status: open
- Analyses: AN-008
- Registry causes: none
- Reproduction: not established
- Users see: "can tell both that they won the round"
- Lesson: Counting a per-round event over a battle exposes engine faults that a single round hides.

### `late-orders-change-places` — Tank Royale can handle a late robot's next orders before the late ones

- Status: open
- Analyses: AN-753
- Registry causes: none
- Reproduction: intermittent (cause: AN-753)
- Users see: "its next orders can overtake the late ones"
- Lesson: A server that handles one client's messages on several threads keeps their order only by luck.

### `tank-royale-duplicate-bullet-outcomes` — Tank Royale 1.4.0 can report more than one outcome for one bullet

- Status: open
- Analyses: AN-019
- Registry causes: `tank-royale-duplicate-bullet-outcomes`
- Reproduction: deterministic
- Users see: not user-facing: fixed in Tank Royale 1.5.0, older than the oldest release the bridge supports, though no bridge test proves it
- Lesson: A team robot that matches bullet outcomes to its own records is the most sensitive detector of duplicate events.

### `tank-royale-scan-before-turn-damage` — Tank Royale 1.4.0 scans before it applies the turn's damage

- Status: open
- Analyses: AN-020, AN-024
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: fixed in Tank Royale 1.5.0, older than the oldest release the bridge supports, though no bridge test proves it
- Lesson: A score gap that disappears with a newer runner of the same version number points at the engine build, so runner artifacts belong in every observation.

### `first-turn-skip-cold-bot-api` — Slow-loading robots skip their first Tank Royale turn

- Status: open
- Analyses: AN-727, AN-728, AN-745
- Registry causes: none
- Reproduction: intermittent (cause: AN-727)
- Users see: "can miss its first turn"
- Lesson: Classic's start-of-round allowance is part of the timing contract robots were tuned against, so a robot that loads heavily depends on it.

### `zero-score-battle-ranks-zero` — Tank Royale ranks every participant zero when all score zero

- Status: open
- Analyses: AN-715
- Registry causes: none
- Reproduction: deterministic
- Users see: "gives every row rank zero"
- Lesson: A result that looks like a bridge failure can come from the engine's ranking, so read the server's algorithm before changing the bridge.

### `classic-late-sender-message-loss-or-repeat` — Classic loses or repeats the team messages of a sender that is late for a turn

- Status: open
- Analyses: AN-726
- Registry causes: none
- Reproduction: intermittent (cause: AN-726)
- Users see: "Classic can lose one of its messages, and versions before 1.14.0 can also deliver one twice"
- Lesson: Classic is the reference, but a probe must check what Classic really does under stress before it calls a difference a bridge fault.

### `external-team-members-not-staged` — Team members packaged in other jars are not imported

- Status: open
- Analyses: AN-713
- Registry causes: `external-team-members-not-staged`
- Reproduction: deterministic
- Users see: "members are packaged in other jars"
- Lesson: A team file can name robots that live outside its own jar, so importing a team is not the same as importing one jar.

### `classic-undead-thread-stop-warning` — Classic warns about a robot thread it cannot stop, and the bridge does not

- Status: open
- Analyses: AN-029, AN-061, AN-128
- Registry causes: `classic-undead-thread-stop-warning`
- Reproduction: deterministic
- Users see: not user-facing: only the engines' console output differs, not the battle
- Lesson: An error count compares consoles, so engine housekeeping messages must be told apart from robot errors.

### `no-deterministic-seed` — Tank Royale offers no deterministic random seed

- Status: open
- Analyses: AN-002
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: it limits how the project compares the engines, not how a robot behaves
- Lesson: Without a shared seed two battles diverge within turns, so parity evidence must compare what is position-independent or average over repeats.

### `tank-royale-team-survival-scoring` — Tank Royale scored team survival differently from Classic

- Status: open
- Analyses: AN-044
- Registry causes: `tank-royale-team-survival-scoring`
- Reproduction: deterministic
- Users see: not user-facing: fixed in Tank Royale 1.4.0, older than the oldest release the bridge supports, though no bridge test proves the score
- Lesson: Scoring differences show only in confirmed score runs, so a server-side scoring fix needs a score check of its own.

### `round-end-after-the-last-turns-events` — A robot is told that the round or the battle has ended after the other events of its last turn, and on Classic before them

- Status: open
- Analyses: AN-731, AN-752
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: only the order of the last turn's events differs, and no robot is known to fail from it
- Lesson: Tank Royale tells of the end of a round in a message of its own after the last turn, so a robot has as a rule handled that turn before the bridge knows that it was the last.

### `round-end-handler-beside-long-work` — A robot that works for more than a second in its last turn is told that the round has ended meanwhile

- Status: open
- Analyses: AN-731
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: a robot must calculate for more than a second without a blocking call in the last turn, and no robot is known to do so
- Lesson: The thread that waits for the robot also receives the next round, so the wait has to have an end.

### `robot-runs-on-after-its-round` — A robot can go through its loop once more when the round has ended, without a new turn, and `run()` then reads an energy of -1

- Status: open
- Analyses: AN-731
- Registry causes: none
- Reproduction: intermittent (cause: AN-731)
- Users see: not user-facing: nothing the robot orders then counts, it ends at its next blocking call, and no robot is known to fail from it
- Lesson: The Bot API ends the robot's wait for a turn when the round ends, but stops the robot only at its next wait, so the code in between runs once without a new turn.

### `round-end-handler-has-no-more-turns` — A robot that has won a round gets more turns on Classic, and none on Tank Royale

- Status: open
- Analyses: AN-751, AN-752
- Registry causes: none
- Reproduction: deterministic
- Users see: "skips the rest of its `onRoundEnded`"
- Lesson: Classic lets the survivors go on for a while after a round, so a handler for its end may take turns there, but a server that ends the round at once has none to give.

### `skipped-turn-events-after-status` — Skipped-turn events arrive after the turn's status and dated by the skipped turn

- Status: open
- Analyses: AN-732
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: only the order and dates of skipped-turn events differ, and no robot is known to fail from it
- Lesson: The differential observer found this the first time the bridge skipped a turn, so a probe has to meet a situation before any comparison can judge it.

### `recovered-team-message-dated-one-turn-early` — A team message the bridge recovers for a stalled robot is dated one turn before Classic dates it

- Status: open
- Analyses: AN-733
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: only the message's time differs, it ages out at the same execution as in Classic, and no robot is known to fail from it
- Lesson: A clock read before the wait for the next tick is a turn behind the one the robot then runs in, so a time taken there needs checking against Classic's.

### `recovered-team-message-dated-by-dispatched-message` — A team message recovered for a stalled robot before a newer event is dated by that event's turn

- Status: open
- Analyses: AN-733, AN-738, AN-741
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: only the message's time differs, it is delivered at once and in the order it was sent, and no robot is known to fail from it
- Lesson: A date chosen to keep recovered messages in order can differ from the date Classic gives them, so the choice needs checking against Classic like any other time.

### `bot-api-team-message-timing` — A team message the Bot API delivers is dated and aged by its arrival rather than by the robot's execution

- Status: open
- Analyses: AN-733
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: it differs only for a robot one or two turns behind, or whose earlier handler makes blocking calls while the message waits, and no robot is known to fail from it
- Lesson: An exception that takes over only the messages the queue drops leaves the queue's own timing in place for every other message.

### `interruptible-message-handler-holds-dropped-message` — An interruptible message handler is not restarted with a dropped team message

- Status: open
- Analyses: AN-733
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: it needs a message handler made interruptible that makes a blocking call while the robot stalls, or while other messages the same teammate sent in that turn wait, and no robot is known to do so
- Lesson: Classic's interruptible handlers restart on the next event of the same priority, so a rule about what may run inside a handler has to say which handlers it covers.

### `stalled-robot-keeps-outdated-events` — After a stall a robot still gets recent events that Classic discards, and one can come before a later recovered team message

- Status: open
- Analyses: AN-741
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: after a stall the robot can get a scan or similar event up to two turns old that Classic would have discarded, possibly before a team message from a later turn, every message still arrives, and no robot is known to fail from it
- Lesson: Classic clears a robot's waiting non-critical events when it was not woken for a turn but keeps its team messages, so what a robot gets after a stall has to be checked for each kind of event.

### `event-behind-recovered-messages-not-pending` — The event waiting behind a recovered team message is not pending, cannot be cleared and does not age

- Status: open
- Analyses: AN-741
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: the message's handler does not see the event in the pending lists and cannot clear it, and if the handler makes a blocking call the event arrives after it, with its own time but possibly many turns old, where Classic would discard it unless it is critical, and no robot is known to fail from it
- Lesson: An event taken out of the queue to be dispatched escapes the queue's lists, clearing and age check while something else is delivered ahead of it.

### `recovered-team-message-aged-one-turn-late` — A recovered team message can outlive Classic's by a turn or more

- Status: open
- Analyses: AN-741
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: after a stall, when an earlier handler makes a blocking call of exactly two turns, or is busy for some turns before it makes one, a recovered message is still pending and delivered where Classic has discarded it, and no robot is known to fail from it
- Lesson: The turn of the robot's latest execution is not the turn the robot has reached, so an age has to be measured with both ends on the same clock.

### `same-turn-team-message-not-aged-by-other-handlers` — A team message sent with others in one turn is made older only by the turns the handlers of those messages send

- Status: open
- Analyses: AN-741
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: when a teammate sent several messages in one turn, the messages behind the first can still be pending and delivered where Classic has discarded them as two turns old. That happens when the handler of another event makes a blocking call while they wait, when the handler of one of them is busy for some turns before its blocking call, or when the robot has made that handler interruptible. Only the turns sent by the handlers of those messages themselves discard them. No robot is known to fail from it
- Lesson: An age can only be counted the way Classic counts it where the bridge runs the same handlers at the same moments, so the bridge counts where it is sure and otherwise keeps the message.

### `status-before-waiting-team-message` — A blocking call in a message handler runs onStatus while an older message still waits

- Status: open
- Analyses: AN-741
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: when a teammate sent several messages in one turn and the first one's handler makes a blocking call, `onStatus`, a custom event or another event of higher priority than messages runs in that call, where Classic waits until the other messages are delivered or discarded, and no robot is known to fail from it
- Lesson: Classic takes the oldest event first whatever its kind, so a message kept outside the queue no longer holds back the events behind it.

### `recovered-team-message-tick-race` — A team message can be dated late when the robot executes while its tick is being recorded

- Status: open
- Analyses: AN-733
- Registry causes: none
- Reproduction: intermittent (cause: AN-733)
- Users see: not user-facing: it needs a robot to execute in a narrow window and then stall again, and no robot is known to fail from it
- Lesson: The Bot API stores a tick before telling the bridge about it, so anything the bridge records on that tick can be a moment behind the robot.

### `self-sent-team-message-timing` — A message a robot sends itself is dated, aged, listed and nested differently from Classic

- Status: open
- Analyses: AN-733
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: it differs only for its time, its age, while it is pending, or when sent from inside a message handler, and no robot is known to fail from it
- Lesson: A message the bridge delivers itself needs every property the queue would have given it, not only its arrival.

### `round-thread-starts-after-second-turn` — A round begins at time 1 when the robot's round thread starts after Tank Royale's second turn

- Status: open
- Analyses: AN-734, AN-727
- Registry causes: none
- Reproduction: intermittent (cause: AN-734)
- Users see: not user-facing: it is the missed first turn the guide already describes for slow-loading robots, here caused by a delay at the start of a later round, and no robot is known to fail from it
- Lesson: A robot that misses its first turn still starts on time, so a late start needs a cause of its own rather than the missed turn's.

### `disabled-robot-keeps-energy` — A robot disabled for a security violation keeps its energy

- Status: open
- Analyses: AN-735
- Registry causes: none
- Reproduction: deterministic
- Users see: "keeps its energy"
- Lesson: Tank Royale gives a bot no way to change its own energy, so a punishment Classic applies through energy can only be approximated by stopping the robot.

### `inactivity-counts-hits-only` — Robots that fire without hitting anything are drained as inactive

- Status: open
- Analyses: AN-743, AN-754
- Registry causes: none
- Reproduction: deterministic
- Users see: "no bullet has hit a robot for 450 turns"
- Lesson: Two engines can share the number of a limit and count different things towards it.

### `inactivity-takes-ten-times-more` — Tank Royale takes 1 energy per turn from inactive robots, where Classic takes 0.1

- Status: open
- Analyses: AN-745
- Registry causes: none
- Reproduction: deterministic
- Users see: "Tank Royale takes 1 energy from every robot each turn"
- Lesson: A new release can remove many differences and still add one, so its own changes have to be read as well as its corrections.

### `body-and-ram-rules-before-1-8-0` — Robots brake, turn and ram by other rules than Classic's on Tank Royale 1.7.0 and older

- Status: open
- Analyses: AN-745
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: fixed in Tank Royale 1.8.0, the oldest release the bridge supports, though no bridge test proves the ramming
- Lesson: Rules that only show when robots collide or change direction need a probe of their own.

### `last-shot-below-smallest-bullet` — A robot with less than 0.1 energy cannot fire its last shot, which Classic before 1.14.0 lets it do

- Status: open
- Analyses: AN-743
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: the shot Classic before 1.14.0 fires does almost no damage, and no robot is known to depend on it
- Lesson: The order in which two limits are applied decides what happens when they conflict.

### `gun-and-radar-stop-without-energy` — A robot without energy stops at once and cannot turn its gun or radar, and forgets the turns it had ordered

- Status: open
- Analyses: AN-743
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: it matters only to a robot that fires its last energy and gets some back when that bullet or an earlier one hits. If it ordered its radar to turn forever only once, it stays blind until it orders a turn again. Where Classic lets the robot roll to a stop over a few turns, it stops at once. No robot is known to fail from it
- Lesson: What an engine stops for a robot without energy has to be checked for each part of the robot.

### `tank-royale-scores-hits-on-teammates` — Tank Royale 1.7.0 and older give a team points for hitting its own members

- Status: open
- Analyses: AN-745
- Registry causes: none
- Reproduction: deterministic
- Users see: not user-facing: fixed in Tank Royale 1.8.0, the oldest release the bridge supports, though no bridge test proves the score
- Lesson: A fixture that does something no sensible robot does, such as shooting its own leader, reaches rules that ordinary battles hide.

### `bullets-on-one-line-collide` — Two bullets on exactly the same line collide on Tank Royale and pass through each other on Classic before 1.14.0

- Status: open
- Analyses: AN-746, AN-754, AN-755
- Registry causes: none
- Reproduction: deterministic
- Users see: "meet on exactly the same line"
- Lesson: A robot measured against a copy of itself meets situations that are rare against others, so a large gap there says little about its other battles.

### `large-queued-turns-done-one-turn-early` — What is left of some large queued turns, such as `setTurnGunRight(360)`, is 0 one turn earlier than on Classic

- Status: open
- Analyses: AN-755
- Registry causes: none
- Reproduction: deterministic
- Users see: "not every robot behaves or scores exactly the same"
- Lesson: A remainder too small to see still decides what a robot does when it compares with 0.

### `radar-hits-a-circle` — The radar of Tank Royale misses a robot's corners, which Classic's radar hits

- Status: open
- Analyses: AN-756, AN-757
- Registry causes: none
- Reproduction: deterministic
- Users see: "not every robot behaves or scores exactly the same"
- Lesson: A robot is a square on Classic and a circle on Tank Royale, and a radar that stops beside an enemy finds the corners.

### `wall-damage-for-simple-robots` — Tank Royale takes energy at walls from every robot, where Classic spares those that are not advanced

- Status: open
- Analyses: AN-754
- Registry causes: none
- Reproduction: deterministic
- Users see: "Tank Royale takes energy from every robot that hits a wall"
- Lesson: A rule that depends on the class a robot extends disappears on an engine that has one kind of bot.

### `opponent-identity-hidden` — Tank Royale hides opponents' real names

- Status: deliberate
- Analyses: AN-045, AN-708, AN-756
- Registry causes: `tank-royale-opponent-name-privacy`, `tank-royale-opponent-names-not-exposed`, `classic-shaped-anonymous-opponent-alias`
- Reproduction: deterministic
- Decision: PDR-006, IDR-009
- Users see: "an opponent's real name"
- Lesson: A robot that keys its strategy on an opponent's identity depends on information Tank Royale deliberately withholds, so the bridge can only give it Classic-shaped aliases.

### `classic-1-12-0-refuses-rumble-robots` — Robots that LiteRumble's Classic runs and Classic 1.12.0 refuses do not run

- Status: deliberate
- Analyses: AN-736
- Registry causes: none
- Reproduction: deterministic
- Decision: IDR-012
- Users see: "the LiteRumble client still runs"
- Lesson: The rumble's client and the reference version can disagree about which robots may run, so following the reference is a choice about which of them the bridge matches.

### `tank-royale-team-message-lost-on-late-turn` — Tank Royale 1.5.0 and older drop the team messages of a sender that is late for a turn

- Status: closed
- Analyses: AN-723, AN-724
- Registry causes: none
- Closed by: CH-052, which requires a Tank Royale release with the fix, `StalledReceiverTeamMessageConformanceTest.testTEAM002_IntegrationPositive_StalledReceiverGetsEveryMessage`
- Lesson: A fix released upstream still leaves the difference open for every older release the bridge supports, and its test shows the fix only when a busy machine makes a sender late, which it has done.

### `gun-ready-one-turn-late` — After a shot the gun is ready one turn later than on Classic

- Status: closed
- Analyses: AN-743, AN-745
- Registry causes: none
- Closed by: CH-052, which requires Tank Royale 1.8.0, `GunCoolingConformanceTest.testROUTE019_IntegrationPositive_TheGunIsReadyAfterClassicsTurns`
- Lesson: Two engines can agree on every rate and still differ in which turn a rate first applies, so a rule has to be measured in turns.

### `no-team-leader-before-1-8-0` — A team has no leader on Tank Royale 1.7.0 and older

- Status: closed
- Analyses: AN-745
- Registry causes: none
- Closed by: CH-052, which requires Tank Royale 1.8.0, `TeamLeaderConformanceTest.testTEAM009_IntegrationPositive_TheLeaderHasClassicsRules`
- Lesson: A rule that only the server can apply has to be corrected there, and the bridge then has to require that server.

### `bot-api-answers-a-turn-twice` — A robot that makes blocking calls in a handler now and then missed a turn, because the Bot API answered the turn before twice

- Status: closed
- Analyses: AN-744, AN-745
- Registry causes: none
- Closed by: Tank Royale `a01971581`, `LateStatusConformanceTest.testEVT020_IntegrationPositive_EveryTurnGivesAStatus`
- Lesson: A missing event can come from the turn itself being cut short, so the answers sent in each turn have to be counted beside the events received.

### `interruptible-handler-not-interrupted` — A newer event did not interrupt an interruptible handler

- Status: closed
- Analyses: AN-742, AN-745
- Registry causes: none
- Closed by: Tank Royale `ac1aa2f79`, `InterruptedScanConformanceTest.testEVT021_IntegrationPositive_ANewerScanInterruptsTheHandler`, `InterruptedScanConformanceTest.testEVT021_IntegrationNegative_AnOrdinaryHandlerIsNotInterrupted`
- Lesson: A test that only checks that an event arrives cannot tell an interrupted handler from one that ran to its end.

### `radar-follows-independent-gun` — Tank Royale 1.8.0 stopped turning a radar that follows an independent gun against the body

- Status: closed
- Analyses: AN-745
- Registry causes: none
- Closed by: CH-052, `RadarBodyTurnTest.testROUTE018_UnitPositive_BodyTurnIsTakenFromTheRadar`, `RadarBodyTurnTest.testROUTE018_UnitNegative_OtherFlagsLeaveTheRadarAlone`
- Lesson: When Tank Royale corrects a fault it had copied from Classic, the bridge has to reproduce the fault itself.

### `late-status-dropped-and-clock-standing-still` — A status behind an older event never reached the robot, and its clock stood still

- Status: closed
- Analyses: AN-744
- Registry causes: none
- Closed by: CH-051, `LateStatusTest.testEVT019_UnitPositive_DeliversALateStatusWithItsOwnState`, `LateStatusTest.testEVT019_UnitPositive_TimeAndOthersDoNotWaitForTheStatus`, `LateStatusTest.testEVT019_UnitPositive_ATeamRobotCountsADeathBeforeItIsDispatched`
- Lesson: An event from an earlier turn can be late rather than skipped, so the bridge has to know which turns the robot executed into instead of comparing turn numbers.

### `stalled-receiver-team-messages-out-of-order` — A team robot that stalls got the newest team messages before the older ones the bridge recovers

- Status: closed
- Analyses: AN-738, AN-725
- Registry causes: none
- Closed by: CH-047, `HeldTeamMessagesTest.testTEAM005_UnitPositive_RecoveredMessagesComeBeforeTheNewestOnesTheBotApiDispatches`
- Lesson: A message the bridge recovers must come before every message the Bot API's queue still holds, not only before the next one the queue dispatches.

### `recovered-team-message-overtakes-dispatched-one` — A recovered team message newer than the one the Bot API dispatched could come before it

- Status: closed
- Analyses: AN-739
- Registry causes: none
- Closed by: `1df890e`, `HeldTeamMessagesTest.testTEAM005_UnitNegative_ARecoveredMessageNewerThanTheDispatchedOneWaitsForIt`
- Lesson: A rule that orders recovered messages against the dispatched one has to compare them with the dispatched message's turn, because the robot's own turn can already be past it.

### `newer-event-before-recovered-team-messages` — A newer event that is not a team message could reach a stalled robot before its recovered team messages

- Status: closed
- Analyses: AN-741
- Registry causes: none
- Closed by: CH-048, `HeldTeamMessagesTest.testTEAM006_UnitPositive_RecoveredMessagesComeBeforeANewerEventOfAnotherType`
- Lesson: Recovering messages ahead of one kind of event leaves every other kind of event to be checked against Classic's order too.

### `recovered-team-message-pending-in-own-handler` — A recovered team message was listed as pending inside its own handler

- Status: closed
- Analyses: AN-741
- Registry causes: none
- Closed by: CH-048, `HeldTeamMessagesTest.testTEAM007_UnitPositive_TheOtherRecoveredMessagesArePendingInTheHandler`
- Lesson: An event being handled is no longer pending in Classic, so a message the bridge delivers itself has to leave the pending lists before its handler runs.

### `recovered-team-message-aged-before-it-could-be-delivered` — A team message that arrived while a slow handler ran could be lost when the robot then stalled

- Status: closed
- Analyses: AN-741
- Registry causes: none
- Closed by: `85a1fa5`, `TeamMessagesOfOneTurnTest.testTEAM002_UnitPositive_AMessageLoadedInAHandlerSurvivesAStallOutsideTheHandlers`
- Lesson: A message's age must not include turns in which the bridge had no way to deliver it.

### `recovered-team-message-siblings-not-pending` — A recovered team message's handler did not see the other recovered messages as pending

- Status: closed
- Analyses: AN-741
- Registry causes: none
- Closed by: CH-048, `HeldTeamMessagesTest.testTEAM007_UnitPositive_TheOtherRecoveredMessagesArePendingInTheHandler`
- Lesson: Delivering a message early also has to change what the robot sees as queued, or the delivery and the event lists disagree.

### `same-turn-team-messages-not-pending` — Team messages a teammate sent in one turn were not pending in each other's handlers, and some could be lost

- Status: closed
- Analyses: AN-741, AN-742
- Registry causes: none
- Closed by: CH-049, `TeamMessagesOfOneTurnTest.testTEAM008_UnitPositive_TheOthersArePendingInTheFirstHandler`
- Lesson: Packing several messages into one event also packs their place in the queue, so listing, clearing, ageing and interruption have to be checked for each message.

### `robot-threads-not-limited` — The bridge did not limit a robot's threads as Classic does

- Status: closed
- Analyses: AN-735, AN-736, AN-737
- Registry causes: none
- Closed by: CH-045, `RobotThreadLimitTest.testSBX005_UnitPositive_SixThreadsStopTheRobotAndAreInterrupted`, `SandboxConformanceTest.testSBX006_IntegrationPositive_TheThreadLimitAttackIsStoppedOnBothEngines`
- Lesson: Classic's sandbox counts a robot's threads every turn besides checking its classes, so porting the class checks alone leaves that part of the sandbox open.

### `raw-java-file-access-not-sandboxed` — Raw Java file, reflection and socket access was not sandboxed

- Status: closed
- Analyses: AN-729, AN-735, AN-736
- Registry causes: none
- Closed by: CH-044, `SandboxConformanceTest.testFIO004_IntegrationPositive_RawFileAccessIsStoppedOnBothEngines`
- Lesson: Classic added bytecode verification, rewriting and a thread count that work without a SecurityManager when JDKs dropped it, so a limit blamed on a removed mechanism needs checking against how the reference enforces it today.

### `gun-radar-turn-remaining-swapped` — Gun and radar turn-remaining were swapped in the robot status

- Status: closed
- Analyses: AN-005
- Registry causes: none
- Closed by: CH-001, `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_ConvertsRemainingTurnAmountsToRadians`
- Lesson: Give each argument of a wide positional constructor a distinct test value, or a swap passes unnoticed.

### `turn-remaining-sign-mismatch` — Remaining turns had opposite signs on the status and peer paths

- Status: closed
- Analyses: AN-007
- Registry causes: none
- Closed by: CH-002, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_RemainingTurnsAgreeInSignNotJustMagnitude`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_ARightTurnIsPositiveOnBothPaths`
- Lesson: Two paths to the same value must be tested against each other, because each can look right on its own.

### `tank-royale-death-events-not-sent` — The Tank Royale server sent no death events

- Status: closed
- Analyses: AN-006, AN-009
- Registry causes: none
- Closed by: Tank Royale `824028f`, `RoundOutcomeEventsConformanceTest.testEVT004_IntegrationPositive_OwnDeathReachesTheDeathHandler`, `RobotDeathEventsConformanceTest.testEVT014_IntegrationPositive_SurvivorReceivesAnotherRobotsDeath`
- Lesson: A handler that never fires is only noticed by a probe that expects it to, so every event type needs a positive probe on both engines.

### `bot-api-call-without-current-tick` — Legacy callbacks reached the Bot API after its tick had ended

- Status: closed
- Analyses: AN-011, AN-012
- Registry causes: none
- Closed by: CH-012, `EventListRoutingTest.testROUTE008_UnitPositive_ContainsOnlyLateCallbackTickErrors`
- Lesson: A legacy robot keeps running between Tank Royale ticks, so every Bot API call from robot code must tolerate a tick that has already ended.

### `bridge-clock-advances-before-status` — getTime() advanced before the robot received the turn's status

- Status: closed
- Analyses: AN-018
- Registry causes: none
- Closed by: `3f6340c`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_TimeStaysAtDeliveredTickUntilNextStatus`
- Lesson: A value read live from the network can run ahead of the turn the robot is processing, so the bridge must show the delivered turn.

### `scan-target-name-identity` — Scanned names were not the same object across scans

- Status: closed
- Analyses: AN-020
- Registry causes: `scan-target-name-identity`
- Closed by: CH-017, `ScannedRobotEventMapperTest.testAPI007_UnitNegative_PreservesVisibleClassicTargetName`
- Lesson: Robots compare names with ==, so parity includes object identity, not only equal text.

### `tank-royale-team-message-limit` — Tank Royale's per-turn team-message limit stopped chatty teams

- Status: closed
- Analyses: AN-027, AN-028
- Registry causes: `tank-royale-team-message-limit`
- Closed by: `68ed6be`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_BatchesMultipleMessagesInOrder`
- Lesson: Classic sets no message limit, so the bridge has to batch messages to fit Tank Royale's limits without changing what robots receive.

### `bridge-team-message-batch-exceeds-128-logical-payload-limit` — A team-message batch exceeded the per-turn message count

- Status: closed
- Analyses: AN-039
- Registry causes: `bridge-team-message-batch-exceeds-128-logical-payload-limit`
- Closed by: `7e3a40a`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_RetainsOverflowInOrderForTheNextTurn`
- Lesson: An unbounded batch only moves the limit, so overflow must be carried to the next turn in order.

### `classic-team-self-message-not-looped-back` — A message a robot sent to itself was not delivered

- Status: closed
- Analyses: AN-047
- Registry causes: `classic-team-self-message-not-looped-back`
- Closed by: `19a8ecc`, `HeldTeamMessagesTest.peerDeliversANullMessageARobotSendsItself`
- Lesson: Tank Royale only routes to teammates, so Classic cases outside that model, such as a robot messaging itself, need local handling.

### `robot-file-stream-limit` — The five-stream file limit and stream lifetime differed from Classic

- Status: closed
- Analyses: AN-015, AN-182, AN-184, AN-185, AN-186, AN-187, AN-188, AN-189, AN-191, AN-192, AN-194, AN-195, AN-196, AN-197, AN-198, AN-199, AN-200, AN-201, AN-202, AN-203, AN-204, AN-206, AN-207, AN-208, AN-209, AN-210, AN-211, AN-212, AN-213, AN-214, AN-216, AN-217, AN-218, AN-219, AN-221, AN-222, AN-223, AN-224, AN-225, AN-226, AN-227, AN-228, AN-229, AN-231, AN-233, AN-234, AN-235, AN-236, AN-237, AN-238, AN-239, AN-240, AN-241, AN-242, AN-243, AN-244, AN-245, AN-246, AN-247, AN-248, AN-249, AN-250, AN-308
- Registry causes: `robot-file-stream-limit`, `legacy-worker-stream-leak`, `round-end-stream-close-race`
- Closed by: CH-016, `2bd47f1`, `RobotDataStreamLifecycleTest.testFIO005_UnitPositive_UnclosedStreamKeepsItsSlot`, `FileStreamLimitConformanceTest.testFIO005_IntegrationPositive_SixthStreamIsRefused`
- Lesson: Cleanup that Classic does not do is itself a deviation, so a fix for a leak must match when Classic releases the resource.

### `file-overwrite-quota-accounting` — Replacing a data file counted its bytes twice against the quota

- Status: closed
- Analyses: AN-015
- Registry causes: `file-overwrite-quota-accounting`
- Closed by: CH-017, `FileQuotaConformanceTest.testFIO003_IntegrationPositive_ReplacedBytesDoNotAccumulateQuota`
- Lesson: A quota must account for bytes a write replaces, not only bytes it adds.

### `initial-status-before-run` — A robot could see status before its first turn, or none on a late first turn

- Status: closed
- Analyses: AN-190, AN-193, AN-316, AN-319, AN-711, AN-712, AN-721
- Registry causes: `initial-status-before-run`
- Closed by: CH-017, `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun`, `EventListRoutingTest.testEVT005_UnitPositive_DeliversStartStatusAfterALateFirstTurn`
- Lesson: Start-of-round timing differs most under load, so intermittent first-turn failures need a cause rather than a load explanation.

### `classic-getdatafile-initializes-missing-file` — getDataFile() did not create a missing file as Classic does

- Status: closed
- Analyses: AN-298, AN-704, AN-709
- Registry causes: `classic-getdatafile-initializes-missing-file`
- Closed by: `78993df`, `RobotDataResolveTest.testFIO001_UnitPositive_CreatesMissingDataFile`
- Lesson: A robot reading a file it never wrote relies on Classic creating it empty, so a missing-file path is part of the file API contract.

### `classic-no-team-null-mapping` — getTeammates() returned an empty array where Classic returns null

- Status: closed
- Analyses: AN-706
- Registry causes: `classic-no-team-null-mapping`
- Closed by: `b760fde`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_ReportsEmptyTeammateSetAsNull`
- Lesson: Null and empty are different answers to a legacy robot, so the bridge must return exactly what Classic returns.

### `classic-time-zero-based-start` — Time started at one instead of zero

- Status: closed
- Analyses: AN-011, AN-710
- Registry causes: `classic-time-zero-based-start`
- Closed by: `4454e7d`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_MapsFirstTankRoyaleTurnToZeroBasedClassicTime`
- Lesson: Off-by-one differences in time surface as index errors in robots that size arrays by turn, far from the cause.

### `classic-event-time-alignment` — Event times did not match Classic's time

- Status: closed
- Analyses: AN-730
- Registry causes: `classic-event-time-alignment`
- Closed by: CH-023, `EventTimeMappingTest.testAPI008_UnitPositive_MapsScansAndMessagesToClassicTime`, `EventTimeMappingTest.testAPI008_UnitNegative_DoesNotExposeOneBasedTimeOnFirstTurn`
- Lesson: Every value that carries a time must use the same clock as getTime().

### `stopped-robot-ignored-its-orders` — A robot that had stopped stood still until it resumed

- Status: closed
- Analyses: AN-746
- Registry causes: none
- Closed by: CH-053, `StopResumeTest.testROUTE021_UnitNegative_AStoppedRobotCanMove`, `StopConformanceTest.testROUTE022_IntegrationPositive_AStoppedRobotMovesAndResumes`
- Lesson: Two methods with the same name can follow different rules, so passing a call on needs a test of its effect and not only of its arrival.

### `classic-stop-overwrite-explicitly-rejected-by-bridge` — stop(true) was rejected instead of overwriting a stored stop

- Status: closed
- Analyses: AN-730
- Registry causes: `classic-stop-overwrite-explicitly-rejected-by-bridge`
- Closed by: CH-020, `StopResumeTest.testROUTE021_UnitPositive_ASecondStopSavesOnlyWhenItOverwrites`
- Lesson: An unsupported-call guard turns a Classic feature into an error, so every guard needs a reason Classic shares.

### `packaged-data-resources` — Data files packaged in a robot jar were not available

- Status: closed
- Analyses: AN-730
- Registry causes: `packaged-data-resources`
- Closed by: CH-017, `BotRootImporterTest.testPKG003_IntegrationPositive_StagesDeduplicatedInputsAndPreservesTeamDataOnUpgrade`, `RobotDataResolveTest.testFIO001_UnitPositive_CopiesBundledDataFile`
- Lesson: A robot jar is also a data package, so staging must carry its resources as Classic does.

### `blocking-movement-team-messages` — A team leader moving with blocking calls held back its team messages

- Status: closed
- Analyses: AN-714, AN-716
- Registry causes: none
- Closed by: `ccf0c13`, `BlockingTeamMessageConformanceTest.testTEAM002_IntegrationPositive_DeliversAtTheNextTurnDuringBlockingCalls`
- Lesson: Blocking calls span many Tank Royale turns, so anything flushed per turn must be flushed inside them too.

### `wrapper-team-description-as-name` — A team's multi-line description became its identity

- Status: closed
- Analyses: AN-714
- Registry causes: none
- Closed by: CH-025, `BotRootImporterTest.testPKG004_IntegrationPositive_SeparatesTeamIdentityFromItsMultilineDescription`
- Lesson: Fields that look alike in Classic metadata can mean different things, so each must be mapped by its role.

### `team-messages-lost-while-far-behind` — A team robot three or more turns behind lost the messages sent meanwhile

- Status: closed
- Analyses: AN-724, AN-725
- Registry causes: none
- Closed by: CH-035, `StalledReceiverTeamMessageConformanceTest.testTEAM002_IntegrationPositive_StalledReceiverGetsEveryMessage`
- Lesson: The Bot API ages out events a stalled robot never saw, so the bridge must keep what Classic keeps until the robot runs again.

### `team-message-nonserializable-payload` — A non-serializable team message

- Status: closed
- Analyses: AN-183, AN-309
- Registry causes: `team-message-nonserializable-payload`
- Closed by: `d64c2fb`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_PreservesLegacySerializationFailure`
- Lesson: An error both engines raise is parity, so the error count must compare signatures rather than treat every error as a fault.

### `classic-api-members-missing` — Robot-facing Classic API members were missing from the runtime

- Status: closed
- Analyses: AN-718
- Registry causes: none
- Closed by: `aee9b43`, `ClassicApiCoverageTest.testAPI009_UnitPositive_RuntimeOffersEveryRobotFacingMemberOfThePinnedClassicApi`
- Lesson: Comparing the runtime with Classic's published API jar finds missing members that no robot in the collection happened to call.

### `windows-short-name-bot-root-refused` — A bot root written with a Windows short name was refused

- Status: closed
- Analyses: AN-722
- Registry causes: none
- Closed by: `e0fb54e`, `BotRootImporterTest.testPKG003_IntegrationPositive_AcceptsAWindowsShortNameForTheBotRoot`
- Lesson: A path check that compares names as written treats one directory under two spellings as a redirection, so it must compare resolved paths.

### `hit-by-bullet-and-hit-robot-priorities-swapped` — Hit-by-bullet and hit-robot events had each other's default priority

- Status: closed
- Analyses: AN-731
- Registry causes: none
- Closed by: CH-041, `EventPriorityDefaultsTest.testEVT016_UnitPositive_SetsClassicDefaultPriorityForEveryMappedEvent`, `EventPriorityDefaultsTest.testEVT016_UnitNegative_HitByBulletRanksBelowWallAndRobotCollisions`
- Lesson: A table of constants copied by hand needs a test against its source, because a swap of two rows looks as plausible as the original.

### `custom-condition-fires-twice` — A custom condition fired a second time, a turn late

- Status: closed
- Analyses: AN-731
- Registry causes: none
- Closed by: CH-041, `CustomConditionTimingTest.testEVT017_UnitPositive_TestsTheConditionOncePerTurnAtThatTurnsTime`, `CustomConditionTimingTest.testEVT017_UnitNegative_DoesNotFireATurnLateBeforeTheNextStatus`
- Lesson: Robot code the Bot API calls on its own schedule sees the bridge's clock, so the two must agree on which turn it is.

### `custom-events-share-one-priority` — Every custom event had the same priority

- Status: closed
- Analyses: AN-750
- Registry causes: none
- Closed by: CH-055, `OwnEventsTest.testEVT022_UnitPositive_EventsComeByPriority`, `OwnEventsTest.testEVT022_UnitPositive_AHigherEventComesInsideALowerCustomEvent`, `EventOrderConformanceTest.testEVT023_IntegrationNegative_TheLowestPriorityDoesNotKeepScansAway`
- Lesson: When the Bot API holds a setting for each class of events and Classic holds it for each event, the values a robot chose are lost without any error.

### `event-priority-names-and-limits` — setEventPriority refused names and accepted priorities that Classic does not

- Status: closed
- Analyses: AN-750
- Registry causes: none
- Closed by: CH-055, `EventPriorityRulesTest.testEVT024_UnitPositive_TakesTheNameWithOrWithoutThePackage`, `EventPriorityRulesTest.testEVT024_UnitNegative_AnUnknownEventClassIsReported`, `EventPriorityRulesTest.testEVT024_UnitNegative_AReceivedEventKeepsItsPriority`
- Lesson: A method that takes a name as text has to accept every form Classic accepts, and fail the way Classic fails.

### `spent-robots-not-told-of-death` — Robots that had all run out of energy were not told that they died

- Status: closed
- Analyses: AN-751
- Registry causes: none
- Closed by: CH-056, `SpentRobotTest.testEVT025_UnitPositive_ASpentRobotDiesWhenTheRoundEnds`, `SpentRobotTest.testEVT025_UnitNegative_NobodyWinsWhenEveryRobotIsSpent`, `SpentRobotConformanceTest.testEVT026_IntegrationPositive_EveryRobotDiesWhenAllAreSpent`
- Lesson: When the server takes a shortcut that ends a round early, the bridge has to give the events Classic would have given on the way.

### `blocking-call-at-round-end-cuts-off-robot` — A blocking call in onRoundEnded stopped the robot for the rest of the battle

- Status: closed
- Analyses: AN-751
- Registry causes: none
- Closed by: CH-056, `RoundEndTurnConformanceTest.testEVT027_IntegrationPositive_ABlockingCallInOnRoundEndedDoesNotEndTheBattle`
- Lesson: An error the Bot API uses to end a robot's call must not reach the Bot API's own connection thread, so a handler the bridge runs there between rounds has to stop it.

### `blocking-move-waits-for-standstill` — A blocking move from standstill took one turn more than on Classic

- Status: closed
- Analyses: AN-754, AN-755
- Registry causes: none
- Closed by: CH-060, `TurnTimingConformanceTest.testROUTE026_IntegrationPositive_BlockingCallsTakeAsManyTurns`, `BasicPeerRoutingTest.testROUTE001_UnitPositive_BlockingMoveEndsWhenTheDistanceIsCovered`
- Lesson: A blocking call ends by Classic's own condition, and waiting for a tidier one costs every robot a turn per call.

### `scan-in-scan-handler-takes-no-turn` — `scan()` in a scan handler could start the next handler without taking a turn

- Status: closed
- Analyses: AN-754, AN-755
- Registry causes: none
- Closed by: CH-060, `TurnTimingConformanceTest.testEVT038_IntegrationPositive_AHandlerGetsItsTurn`
- Lesson: A call that Classic spends a turn on has to send that turn before anything can interrupt it.

### `two-turn-old-events-delivered` — A robot got events that were two turns old, which Classic drops

- Status: closed
- Analyses: AN-754, AN-755
- Registry causes: none
- Closed by: CH-060, `HandlerTurnTest.testEVT036_UnitPositive_AnOldEventIsDropped`, `TurnTimingConformanceTest.testEVT038_IntegrationNegative_NoScanIsTwoTurnsOld`
- Lesson: Two queues with the same age limit can still differ by one turn in how they compare with it.

### `large-turns-one-turn-short` — Some large blocking turns, such as `turnGunRight(360)`, took one turn less than on Classic

- Status: closed
- Analyses: AN-754, AN-755
- Registry causes: none
- Closed by: CH-060, `BasicPeerRoutingTest.testROUTE027_UnitPositive_TheRestOfClassicsRoundingTakesATurn`, `TurnTimingConformanceTest.testROUTE026_IntegrationPositive_BlockingCallsTakeAsManyTurns`
- Lesson: Classic counts the rest of a turn in radians, and its rounding error is something robots can measure.

### `first-shot-a-turn-early` — The first shot of a round could come one turn earlier than on Classic

- Status: closed
- Analyses: AN-756
- Registry causes: none
- Closed by: CH-061, `FirstShotConformanceTest.testROUTE028_IntegrationPositive_TheFirstShotComesWhenTheGunHasCooled`, `FirstShotTest.testROUTE029_UnitPositive_TheHeatIsClassics`
- Lesson: A test of the turns from one shot to the next says nothing about the first one.

### `late-scan-seen-from-new-place` — A scan that was handled late was seen from where the robot had come to

- Status: closed
- Analyses: AN-757
- Registry causes: none
- Closed by: CH-062, `LateScanConformanceTest.testEVT040_IntegrationNegative_ALateScanIsNotSeenFromTheNewPlace`, `SeenFromTest.testEVT039_UnitNegative_LaterMovesDoNotChangeALateEvent`
- Lesson: A value relative to the robot belongs to one turn, and a robot that fires in a handler reads it in another.

### `bullet-bearing-from-bullet-place` — The bearing of a bullet that hit the robot was the direction to the place where the bullet was

- Status: closed
- Analyses: AN-754
- Registry causes: none
- Closed by: CH-059, `HitInformationTest.testEVT033_UnitPositive_ABulletsBearingIsWhereItCameFrom`, `HitInformationConformanceTest.testEVT034_IntegrationPositive_BearingsFollowClassicsRule`
- Lesson: A value that is right for a robot standing still and hit in the middle needs a test where neither holds.

### `wall-bearing-mixed-units` — The bearing of a wall had no meaning at the top and bottom walls

- Status: closed
- Analyses: AN-754
- Registry causes: none
- Closed by: CH-059, `HitInformationTest.testEVT033_UnitPositive_AWallsBearingPointsAtThatWall`, `HitInformationConformanceTest.testEVT034_IntegrationPositive_BearingsFollowClassicsRule`
- Lesson: Two methods with almost the same name, one in degrees and one in radians, need a test for every branch that picks between them.

### `own-hit-held-until-next-shot` — A hit by a bullet from `fireBullet()` was told only when the robot fired or called `execute()` again

- Status: closed
- Analyses: AN-754
- Registry causes: none
- Closed by: CH-059, `HitInformationTest.testEVT035_UnitPositive_AHitAfterFireReturnedIsToldAtOnce`, `HitInformationConformanceTest.testEVT034_IntegrationNegative_NoOwnHitWaitsForALaterShot`
- Lesson: Something held back for one call has to be released by every call that can come after it.

### `round-end-handlers-on-network-thread` — Round-ended and battle-ended ran while the robot's other code still ran

- Status: closed
- Analyses: AN-731, AN-752
- Registry causes: none
- Closed by: CH-058, `RoundEndThreadTest.testEVT031_UnitPositive_TheRobotHasStoppedWhenTheRoundEnds`, `RoundEndOverlapConformanceTest.testEVT032_IntegrationNegative_OnRoundEndedDoesNotRunBesideTheRobotsOtherCode`
- Lesson: A handler the Bot API calls outside its event queue runs on another thread than the robot, so the bridge has to stop the robot's thread before it.

### `win-or-death-before-final-status` — A death arrived before the other events of the robot's last turn

- Status: closed
- Analyses: AN-731, AN-744, AN-752
- Registry causes: none
- Closed by: CH-057, `LastTurnTest.testEVT028_UnitPositive_TheDeathComesLast`, `LastTurnConformanceTest.testEVT029_IntegrationPositive_TheDeathComesAfterTheHit`
- Lesson: The Bot API dispatches critical events ahead of everything else in the turn, so their order has to be checked against Classic, not only their arrival.

### `events-after-interrupted-win` — A robot that dances in onWin got the other events of its last turn after it

- Status: closed
- Analyses: AN-752
- Registry causes: none
- Closed by: CH-057, `LastTurnTest.testEVT030_UnitPositive_NothingFollowsAnInterruptedVictoryDance`
- Lesson: When a call that Classic lets go on ends early, the events that Classic would have dropped meanwhile must not follow it.

### `negative-energy-at-death` — A destroyed robot read a negative energy

- Status: closed
- Analyses: AN-731
- Registry causes: none
- Closed by: CH-041, `EnergyFloorTest.testPHY010_UnitPositive_NegativeEnergyReadsAsZeroOnBothPaths`
- Lesson: A value Tank Royale lets go out of Classic's range has to be clamped where the robot reads it.

### `team-member-properties-classname-collision` — A duplicate properties class name stopped a team from being staged

- Status: closed
- Analyses: AN-048
- Registry causes: `team-member-properties-classname-collision`
- Closed by: `b1c6ef3`, `BotRootImporterTest.testPKG004_IntegrationPositive_ImportsTeamWhoseMemberMetadataNamesAnotherMember`
- Lesson: Robot jars from the rumble break naming assumptions, so the importer has to resolve classes from what the jar actually holds.

### `nested-team-jar-discovery` — Team members in jars nested inside a team jar were not found

- Status: closed
- Analyses: AN-020
- Registry causes: `nested-team-jar-discovery`
- Closed by: CH-017, `BotRootImporterTest.testPKG004_IntegrationPositive_ImportsTeamWhoseMemberIsInANestedJar`
- Lesson: A negative test that rejects ambiguous input does not prove that the normal input works.

### `projectile-event-time-missing` — Bullet events carried no time

- Status: closed
- Analyses: AN-019
- Registry causes: none
- Closed by: `a921661`, `ProjectileEventTimeTest.testAPI011_UnitPositive_ProjectileEventsCarryTheirTurnsClassicTime`, `ProjectileEventTimeTest.testAPI011_UnitNegative_FirstTurnProjectileEventIsTimeZero`
- Lesson: Event mappers that build an event field by field can miss one, so a test should compare every field with Classic.

### `bridge-bullet-identity-and-blocking-fire` — Bullet identity and blocking fire differed from Classic

- Status: closed
- Analyses: AN-020
- Registry causes: `bridge-bullet-identity-and-blocking-fire`
- Closed by: `e28f76f`, `673b300`, `FiredBulletTest.testAPI012_UnitPositive_EveryLaterEventCarriesTheFiredBullet`, `FiredBulletTest.testAPI012_UnitPositive_BlockingFireReturnsTheBulletItsEventCarries`
- Lesson: A robot that compares Bullet objects across events needs the same instance every time, which a test that only checks that a fire happened does not prove.

### `robot-not-its-own-teammate` — isTeammate() said no to the robot's own name

- Status: closed
- Analyses: AN-747
- Registry causes: none
- Closed by: `95daa48`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_TreatsTheRobotsOwnNameAsATeammate`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_TreatsTheOwnNameAsATeammateWithoutATeam`
- Lesson: A team method needs a test with the robot itself as the subject, because Classic counts it in some answers and leaves it out of others.

### `shot-counted-a-turn-late` — A shot changed the robot's energy and gun heat only in the next turn

- Status: closed
- Analyses: AN-748
- Registry causes: none
- Closed by: CH-054, `ShotOfTheTurnTest.testROUTE024_UnitPositive_AShotCountsAtOnce`, `ShotOfTheTurnTest.testROUTE024_UnitPositive_ASecondShotInTheTurnIsRefused`, `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect`
- Lesson: A command can change what the robot reads before the turn is sent, so a probe has to read the state both right after the command and after the turn.

### `classic-others-count-includes-teammates` — getOthers() left out a team robot's teammates

- Status: closed
- Analyses: AN-020
- Registry causes: none
- Closed by: `9fd1be2`, `TeamOthersCountTest.testTEAM004_UnitPositive_OthersCountsLivingTeammatesAndFallsOnDeaths`, `TeamOthersCountTest.testTEAM004_UnitNegative_OwnDeathAndRepeatedReportsAreNotCounted`
- Lesson: A count that is right for solo robots can be wrong for teams, so team cases need their own tests.

### `terminal-do-while-run-loop-not-transformed` — A terminal do-while run loop escaped the wrapper's loop rewrite

- Status: closed
- Analyses: AN-055, AN-205, AN-331
- Registry causes: `terminal-do-while-run-loop-not-transformed`
- Closed by: `5c379c1`, `RunLoopRewriteTest.testPKG012_UnitPositive_TerminalDoWhileLoopEndsAtRoundEnd`
- Lesson: Bytecode rewrites must be tested against the compiled shapes old compilers produced, not only the source shapes they started from.

### `wrapper-run-loop-rewrite-calls-missing-get-energy` — The run-loop rewrite called getEnergy(), which JuniorRobot lacks

- Status: closed
- Analyses: AN-159, AN-465
- Registry causes: `wrapper-run-loop-rewrite-calls-missing-get-energy`
- Closed by: `05d56b3`, `07fb7a8`, `RunLoopRewriteTest.testPKG012_UnitNegative_InterfaceRobotLoopDoesNotCallMissingGetEnergy`, `RunLoopRewriteTest.testPKG012_UnitPositive_InterfaceRobotLoopEndsWhenPeerStopsTheRound`, `RunLoopRewriteTest.testPKG012_UnitPositive_JuniorRobotLoopEndsOnItsEnergyField`
- Lesson: A rewrite that inserts calls into robot code must only call methods every robot type has.

### `classic-getdatafile-preserves-pre-1.8.2-missing-file` — Robots built for Classic before 1.8.2 expect a missing data file to stay missing

- Status: closed
- Analyses: AN-707
- Registry causes: `classic-getdatafile-preserves-pre-1.8.2-missing-file`
- Closed by: `ac95ec8`, `LegacyMissingDataFileTest.testFIO006_UnitPositive_PreClassic182RobotKeepsMissingFileMissing`, `LegacyMissingDataFileTest.testFIO006_UnitNegative_LaterClassicRobotGetsMissingFileCreated`, `LegacyMissingDataFileTest.testFIO006_UnitPositive_PeerGetDataFileFollowsTheRobotsClassicVersion`
- Lesson: Classic changed its own behaviour between versions, so parity sometimes means matching the version a robot was built for.

### `bridge-firebullet-callback-ordering` — A bullet-hit callback could run before fireBullet() returned its bullet

- Status: closed
- Analyses: AN-710
- Registry causes: `bridge-firebullet-callback-ordering`
- Closed by: `3b1e21a`, `FiredBulletTest.testEVT018_UnitNegative_NoHitCallbackBeforeFireReturns`, `FiredBulletTest.testEVT018_UnitPositive_HitDuringFireIsDeliveredAtTheNextExecution`
- Lesson: Asynchronous delivery can reorder what Classic runs in sequence, so ordering between a command and its events needs its own check.

### `wrapper-author-whitespace-normalization` — Untrimmed author metadata stopped a bot from starting

- Status: closed
- Analyses: AN-694
- Registry causes: `wrapper-author-whitespace-normalization`
- Closed by: `4db8400`, `WrapperMetadataTest.testPKG013_UnitPositive_MetadataReadsBackAsWrittenWithTrimmedAuthor`
- Lesson: Metadata Classic never validated reaches a stricter schema in Tank Royale, so the wrapper must normalise it.

### `legacy-author-metadata-exceeds-bot-api-limit` — Author metadata longer than the Bot API accepts stopped a bot from starting

- Status: closed
- Analyses: AN-730
- Registry causes: `legacy-author-metadata-exceeds-bot-api-limit`
- Closed by: `bab9a5f`, `WrapperMetadataTest.testPKG013_UnitNegative_LongAuthorIsCutWholeAndTextAddsNoFields`
- Lesson: Every field Classic accepted without a limit needs a check against the limit Tank Royale sets.

### `wrapper-json-encoding` — Generated bot JSON was not escaped or encoded correctly

- Status: closed
- Analyses: AN-553
- Registry causes: `wrapper-json-encoding`
- Closed by: CH-017, `WrapperMetadataTest.testPKG013_UnitPositive_MetadataReadsBackAsWrittenWithTrimmedAuthor`, `WrapperMetadataTest.testPKG013_UnitNegative_LongAuthorIsCutWholeAndTextAddsNoFields`
- Lesson: A test that builds its expected value with the code under test cannot fail when that code is wrong.

### `bridge-team-message-batch-exceeds-encoded-message-limit` — A team-message batch exceeded the encoded message size limit

- Status: closed
- Analyses: AN-080
- Registry causes: `bridge-team-message-batch-exceeds-encoded-message-limit`
- Closed by: `86bd405`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_SplitsABatchRefusedAsTooLargeKeepingOrderAndRouting`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_SendsAMessageRefusedAloneInABatchOnItsOwn`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_DoesNotSplitABatchRefusedForAnotherReason`
- Lesson: Batching messages trades one limit for another, so a batch needs both a count limit and a size limit.

## Analyses that record no difference

Every other active analysis records no difference between Classic and the bridge. Each is listed once, under the reason its conclusion gives.

### `robot-own-error` — The robot's own error

The error is in the robot's own code and appears on both engines, or the analysis shows the same robot fault on each.

- Analyses: AN-032, AN-035, AN-042, AN-103, AN-146, AN-215, AN-379, AN-696

### `opponent-pool` — Errors from the pinned melee opponent pool

The errors come from robots in the fixed melee opponent pool, not from the measured robot or the engines (`PDR-004`).

- Analyses: AN-049, AN-050, AN-051, AN-052, AN-053, AN-054, AN-056, AN-057, AN-058, AN-059, AN-060, AN-063, AN-064, AN-066, AN-067, AN-068, AN-069, AN-071, AN-072, AN-073, AN-074, AN-075, AN-076, AN-077, AN-078, AN-079, AN-081, AN-083, AN-084, AN-085, AN-086, AN-087, AN-088, AN-089, AN-091, AN-092, AN-093, AN-094, AN-095, AN-096, AN-097, AN-098, AN-099, AN-100, AN-230, AN-353, AN-362, AN-363, AN-368, AN-703

### `not-reproduced` — An earlier result that did not recur

An earlier error or outcome did not recur on current artifacts, and nothing else stayed open.

- Analyses: AN-030, AN-062, AN-082, AN-090, AN-101, AN-104, AN-106, AN-107, AN-113, AN-120, AN-123, AN-130, AN-141, AN-168, AN-274, AN-364, AN-365, AN-366, AN-367, AN-369, AN-370, AN-371, AN-372, AN-373, AN-374, AN-375, AN-376

### `score-noise` — Scores within noise

The score difference is within the noise band or below the confirmation threshold, or the scores match.

- Analyses: AN-023, AN-025, AN-037, AN-038, AN-040, AN-041, AN-117, AN-131, AN-133, AN-143, AN-155, AN-160, AN-162, AN-170, AN-172, AN-306, AN-310, AN-311, AN-312, AN-313, AN-314, AN-315, AN-317, AN-318, AN-320, AN-321, AN-322, AN-323, AN-324, AN-325, AN-326, AN-327, AN-328, AN-329, AN-330, AN-332, AN-333, AN-334, AN-335, AN-336, AN-338, AN-339, AN-340, AN-342, AN-343, AN-344, AN-345, AN-348, AN-349, AN-351, AN-352, AN-354, AN-355, AN-357, AN-359, AN-360, AN-361, AN-388, AN-389, AN-392, AN-398, AN-399, AN-406, AN-414, AN-416, AN-428, AN-435, AN-454, AN-464, AN-466, AN-467, AN-468, AN-469, AN-471, AN-472, AN-474, AN-475, AN-478, AN-480, AN-481, AN-482, AN-483, AN-484, AN-486, AN-487, AN-488, AN-489, AN-490, AN-492, AN-504, AN-512, AN-516, AN-537, AN-541, AN-542, AN-545, AN-567, AN-568, AN-573, AN-575, AN-585, AN-586, AN-591, AN-594, AN-621, AN-624, AN-637, AN-640, AN-642, AN-646, AN-666, AN-668, AN-669, AN-670, AN-685, AN-686

### `process-record` — Method, tooling and release records

The analysis records a method, a tool, an inventory or a release check and describes no difference between the engines.

- Analyses: AN-001, AN-003, AN-004, AN-010, AN-013, AN-016, AN-700, AN-717, AN-719, AN-720, AN-740, AN-749
