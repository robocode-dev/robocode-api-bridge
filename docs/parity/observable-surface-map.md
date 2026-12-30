---
id: MAP-001
type: observable-surface-map
status: active
links: [P-001, M-154, CAP-003]
title: Observable-surface map of the Classic robot API
---

# MAP-001 — Observable-surface map

This page lists every member of Classic Robocode's robot API that a robot can use, and for each one, what a robot can observe through it and which test proves that the bridge shows the robot the same thing Classic does. Its purpose is to show what has not been looked at. A row marked `uncovered` is not known to be wrong; nobody has checked it.

The members are the same ones API-009 checks: every public or protected constructor, method and field of the public classes in the `robocode` packages of Classic's published `robocode.api` jar, at the version pinned in `gradle/libs.versions.toml`, without the battle-control package `robocode.control` and the loader internals API-009 excludes by name. API-010's tests fail when a member has no row, when a row names something that is not a member, when a cell is not in the form below, when a named test does not exist, or when a row's status does not agree with its cells. When Classic's pinned version is raised, the failure lists each new member with a row ready to paste.

## Dimensions

| Dimension | What a robot observes |
|---|---|
| Value | What the member returns, or for a command the state it changes, compared with Classic for the same situation. |
| Turn point | The point in the turn at which the value changes or the command takes effect, relative to `execute()` and the turn's events. |
| Order | The order in which an event is delivered relative to the other events of the same turn. |
| Round transitions | What the member shows across the end of one round and the start of the next, including state that resets and state that does not. |
| Skipped turns | What the member shows when the robot misses a turn because it took too long. |

## Which dimensions apply

A dimension applies when a robot could see it differ between the engines through this member. The rules below decide that by the kind of member, so that no row is shortened by hand.

- Instance fields of the robot classes (`robocode._RobotBase` and its subclasses), such as `JuniorRobot`'s `energy`: value, turn point, round transitions and skipped turns, because the engine rewrites them as the battle runs.
- Other fields, constructors and static methods: value only. A constant or a pure function has no turn, order or round of its own.
- Instance methods of the robot classes (`robocode._RobotBase` and its subclasses) and of the peer interfaces in `robocode.robotinterfaces.peer`: value, turn point, round transitions and skipped turns. The event handlers of the robot classes, whose names start with `on`, also have order.
- Methods of the event-listener interfaces in `robocode.robotinterfaces`: all five, since they are how a robot receives events.
- Methods of the other interfaces in `robocode.robotinterfaces`, which the engine calls to wire up a robot: value only.
- `test()` of a condition (`robocode.Condition` and its subclasses): value and turn point. A condition's other methods: value only.
- Instance methods of `robocode.Bullet`: value and turn point, because a bullet's state changes from turn to turn.
- Every other instance method, including the getters of event classes: value only. When an event arrives and in what order belongs to the handler that receives it, not to the event's getters.

## Cells

A cell holds one of the following.

- One or more tests that prove the dimension, as `TestClass.testMethod`. A test is named only for a dimension its assertions check; touching the member is not enough.
- `uncovered`: no test checks the dimension.
- `out of scope:` followed by the reason. The dimension is deliberately not probed. It is not proven, so it never makes a row covered, and a difference a robot can observe through it belongs in the deviation register as open.
- `—`: the dimension does not apply to this member under the rules above.

A row's status is `covered` when every dimension that applies names a test, `uncovered` when none does, and `partly covered` otherwise.

## Members

### `robocode.AdvancedRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `AdvancedRobot()` | uncovered | — | — | — | — | uncovered |
| `addCustomEvent(Condition)` | `CustomEventsConformanceTest.testEVT006_IntegrationPositive_ClassicCustomEventsDispatch` | uncovered | — | uncovered | uncovered | partly covered |
| `clearAllEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `execute()` | uncovered | `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun` | — | uncovered | uncovered | partly covered |
| `getAdvancedEventListener()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getAllEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBulletHitBulletEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBulletHitEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBulletMissedEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getDataDirectory()` | `FileRedirectionConformanceTest.testFIO002_IntegrationNegative_DirectoryListingReportsNoUnwrittenFile`, `FileRedirectionConformanceTest.testFIO002_IntegrationPositive_DataFileAndDataDirectoryAgree` | uncovered | — | uncovered | uncovered | partly covered |
| `getDataFile(String)` | `FileRedirectionConformanceTest.testFIO001_IntegrationNegative_NothingIsWrittenAtTheNamedPath`, `FileRedirectionConformanceTest.testFIO001_IntegrationPositive_RootRelativePathIsRedirectedIntoDataDirectory`, `FileRedirectionConformanceTest.testFIO002_IntegrationNegative_DirectoryListingReportsNoUnwrittenFile`, `FileRedirectionConformanceTest.testFIO002_IntegrationPositive_DataFileAndDataDirectoryAgree` | uncovered | — | uncovered | uncovered | partly covered |
| `getDataQuotaAvailable()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getDistanceRemaining()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getEventPriority(String)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunHeadingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunTurnRemaining()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunTurnRemainingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHeadingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHitByBulletEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHitRobotEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHitWallEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarHeadingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarTurnRemaining()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarTurnRemainingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRobotDeathEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getScannedRobotEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getStatusEvents()` | `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun` | uncovered | — | uncovered | uncovered | partly covered |
| `getTurnRemaining()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTurnRemainingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `isAdjustGunForRobotTurn()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `isAdjustRadarForGunTurn()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `isAdjustRadarForRobotTurn()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `onCustomEvent(CustomEvent)` | `CustomEventsConformanceTest.testEVT006_IntegrationNegative_RemovedCustomEventDoesNotRepeat`, `CustomEventsConformanceTest.testEVT006_IntegrationPositive_ClassicCustomEventsDispatch` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `onDeath(DeathEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onSkippedTurn(SkippedTurnEvent)` | `SkippedTurnsConformanceTest.testEVT008_IntegrationNegative_SkippedTurnsDoNotDuplicateWithoutBound`, `SkippedTurnsConformanceTest.testEVT008_IntegrationPositive_SkippedTurnsReachTheRobot` | uncovered | uncovered | uncovered | `SkippedTurnsConformanceTest.testEVT008_IntegrationNegative_SkippedTurnsDoNotDuplicateWithoutBound`, `SkippedTurnsConformanceTest.testEVT008_IntegrationPositive_SkippedTurnsReachTheRobot` | partly covered |
| `removeCustomEvent(Condition)` | `CustomEventsConformanceTest.testEVT006_IntegrationNegative_RemovedCustomEventDoesNotRepeat` | uncovered | — | uncovered | uncovered | partly covered |
| `setAhead(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setBack(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setEventPriority(String, int)` | `EventPriorityConformanceTest.testEVT015_IntegrationNegative_BridgeDoesNotReportAScanClassicDidNotSee`, `EventPriorityConformanceTest.testEVT015_IntegrationPositive_LowerPriorityScanIsSuppressedOnBothEngines` | uncovered | — | uncovered | uncovered | partly covered |
| `setFire(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setFireBullet(double)` | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | — | uncovered | uncovered | partly covered |
| `setInterruptible(boolean)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setMaxTurnRate(double)` | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | — | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | partly covered |
| `setMaxVelocity(double)` | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | — | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | partly covered |
| `setResume()` | `StopConformanceTest.testROUTE022_IntegrationPositive_AStoppedRobotMovesAndResumes` | uncovered | — | `StopConformanceTest.testROUTE022_IntegrationNegative_TheFirstStopOfARoundSavesNothing` | uncovered | partly covered |
| `setStop()` | `StopConformanceTest.testROUTE022_IntegrationPositive_AStoppedRobotMovesAndResumes` | uncovered | — | `StopConformanceTest.testROUTE022_IntegrationNegative_TheFirstStopOfARoundSavesNothing` | uncovered | partly covered |
| `setStop(boolean)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunLeft(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunRight(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnLeft(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarLeft(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarRight(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRight(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `waitFor(Condition)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode.BattleEndedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `BattleEndedEvent(boolean, BattleResults)` | uncovered | — | — | — | — | uncovered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |
| `getResults()` | uncovered | — | — | — | — | uncovered |
| `isAborted()` | uncovered | — | — | — | — | uncovered |

### `robocode.BattleResults`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `bulletDamage` | uncovered | — | — | — | — | uncovered |
| `bulletDamageBonus` | uncovered | — | — | — | — | uncovered |
| `firsts` | uncovered | — | — | — | — | uncovered |
| `lastSurvivorBonus` | uncovered | — | — | — | — | uncovered |
| `ramDamage` | uncovered | — | — | — | — | uncovered |
| `ramDamageBonus` | uncovered | — | — | — | — | uncovered |
| `rank` | uncovered | — | — | — | — | uncovered |
| `score` | uncovered | — | — | — | — | uncovered |
| `seconds` | uncovered | — | — | — | — | uncovered |
| `serialVersionUID` | uncovered | — | — | — | — | uncovered |
| `survival` | uncovered | — | — | — | — | uncovered |
| `teamLeaderName` | uncovered | — | — | — | — | uncovered |
| `thirds` | uncovered | — | — | — | — | uncovered |
| `BattleResults(String, int, double, double, double, double, double, double, double, int, int, int)` | uncovered | — | — | — | — | uncovered |
| `compareTo(BattleResults)` | uncovered | — | — | — | — | uncovered |
| `equals(Object)` | uncovered | — | — | — | — | uncovered |
| `getBulletDamage()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getBulletDamageBonus()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getFirsts()` | `ResultsMapperTest.testAPI003_UnitNegative_MapsAScorelessParticipantToZeroes`, `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getLastSurvivorBonus()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getRamDamage()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getRamDamageBonus()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getRank()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getScore()` | `ResultsMapperTest.testAPI003_UnitNegative_DoesNotTruncateFractionalScores`, `ResultsMapperTest.testAPI003_UnitNegative_MapsAScorelessParticipantToZeroes`, `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getSeconds()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getSurvival()` | `ResultsMapperTest.testAPI003_UnitNegative_DoesNotTruncateFractionalScores`, `ResultsMapperTest.testAPI003_UnitNegative_MapsAScorelessParticipantToZeroes`, `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `getTeamLeaderName()` | `ResultsMapperTest.testAPI003_UnitNegative_MapsAScorelessParticipantToZeroes`, `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField`, `ResultsMapperTest.testAPI003_UnitPositive_UsesTheSuppliedTeamLeadName` | — | — | — | — | covered |
| `getThirds()` | `ResultsMapperTest.testAPI003_UnitPositive_MapsEachScoreComponentToItsClassicField` | — | — | — | — | covered |
| `hashCode()` | uncovered | — | — | — | — | uncovered |

### `robocode.BattleRules`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getBattlefieldHeight()` | uncovered | — | — | — | — | uncovered |
| `getBattlefieldWidth()` | uncovered | — | — | — | — | uncovered |
| `getGunCoolingRate()` | uncovered | — | — | — | — | uncovered |
| `getHideEnemyNames()` | uncovered | — | — | — | — | uncovered |
| `getInactivityTime()` | uncovered | — | — | — | — | uncovered |
| `getNumRounds()` | uncovered | — | — | — | — | uncovered |
| `getSentryBorderSize()` | uncovered | — | — | — | — | uncovered |

### `robocode.Bullet`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `Bullet(double, double, double, double, String, String, boolean, int)` | uncovered | — | — | — | — | uncovered |
| `equals(Object)` | uncovered | uncovered | — | — | — | uncovered |
| `getHeading()` | uncovered | uncovered | — | — | — | uncovered |
| `getHeadingRadians()` | `BulletMapperTest.testAPI004_UnitNegative_NormalisesAnOutOfRangeDirection`, `BulletMapperTest.testAPI004_UnitPositive_ConvertsDirectionToARobocodeHeading` | uncovered | — | — | — | partly covered |
| `getName()` | `BulletMapperTest.testAPI004_UnitNegative_MapsABulletWhoseOwnerHasLeftTheBattle`, `BulletMapperTest.testAPI004_UnitPositive_PreservesPowerPositionAndIdentity` | uncovered | — | — | — | partly covered |
| `getPower()` | `BulletMapperTest.testAPI004_UnitNegative_MapsABulletThatHasNotHitAnything`, `BulletMapperTest.testAPI004_UnitPositive_PreservesPowerPositionAndIdentity` | uncovered | — | — | — | partly covered |
| `getVelocity()` | uncovered | uncovered | — | — | — | uncovered |
| `getVictim()` | `BulletMapperTest.testAPI004_UnitNegative_MapsABulletThatHasNotHitAnything`, `BulletMapperTest.testAPI004_UnitPositive_PreservesPowerPositionAndIdentity` | uncovered | — | — | — | partly covered |
| `getX()` | `BulletMapperTest.testAPI004_UnitPositive_PreservesPowerPositionAndIdentity` | uncovered | — | — | — | partly covered |
| `getY()` | `BulletMapperTest.testAPI004_UnitPositive_PreservesPowerPositionAndIdentity` | uncovered | — | — | — | partly covered |
| `hashCode()` | uncovered | uncovered | — | — | — | uncovered |
| `isActive()` | uncovered | uncovered | — | — | — | uncovered |
| `toString()` | uncovered | uncovered | — | — | — | uncovered |

### `robocode.BulletHitBulletEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `BulletHitBulletEvent(Bullet, Bullet)` | uncovered | — | — | — | — | uncovered |
| `getBullet()` | uncovered | — | — | — | — | uncovered |
| `getHitBullet()` | uncovered | — | — | — | — | uncovered |

### `robocode.BulletHitEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `BulletHitEvent(String, double, Bullet)` | uncovered | — | — | — | — | uncovered |
| `getBullet()` | uncovered | — | — | — | — | uncovered |
| `getEnergy()` | uncovered | — | — | — | — | uncovered |
| `getLife()` | uncovered | — | — | — | — | uncovered |
| `getName()` | uncovered | — | — | — | — | uncovered |
| `getRobotLife()` | uncovered | — | — | — | — | uncovered |
| `getRobotName()` | uncovered | — | — | — | — | uncovered |

### `robocode.BulletMissedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `BulletMissedEvent(Bullet)` | uncovered | — | — | — | — | uncovered |
| `getBullet()` | uncovered | — | — | — | — | uncovered |

### `robocode.Condition`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `name` | uncovered | — | — | — | — | uncovered |
| `priority` | uncovered | — | — | — | — | uncovered |
| `Condition()` | uncovered | — | — | — | — | uncovered |
| `Condition(String)` | uncovered | — | — | — | — | uncovered |
| `Condition(String, int)` | uncovered | — | — | — | — | uncovered |
| `cleanup()` | uncovered | — | — | — | — | uncovered |
| `getName()` | `CustomEventsConformanceTest.testEVT006_IntegrationPositive_ClassicCustomEventsDispatch` | — | — | — | — | covered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |
| `setName(String)` | uncovered | — | — | — | — | uncovered |
| `setPriority(int)` | uncovered | — | — | — | — | uncovered |
| `test()` | uncovered | uncovered | — | — | — | uncovered |

### `robocode.CustomEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `CustomEvent(Condition)` | uncovered | — | — | — | — | uncovered |
| `CustomEvent(Condition, int)` | uncovered | — | — | — | — | uncovered |
| `compareTo(Event)` | uncovered | — | — | — | — | uncovered |
| `getCondition()` | `CustomEventsConformanceTest.testEVT006_IntegrationPositive_ClassicCustomEventsDispatch` | — | — | — | — | covered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |

### `robocode.DeathEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `DeathEvent()` | uncovered | — | — | — | — | uncovered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |

### `robocode.Event`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `Event()` | uncovered | — | — | — | — | uncovered |
| `compareTo(Event)` | uncovered | — | — | — | — | uncovered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |
| `getTime()` | `EventTimeMappingTest.testAPI008_UnitNegative_DoesNotExposeOneBasedTimeOnFirstTurn`, `EventTimeMappingTest.testAPI008_UnitPositive_MapsScansAndMessagesToClassicTime`, `HeldTeamMessagesTest.peerDeliversADroppedMessageAtTheTimeClassicQueuedIt`, `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun`, `TurnBoundaryConformanceTest.testEVT005_IntegrationPositive_NewTurnStatusUsesCurrentTurn` | — | — | — | — | covered |
| `setPriority(int)` | uncovered | — | — | — | — | uncovered |
| `setTime(long)` | uncovered | — | — | — | — | uncovered |

### `robocode.GunTurnCompleteCondition`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `GunTurnCompleteCondition(AdvancedRobot)` | uncovered | — | — | — | — | uncovered |
| `GunTurnCompleteCondition(AdvancedRobot, int)` | uncovered | — | — | — | — | uncovered |
| `cleanup()` | uncovered | — | — | — | — | uncovered |
| `test()` | uncovered | uncovered | — | — | — | uncovered |

### `robocode.HitByBulletEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `HitByBulletEvent(double, Bullet)` | uncovered | — | — | — | — | uncovered |
| `getBearing()` | uncovered | — | — | — | — | uncovered |
| `getBearingRadians()` | uncovered | — | — | — | — | uncovered |
| `getBullet()` | uncovered | — | — | — | — | uncovered |
| `getHeading()` | uncovered | — | — | — | — | uncovered |
| `getHeadingDegrees()` | uncovered | — | — | — | — | uncovered |
| `getHeadingRadians()` | uncovered | — | — | — | — | uncovered |
| `getName()` | uncovered | — | — | — | — | uncovered |
| `getPower()` | uncovered | — | — | — | — | uncovered |
| `getVelocity()` | uncovered | — | — | — | — | uncovered |

### `robocode.HitRobotEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `HitRobotEvent(String, double, double, boolean)` | uncovered | — | — | — | — | uncovered |
| `compareTo(Event)` | uncovered | — | — | — | — | uncovered |
| `getBearing()` | uncovered | — | — | — | — | uncovered |
| `getBearingDegrees()` | uncovered | — | — | — | — | uncovered |
| `getBearingRadians()` | uncovered | — | — | — | — | uncovered |
| `getEnergy()` | uncovered | — | — | — | — | uncovered |
| `getName()` | uncovered | — | — | — | — | uncovered |
| `getRobotName()` | uncovered | — | — | — | — | uncovered |
| `isMyFault()` | uncovered | — | — | — | — | uncovered |

### `robocode.HitWallEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `HitWallEvent(double)` | uncovered | — | — | — | — | uncovered |
| `getBearing()` | uncovered | — | — | — | — | uncovered |
| `getBearingDegrees()` | uncovered | — | — | — | — | uncovered |
| `getBearingRadians()` | uncovered | — | — | — | — | uncovered |

### `robocode.JuniorRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `black` | uncovered | — | — | — | — | uncovered |
| `blue` | uncovered | — | — | — | — | uncovered |
| `brown` | uncovered | — | — | — | — | uncovered |
| `energy` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `fieldHeight` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `fieldWidth` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `gray` | uncovered | — | — | — | — | uncovered |
| `green` | uncovered | — | — | — | — | uncovered |
| `gunBearing` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `gunHeading` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `gunReady` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `heading` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `hitByBulletAngle` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `hitByBulletBearing` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `hitRobotAngle` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `hitRobotBearing` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `hitWallAngle` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `hitWallBearing` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `orange` | uncovered | — | — | — | — | uncovered |
| `others` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `purple` | uncovered | — | — | — | — | uncovered |
| `red` | uncovered | — | — | — | — | uncovered |
| `robotX` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `robotY` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `scannedAngle` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `scannedBearing` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `scannedDistance` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `scannedEnergy` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `scannedHeading` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `scannedVelocity` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `white` | uncovered | — | — | — | — | uncovered |
| `yellow` | uncovered | — | — | — | — | uncovered |
| `JuniorRobot()` | uncovered | — | — | — | — | uncovered |
| `ahead(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `back(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `bearGunTo(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `doNothing()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `doNothing(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `fire()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `fire(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBasicEventListener()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRobotRunnable()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `onHitByBullet()` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onHitRobot()` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onHitWall()` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onScannedRobot()` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `run()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setColors(int, int, int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setColors(int, int, int, int, int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnAheadLeft(int, int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnAheadRight(int, int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnBackLeft(int, int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnBackRight(int, int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunLeft(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunRight(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunTo(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnLeft(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRight(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnTo(int)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode.KeyEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `KeyEvent(KeyEvent)` | uncovered | — | — | — | — | uncovered |
| `getSourceEvent()` | uncovered | — | — | — | — | uncovered |

### `robocode.KeyPressedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `KeyPressedEvent(KeyEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.KeyReleasedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `KeyReleasedEvent(KeyEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.KeyTypedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `KeyTypedEvent(KeyEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MessageEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MessageEvent(String, Serializable)` | uncovered | — | — | — | — | uncovered |
| `getMessage()` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ExpandsAnOrderedBatchForItsRecipient`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_MapsMessageSenderToClassicName`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_PreservesOrderAcrossSenderBatches`, `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers` | — | — | — | — | covered |
| `getSender()` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ExpandsAnOrderedBatchForItsRecipient`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_MapsMessageSenderToClassicName`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_PreservesOrderAcrossSenderBatches`, `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_ExposesClassicNamesAndResolvesThem` | — | — | — | — | covered |

### `robocode.MouseClickedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseClickedEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MouseDraggedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseDraggedEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MouseEnteredEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseEnteredEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MouseEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |
| `getSourceEvent()` | uncovered | — | — | — | — | uncovered |

### `robocode.MouseExitedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseExitedEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MouseMovedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseMovedEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MousePressedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MousePressedEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MouseReleasedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseReleasedEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MouseWheelMovedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MouseWheelMovedEvent(MouseEvent)` | uncovered | — | — | — | — | uncovered |

### `robocode.MoveCompleteCondition`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `MoveCompleteCondition(AdvancedRobot)` | uncovered | — | — | — | — | uncovered |
| `MoveCompleteCondition(AdvancedRobot, int)` | uncovered | — | — | — | — | uncovered |
| `cleanup()` | uncovered | — | — | — | — | uncovered |
| `test()` | uncovered | uncovered | — | — | — | uncovered |

### `robocode.PaintEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `PaintEvent()` | uncovered | — | — | — | — | uncovered |

### `robocode.RadarTurnCompleteCondition`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RadarTurnCompleteCondition(AdvancedRobot)` | uncovered | — | — | — | — | uncovered |
| `RadarTurnCompleteCondition(AdvancedRobot, int)` | uncovered | — | — | — | — | uncovered |
| `cleanup()` | uncovered | — | — | — | — | uncovered |
| `test()` | uncovered | uncovered | — | — | — | uncovered |

### `robocode.RateControlRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RateControlRobot()` | uncovered | — | — | — | — | uncovered |
| `execute()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunRotationRate()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunRotationRateRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarRotationRate()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarRotationRateRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTurnRate()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTurnRateRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getVelocityRate()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setGunRotationRate(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setGunRotationRateRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setRadarRotationRate(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setRadarRotationRateRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRate(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRateRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setVelocityRate(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode.RobocodeFileOutputStream`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RobocodeFileOutputStream(File)` | `FileQuotaConformanceTest.testFIO003_IntegrationNegative_TheRefusedChunkDoesNotAlsoReportSuccess`, `FileQuotaConformanceTest.testFIO003_IntegrationPositive_ReplacedBytesDoNotAccumulateQuota`, `FileQuotaConformanceTest.testFIO003_IntegrationPositive_WritePastQuotaIsRefused`, `FileStreamLimitConformanceTest.testFIO005_IntegrationNegative_ClosedStreamCanBeReopened`, `FileStreamLimitConformanceTest.testFIO005_IntegrationPositive_SixthStreamIsRefused`, `RobotDataStreamLifecycleTest.testFIO005_UnitPositive_UnclosedStreamKeepsItsSlot` | — | — | — | — | covered |
| `RobocodeFileOutputStream(FileDescriptor)` | uncovered | — | — | — | — | uncovered |
| `RobocodeFileOutputStream(String)` | uncovered | — | — | — | — | uncovered |
| `RobocodeFileOutputStream(String, boolean)` | uncovered | — | — | — | — | uncovered |
| `close()` | `FileStreamLimitConformanceTest.testFIO005_IntegrationNegative_ClosedStreamCanBeReopened`, `RobotDataStreamLifecycleTest.testFIO005_UnitPositive_UnclosedStreamKeepsItsSlot` | — | — | — | — | covered |
| `flush()` | uncovered | — | — | — | — | uncovered |
| `getName()` | uncovered | — | — | — | — | uncovered |
| `write(byte[])` | `FileQuotaConformanceTest.testFIO003_IntegrationNegative_TheRefusedChunkDoesNotAlsoReportSuccess`, `FileQuotaConformanceTest.testFIO003_IntegrationPositive_ReplacedBytesDoNotAccumulateQuota`, `FileQuotaConformanceTest.testFIO003_IntegrationPositive_WritePastQuotaIsRefused` | — | — | — | — | covered |
| `write(byte[], int, int)` | uncovered | — | — | — | — | uncovered |
| `write(int)` | uncovered | — | — | — | — | uncovered |

### `robocode.RobocodeFileWriter`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RobocodeFileWriter(File)` | uncovered | — | — | — | — | uncovered |
| `RobocodeFileWriter(FileDescriptor)` | uncovered | — | — | — | — | uncovered |
| `RobocodeFileWriter(String)` | uncovered | — | — | — | — | uncovered |
| `RobocodeFileWriter(String, boolean)` | uncovered | — | — | — | — | uncovered |

### `robocode.Robot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `Robot()` | uncovered | — | — | — | — | uncovered |
| `ahead(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `back(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `doNothing()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `fire(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `fireBullet(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBasicEventListener()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBattleFieldHeight()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBattleFieldWidth()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getEnergy()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGraphics()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunCoolingRate()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunHeading()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunHeat()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHeading()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHeight()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getInteractiveEventListener()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getName()` | `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_ExposesClassicNamesAndResolvesThem` | uncovered | — | uncovered | uncovered | partly covered |
| `getNumRounds()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getNumSentries()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getOthers()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getPaintEventListener()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarHeading()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRobotRunnable()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRoundNum()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getSentryBorderSize()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTime()` | `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun`, `TurnBoundaryConformanceTest.testEVT005_IntegrationPositive_NewTurnStatusUsesCurrentTurn` | `LateStatusConformanceTest.testEVT020_IntegrationNegative_TheTimeDoesNotStandStill` | — | uncovered | uncovered | partly covered |
| `getVelocity()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getWidth()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getX()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getY()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `onBattleEnded(BattleEndedEvent)` | `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationNegative_RoundCompletionIsNotReportedMoreThanOncePerRound`, `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationPositive_RoundAndBattleCompletionReachTheirHandlers` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `onBulletHit(BulletHitEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onBulletHitBullet(BulletHitBulletEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onBulletMissed(BulletMissedEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onDeath(DeathEvent)` | `RoundOutcomeEventsConformanceTest.testEVT004_IntegrationNegative_DeathHandlerDoesNotRepeatWithinRounds`, `RoundOutcomeEventsConformanceTest.testEVT004_IntegrationPositive_OwnDeathReachesTheDeathHandler` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `onHitByBullet(HitByBulletEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onHitRobot(HitRobotEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onHitWall(HitWallEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onKeyPressed(KeyEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onKeyReleased(KeyEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onKeyTyped(KeyEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseClicked(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseDragged(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseEntered(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseExited(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseMoved(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMousePressed(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseReleased(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseWheelMoved(MouseWheelEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onPaint(Graphics2D)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onRobotDeath(RobotDeathEvent)` | `RobotDeathEventsConformanceTest.testEVT014_IntegrationNegative_SurvivorDoesNotReceiveDuplicateDeathNotifications`, `RobotDeathEventsConformanceTest.testEVT014_IntegrationPositive_SurvivorReceivesAnotherRobotsDeath` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `onRoundEnded(RoundEndedEvent)` | `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationNegative_RoundCompletionIsNotReportedMoreThanOncePerRound`, `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationPositive_RoundAndBattleCompletionReachTheirHandlers` | uncovered | uncovered | `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationNegative_RoundCompletionIsNotReportedMoreThanOncePerRound` | uncovered | partly covered |
| `onScannedRobot(ScannedRobotEvent)` | uncovered | uncovered | `EventPriorityConformanceTest.testEVT015_IntegrationNegative_BridgeDoesNotReportAScanClassicDidNotSee`, `EventPriorityConformanceTest.testEVT015_IntegrationPositive_LowerPriorityScanIsSuppressedOnBothEngines` | uncovered | uncovered | partly covered |
| `onStatus(StatusEvent)` | uncovered | `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun`, `LateStatusConformanceTest.testEVT020_IntegrationPositive_EveryTurnGivesAStatus`, `TurnBoundaryConformanceTest.testEVT005_IntegrationNegative_StatusDispatchDoesNotEmitMalformedTurn`, `TurnBoundaryConformanceTest.testEVT005_IntegrationPositive_NewTurnStatusUsesCurrentTurn` | uncovered | `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun` | uncovered | partly covered |
| `onWin(WinEvent)` | `RoundOutcomeEventsConformanceTest.testEVT012_IntegrationNegative_WinHandlerDoesNotRepeatWithinRounds`, `RoundOutcomeEventsConformanceTest.testEVT012_IntegrationPositive_WinningARoundReachesTheWinHandler` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `resume()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `run()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `scan()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setAdjustGunForRobotTurn(boolean)` | uncovered | uncovered | — | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | partly covered |
| `setAdjustRadarForGunTurn(boolean)` | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | — | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | partly covered |
| `setAdjustRadarForRobotTurn(boolean)` | `CommandEffectConformanceTest.testROUTE017_IntegrationPositive_CommandsHaveClassicsEffect` | uncovered | — | uncovered | uncovered | partly covered |
| `setAllColors(Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setBodyColor(Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setBulletColor(Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setColors(Color, Color, Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setColors(Color, Color, Color, Color, Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setDebugProperty(String, String)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setGunColor(Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setRadarColor(Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setScanColor(Color)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `stop()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `stop(boolean)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunLeft(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunRight(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnLeft(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarLeft(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarRight(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRight(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode.RobotDeathEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RobotDeathEvent(String)` | uncovered | — | — | — | — | uncovered |
| `getName()` | uncovered | — | — | — | — | uncovered |
| `getRobotName()` | uncovered | — | — | — | — | uncovered |

### `robocode.RobotStatus`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getDistanceRemaining()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | — | — | — | — | covered |
| `getEnergy()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | — | — | — | — | covered |
| `getGunHeading()` | uncovered | — | — | — | — | uncovered |
| `getGunHeadingRadians()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_ConvertsEachHeadingWithoutInterchangingThem`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_HeadingsAgreeAcrossBothPaths` | — | — | — | — | covered |
| `getGunHeat()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | — | — | — | — | covered |
| `getGunTurnRemaining()` | uncovered | — | — | — | — | uncovered |
| `getGunTurnRemainingRadians()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_ConvertsRemainingTurnAmountsToRadians`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_RemainingTurnsAgreeInSignNotJustMagnitude` | — | — | — | — | covered |
| `getHeading()` | uncovered | — | — | — | — | uncovered |
| `getHeadingRadians()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_ConvertsEachHeadingWithoutInterchangingThem`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_HeadingsAgreeAcrossBothPaths` | — | — | — | — | covered |
| `getNumRounds()` | uncovered | — | — | — | — | uncovered |
| `getNumSentries()` | `IBotToRobotStatusMapperTest.testAPI005_UnitNegative_RebasesRoundNumberAndReportsNoSentries` | — | — | — | — | covered |
| `getOthers()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | — | — | — | — | covered |
| `getRadarHeading()` | uncovered | — | — | — | — | uncovered |
| `getRadarHeadingRadians()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_ConvertsEachHeadingWithoutInterchangingThem`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_HeadingsAgreeAcrossBothPaths` | — | — | — | — | covered |
| `getRadarTurnRemaining()` | uncovered | — | — | — | — | uncovered |
| `getRadarTurnRemainingRadians()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_ConvertsRemainingTurnAmountsToRadians`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_RemainingTurnsAgreeInSignNotJustMagnitude` | — | — | — | — | covered |
| `getRoundNum()` | `IBotToRobotStatusMapperTest.testAPI005_UnitNegative_RebasesRoundNumberAndReportsNoSentries`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_TimeRoundAndSentryStateAgreesAcrossBothPaths` | — | — | — | — | covered |
| `getTime()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_MapsFirstTankRoyaleTurnToZeroBasedClassicTime`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_TimeRoundAndSentryStateAgreesAcrossBothPaths`, `TurnBoundaryConformanceTest.testEVT005_IntegrationPositive_NewTurnStatusUsesCurrentTurn` | — | — | — | — | covered |
| `getTurnRemaining()` | uncovered | — | — | — | — | uncovered |
| `getTurnRemainingRadians()` | `IBotToRobotStatusMapperTest.testAPI005_UnitNegative_KeepsTheSignOfANegativeRemainingTurn`, `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_ConvertsRemainingTurnAmountsToRadians`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_ARightTurnIsPositiveOnBothPaths`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_RemainingTurnsAgreeInSignNotJustMagnitude` | — | — | — | — | covered |
| `getVelocity()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | — | — | — | — | covered |
| `getX()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | — | — | — | — | covered |
| `getY()` | `IBotToRobotStatusMapperTest.testAPI005_UnitPositive_CarriesScalarStateAcrossUnchanged`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | — | — | — | — | covered |

### `robocode.RoundEndedEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RoundEndedEvent(int, int, int)` | uncovered | — | — | — | — | uncovered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |
| `getRound()` | uncovered | — | — | — | — | uncovered |
| `getTotalTurns()` | uncovered | — | — | — | — | uncovered |
| `getTurns()` | uncovered | — | — | — | — | uncovered |

### `robocode.Rules`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `ACCELERATION` | uncovered | — | — | — | — | uncovered |
| `DECELERATION` | uncovered | — | — | — | — | uncovered |
| `GUN_TURN_RATE` | uncovered | — | — | — | — | uncovered |
| `GUN_TURN_RATE_RADIANS` | uncovered | — | — | — | — | uncovered |
| `MAX_BULLET_POWER` | uncovered | — | — | — | — | uncovered |
| `MAX_TURN_RATE` | uncovered | — | — | — | — | uncovered |
| `MAX_TURN_RATE_RADIANS` | uncovered | — | — | — | — | uncovered |
| `MAX_VELOCITY` | uncovered | — | — | — | — | uncovered |
| `MIN_BULLET_POWER` | uncovered | — | — | — | — | uncovered |
| `RADAR_SCAN_RADIUS` | uncovered | — | — | — | — | uncovered |
| `RADAR_TURN_RATE` | uncovered | — | — | — | — | uncovered |
| `RADAR_TURN_RATE_RADIANS` | uncovered | — | — | — | — | uncovered |
| `ROBOT_HIT_BONUS` | uncovered | — | — | — | — | uncovered |
| `ROBOT_HIT_DAMAGE` | uncovered | — | — | — | — | uncovered |
| `getBulletDamage(double)` | uncovered | — | — | — | — | uncovered |
| `getBulletHitBonus(double)` | uncovered | — | — | — | — | uncovered |
| `getBulletSpeed(double)` | uncovered | — | — | — | — | uncovered |
| `getGunHeat(double)` | uncovered | — | — | — | — | uncovered |
| `getTurnRate(double)` | uncovered | — | — | — | — | uncovered |
| `getTurnRateRadians(double)` | uncovered | — | — | — | — | uncovered |
| `getWallHitDamage(double)` | uncovered | — | — | — | — | uncovered |

### `robocode.ScannedRobotEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `ScannedRobotEvent()` | uncovered | — | — | — | — | uncovered |
| `ScannedRobotEvent(String, double, double, double, double, double)` | uncovered | — | — | — | — | uncovered |
| `ScannedRobotEvent(String, double, double, double, double, double, boolean)` | uncovered | — | — | — | — | uncovered |
| `compareTo(Event)` | uncovered | — | — | — | — | uncovered |
| `getBearing()` | uncovered | — | — | — | — | uncovered |
| `getBearingRadians()` | uncovered | — | — | — | — | uncovered |
| `getDistance()` | uncovered | — | — | — | — | uncovered |
| `getEnergy()` | uncovered | — | — | — | — | uncovered |
| `getHeading()` | uncovered | — | — | — | — | uncovered |
| `getHeadingRadians()` | uncovered | — | — | — | — | uncovered |
| `getLife()` | uncovered | — | — | — | — | uncovered |
| `getName()` | `ScannedRobotEventMapperTest.testAPI007_UnitNegative_PreservesVisibleClassicTargetName`, `ScannedRobotEventMapperTest.testAPI007_UnitPositive_AliasesAnUnmappedTargetWithClassicNameShape` | — | — | — | — | covered |
| `getRobotBearing()` | uncovered | — | — | — | — | uncovered |
| `getRobotBearingDegrees()` | uncovered | — | — | — | — | uncovered |
| `getRobotBearingRadians()` | uncovered | — | — | — | — | uncovered |
| `getRobotDistance()` | uncovered | — | — | — | — | uncovered |
| `getRobotHeading()` | uncovered | — | — | — | — | uncovered |
| `getRobotHeadingDegrees()` | uncovered | — | — | — | — | uncovered |
| `getRobotHeadingRadians()` | uncovered | — | — | — | — | uncovered |
| `getRobotLife()` | uncovered | — | — | — | — | uncovered |
| `getRobotName()` | uncovered | — | — | — | — | uncovered |
| `getRobotVelocity()` | uncovered | — | — | — | — | uncovered |
| `getVelocity()` | uncovered | — | — | — | — | uncovered |
| `isSentryRobot()` | uncovered | — | — | — | — | uncovered |

### `robocode.SkippedTurnEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `SkippedTurnEvent(long)` | uncovered | — | — | — | — | uncovered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |
| `getSkippedTurn()` | uncovered | — | — | — | — | uncovered |

### `robocode.StatusEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `StatusEvent(RobotStatus)` | uncovered | — | — | — | — | uncovered |
| `getStatus()` | uncovered | — | — | — | — | uncovered |

### `robocode.TeamRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `TeamRobot()` | uncovered | — | — | — | — | uncovered |
| `broadcastMessage(Serializable)` | `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers` | uncovered | — | uncovered | uncovered | partly covered |
| `getMessageEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTeamEventListener()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTeammates()` | `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_ExposesClassicNamesAndResolvesThem` | uncovered | — | uncovered | uncovered | partly covered |
| `isTeammate(String)` | `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_ExposesClassicNamesAndResolvesThem` | uncovered | — | uncovered | uncovered | partly covered |
| `onMessageReceived(MessageEvent)` | `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers` | `BlockingTeamMessageConformanceTest.testTEAM002_IntegrationPositive_DeliversAtTheNextTurnDuringBlockingCalls` | `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers` | uncovered | `StalledReceiverTeamMessageConformanceTest.testTEAM002_IntegrationPositive_StalledReceiverGetsEveryMessage` | partly covered |
| `sendMessage(String, Serializable)` | `TeamSupportConformanceTest.testTEAM002_IntegrationNegative_DirectedMessageIsNotBroadcast`, `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers` | uncovered | — | uncovered | uncovered | partly covered |

### `robocode.TurnCompleteCondition`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `TurnCompleteCondition(AdvancedRobot)` | uncovered | — | — | — | — | uncovered |
| `TurnCompleteCondition(AdvancedRobot, int)` | uncovered | — | — | — | — | uncovered |
| `cleanup()` | uncovered | — | — | — | — | uncovered |
| `test()` | uncovered | uncovered | — | — | — | uncovered |

### `robocode.WinEvent`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `WinEvent()` | uncovered | — | — | — | — | uncovered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |

### `robocode._AdvancedRadiansRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getGunHeadingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunTurnRemainingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHeadingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarHeadingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarTurnRemainingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTurnRemainingRadians()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarLeftRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRightRadians(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode._AdvancedRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `endTurn()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunHeadingDegrees()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHeadingDegrees()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getMaxWaitCount()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarHeadingDegrees()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getWaitCount()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunLeftDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnGunRightDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnLeftDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarLeftDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRadarRightDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setTurnRightDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunLeftDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnGunRightDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnLeftDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarLeftDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRadarRightDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `turnRightDegrees(double)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode._Robot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getBattleNum()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunCharge()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getGunImageName()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getLife()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getNumBattles()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRadarImageName()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRobotImageName()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setGunImageName(String)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setInterruptible(boolean)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setRadarImageName(String)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setRobotImageName(String)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode._RobotBase`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `out` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `finalize()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setOut(PrintStream)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setPeer(IBasicRobotPeer)` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `toString()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |

### `robocode.exception.AbortedException`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `AbortedException()` | uncovered | — | — | — | — | uncovered |
| `AbortedException(String)` | uncovered | — | — | — | — | uncovered |

### `robocode.exception.DeathException`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `DeathException()` | uncovered | — | — | — | — | uncovered |
| `DeathException(String)` | uncovered | — | — | — | — | uncovered |

### `robocode.exception.DisabledException`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `DisabledException()` | uncovered | — | — | — | — | uncovered |
| `DisabledException(String)` | uncovered | — | — | — | — | uncovered |

### `robocode.exception.EventInterruptedException`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `EventInterruptedException(int)` | uncovered | — | — | — | — | uncovered |
| `getPriority()` | uncovered | — | — | — | — | uncovered |

### `robocode.exception.RobotException`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RobotException()` | uncovered | — | — | — | — | uncovered |
| `RobotException(String)` | uncovered | — | — | — | — | uncovered |

### `robocode.exception.WinException`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `WinException()` | uncovered | — | — | — | — | uncovered |
| `WinException(String)` | uncovered | — | — | — | — | uncovered |

### `robocode.robocodeGL.EllipseGL`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `EllipseGL()` | uncovered | — | — | — | — | uncovered |
| `EllipseGL(double, double, double, double)` | uncovered | — | — | — | — | uncovered |
| `EllipseGL(double, double, double, double, Color, double)` | uncovered | — | — | — | — | uncovered |
| `draw(GLFunc)` | uncovered | — | — | — | — | uncovered |
| `getStringX()` | uncovered | — | — | — | — | uncovered |
| `getStringY()` | uncovered | — | — | — | — | uncovered |
| `setColor(Color)` | uncovered | — | — | — | — | uncovered |
| `setFilled(boolean)` | uncovered | — | — | — | — | uncovered |
| `setFrame(double, double, double, double)` | uncovered | — | — | — | — | uncovered |
| `setLineWidth(double)` | uncovered | — | — | — | — | uncovered |
| `setLocation(double, double)` | uncovered | — | — | — | — | uncovered |
| `setSize(double, double)` | uncovered | — | — | — | — | uncovered |

### `robocode.robocodeGL.LabelGL`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `LabelGL(String)` | uncovered | — | — | — | — | uncovered |
| `setString(String)` | uncovered | — | — | — | — | uncovered |
| `toString()` | uncovered | — | — | — | — | uncovered |

### `robocode.robocodeGL.LineGL`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `LineGL()` | uncovered | — | — | — | — | uncovered |
| `LineGL(double, double, double, double)` | uncovered | — | — | — | — | uncovered |
| `draw(GLFunc)` | uncovered | — | — | — | — | uncovered |
| `getStringX()` | uncovered | — | — | — | — | uncovered |
| `getStringY()` | uncovered | — | — | — | — | uncovered |
| `setColor(Color)` | uncovered | — | — | — | — | uncovered |
| `setLine(double, double, double, double)` | uncovered | — | — | — | — | uncovered |
| `setWidth(double)` | uncovered | — | — | — | — | uncovered |

### `robocode.robocodeGL.PointGL`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `PointGL()` | uncovered | — | — | — | — | uncovered |
| `draw(GLFunc)` | uncovered | — | — | — | — | uncovered |
| `getStringX()` | uncovered | — | — | — | — | uncovered |
| `getStringY()` | uncovered | — | — | — | — | uncovered |
| `setColor(Color)` | uncovered | — | — | — | — | uncovered |
| `setPosition(double, double)` | uncovered | — | — | — | — | uncovered |
| `setSize(float)` | uncovered | — | — | — | — | uncovered |

### `robocode.robocodeGL.RectangleGL`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RectangleGL()` | uncovered | — | — | — | — | uncovered |
| `RectangleGL(double, double, double, double)` | uncovered | — | — | — | — | uncovered |
| `RectangleGL(double, double, double, double, Color, double)` | uncovered | — | — | — | — | uncovered |
| `draw(GLFunc)` | uncovered | — | — | — | — | uncovered |
| `getStringX()` | uncovered | — | — | — | — | uncovered |
| `getStringY()` | uncovered | — | — | — | — | uncovered |
| `setBounds(double, double, double, double)` | uncovered | — | — | — | — | uncovered |
| `setColor(Color)` | uncovered | — | — | — | — | uncovered |
| `setFilled(boolean)` | uncovered | — | — | — | — | uncovered |
| `setLineWidth(double)` | uncovered | — | — | — | — | uncovered |
| `setLocation(double, double)` | uncovered | — | — | — | — | uncovered |
| `setSize(double, double)` | uncovered | — | — | — | — | uncovered |

### `robocode.robocodeGL.RenderElement`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `RenderElement()` | uncovered | — | — | — | — | uncovered |
| `addLabel(LabelGL)` | uncovered | — | — | — | — | uncovered |
| `draw(GLFunc)` | uncovered | — | — | — | — | uncovered |
| `drawStrings(GLFunc)` | uncovered | — | — | — | — | uncovered |
| `getStringX()` | uncovered | — | — | — | — | uncovered |
| `getStringY()` | uncovered | — | — | — | — | uncovered |
| `init(GLFont)` | uncovered | — | — | — | — | uncovered |
| `isRemoved()` | uncovered | — | — | — | — | uncovered |
| `remove()` | uncovered | — | — | — | — | uncovered |
| `removeLabel(LabelGL)` | uncovered | — | — | — | — | uncovered |

### `robocode.robocodeGL.system.GLRenderer`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `GLRenderer()` | uncovered | — | — | — | — | uncovered |
| `addRenderElement(RenderElement)` | uncovered | — | — | — | — | uncovered |
| `getInstance()` | uncovered | — | — | — | — | uncovered |

### `robocode.robotinterfaces.IAdvancedEvents`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `onCustomEvent(CustomEvent)` | `CustomEventsConformanceTest.testEVT006_IntegrationNegative_RemovedCustomEventDoesNotRepeat`, `CustomEventsConformanceTest.testEVT006_IntegrationPositive_ClassicCustomEventsDispatch` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `onSkippedTurn(SkippedTurnEvent)` | `SkippedTurnsConformanceTest.testEVT008_IntegrationNegative_SkippedTurnsDoNotDuplicateWithoutBound`, `SkippedTurnsConformanceTest.testEVT008_IntegrationPositive_SkippedTurnsReachTheRobot` | uncovered | uncovered | uncovered | `SkippedTurnsConformanceTest.testEVT008_IntegrationNegative_SkippedTurnsDoNotDuplicateWithoutBound`, `SkippedTurnsConformanceTest.testEVT008_IntegrationPositive_SkippedTurnsReachTheRobot` | partly covered |

### `robocode.robotinterfaces.IAdvancedRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getAdvancedEventListener()` | uncovered | — | — | — | — | uncovered |

### `robocode.robotinterfaces.IBasicEvents`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `onBulletHit(BulletHitEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onBulletHitBullet(BulletHitBulletEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onBulletMissed(BulletMissedEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onDeath(DeathEvent)` | `RoundOutcomeEventsConformanceTest.testEVT004_IntegrationNegative_DeathHandlerDoesNotRepeatWithinRounds`, `RoundOutcomeEventsConformanceTest.testEVT004_IntegrationPositive_OwnDeathReachesTheDeathHandler` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `onHitByBullet(HitByBulletEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onHitRobot(HitRobotEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onHitWall(HitWallEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onRobotDeath(RobotDeathEvent)` | `RobotDeathEventsConformanceTest.testEVT014_IntegrationNegative_SurvivorDoesNotReceiveDuplicateDeathNotifications`, `RobotDeathEventsConformanceTest.testEVT014_IntegrationPositive_SurvivorReceivesAnotherRobotsDeath` | uncovered | uncovered | uncovered | uncovered | partly covered |
| `onScannedRobot(ScannedRobotEvent)` | uncovered | uncovered | `EventPriorityConformanceTest.testEVT015_IntegrationNegative_BridgeDoesNotReportAScanClassicDidNotSee`, `EventPriorityConformanceTest.testEVT015_IntegrationPositive_LowerPriorityScanIsSuppressedOnBothEngines` | uncovered | uncovered | partly covered |
| `onStatus(StatusEvent)` | uncovered | `EventListRoutingTest.testEVT005_UnitNegative_ConsumesTicksUpToALateStartStatus`, `EventListRoutingTest.testEVT005_UnitNegative_DeliversOneStatusPerTurnAdvance`, `EventListRoutingTest.testEVT005_UnitPositive_DeliversStartStatusAfterALateFirstTurn`, `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun`, `LateStatusConformanceTest.testEVT020_IntegrationPositive_EveryTurnGivesAStatus`, `LateStatusTest.testEVT019_UnitNegative_GivesNoStatusForATurnBeforeTheFirstCall`, `LateStatusTest.testEVT019_UnitPositive_DeliversALateStatusWithItsOwnState`, `LateStatusTest.testEVT019_UnitPositive_DeliversTheLateStatusAndTheNewOneInOneCall`, `LateStatusTest.testEVT019_UnitPositive_DeliversTheStatusOfATurnThatEndedInAHandler`, `LateStatusTest.testEVT019_UnitPositive_KeepsTheTurnThatInterruptedAHandler`, `TurnBoundaryConformanceTest.testEVT005_IntegrationNegative_StatusDispatchDoesNotEmitMalformedTurn`, `TurnBoundaryConformanceTest.testEVT005_IntegrationPositive_NewTurnStatusUsesCurrentTurn` | uncovered | `InitialStatusConformanceTest.testEVT005_IntegrationPositive_InitialStatusPrecedesRun`, `LateStatusTest.testEVT019_UnitNegative_GivesNoStatusTwiceOrInTheNextRound` | `EventListRoutingTest.testEVT005_UnitNegative_DeliversOnlyTheNewestQueuedTick`, `LateStatusTest.testEVT019_UnitNegative_GivesNoStatusForATurnTheRobotWasTooSlowFor` | partly covered |
| `onWin(WinEvent)` | `RoundOutcomeEventsConformanceTest.testEVT012_IntegrationNegative_WinHandlerDoesNotRepeatWithinRounds`, `RoundOutcomeEventsConformanceTest.testEVT012_IntegrationPositive_WinningARoundReachesTheWinHandler` | uncovered | uncovered | uncovered | uncovered | partly covered |

### `robocode.robotinterfaces.IBasicEvents2`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `onBattleEnded(BattleEndedEvent)` | `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationNegative_RoundCompletionIsNotReportedMoreThanOncePerRound`, `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationPositive_RoundAndBattleCompletionReachTheirHandlers` | uncovered | uncovered | uncovered | uncovered | partly covered |

### `robocode.robotinterfaces.IBasicEvents3`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `onRoundEnded(RoundEndedEvent)` | `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationNegative_RoundCompletionIsNotReportedMoreThanOncePerRound`, `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationPositive_RoundAndBattleCompletionReachTheirHandlers` | uncovered | uncovered | `RoundOutcomeEventsConformanceTest.testEVT011_IntegrationNegative_RoundCompletionIsNotReportedMoreThanOncePerRound` | uncovered | partly covered |

### `robocode.robotinterfaces.IBasicRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getBasicEventListener()` | uncovered | — | — | — | — | uncovered |
| `getRobotRunnable()` | uncovered | — | — | — | — | uncovered |
| `setOut(PrintStream)` | uncovered | — | — | — | — | uncovered |
| `setPeer(IBasicRobotPeer)` | uncovered | — | — | — | — | uncovered |

### `robocode.robotinterfaces.IInteractiveEvents`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `onKeyPressed(KeyEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onKeyReleased(KeyEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onKeyTyped(KeyEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseClicked(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseDragged(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseEntered(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseExited(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseMoved(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMousePressed(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseReleased(MouseEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |
| `onMouseWheelMoved(MouseWheelEvent)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |

### `robocode.robotinterfaces.IInteractiveRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getInteractiveEventListener()` | uncovered | — | — | — | — | uncovered |

### `robocode.robotinterfaces.IPaintEvents`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `onPaint(Graphics2D)` | uncovered | uncovered | uncovered | uncovered | uncovered | uncovered |

### `robocode.robotinterfaces.IPaintRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getPaintEventListener()` | uncovered | — | — | — | — | uncovered |

### `robocode.robotinterfaces.ITeamEvents`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `onMessageReceived(MessageEvent)` | `HeldTeamMessagesTest.peerDeliversANullMessageARobotSendsItself`, `HeldTeamMessagesTest.peerReportsAnUndecodableDroppedMessageAndCarriesOn`, `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers` | `BlockingTeamMessageConformanceTest.testTEAM002_IntegrationPositive_DeliversAtTheNextTurnDuringBlockingCalls`, `HeldTeamMessagesTest.peerDeliversADroppedMessageAtTheTimeClassicQueuedIt`, `HeldTeamMessagesTest.peerDeliversAMessageFromTheStallAtTheNextExecution`, `HeldTeamMessagesTest.peerDeliversDroppedMessagesAtTheCurrentTime`, `HeldTeamMessagesTest.testTEAM002_UnitNegative_PeerAgesADroppedMessageInsideAStatusPriorityHandler`, `HeldTeamMessagesTest.testTEAM002_UnitNegative_PeerDiscardsADroppedMessageClassicWouldHaveAged` | `HeldTeamMessagesTest.peerDeliversADroppedMessageInsideALowerPriorityHandler`, `HeldTeamMessagesTest.peerKeepsArrivalOrderWithAChangedMessagePriority`, `HeldTeamMessagesTest.peerNeverNestsADroppedMessageInsideAHandler`, `TeamSupportConformanceTest.testTEAM002_IntegrationPositive_TeammateMessagesReachIntendedMembers` | uncovered | `HeldTeamMessagesTest.peerDeliversAMessageFromTheStallAtTheNextExecution`, `HeldTeamMessagesTest.peerDeliversTheStalledTurnsMessageAfterTheStall`, `StalledReceiverTeamMessageConformanceTest.testTEAM002_IntegrationPositive_StalledReceiverGetsEveryMessage` | partly covered |

### `robocode.robotinterfaces.ITeamRobot`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `getTeamEventListener()` | uncovered | — | — | — | — | uncovered |

### `robocode.robotinterfaces.peer.IAdvancedRobotPeer`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `addCustomEvent(Condition)` | `AdvancedPeerRoutingTest.testROUTE007_UnitPositive_RemovesTheSameConditionItAdded` | uncovered | — | uncovered | uncovered | partly covered |
| `clearAllEvents()` | `AdvancedPeerRoutingTest.testROUTE007_UnitPositive_RoutesClearAllEvents` | uncovered | — | uncovered | uncovered | partly covered |
| `getAllEvents()` | `AdvancedPeerRoutingTest.testROUTE008_UnitNegative_ReadingEventsDoesNotClearThem`, `EventListRoutingTest.testROUTE008_UnitPositive_MapsPendingTickWithoutStatusSnapshot` | uncovered | — | uncovered | uncovered | partly covered |
| `getBulletHitBulletEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBulletHitEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getBulletMissedEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getDataDirectory()` | `AdvancedPeerRoutingTest.testROUTE008_UnitPositive_ResolvesDataFileInsideTheDataDirectory` | uncovered | — | uncovered | uncovered | partly covered |
| `getDataFile(String)` | `AdvancedPeerRoutingTest.testROUTE008_UnitPositive_ResolvesDataFileInsideTheDataDirectory` | uncovered | — | uncovered | uncovered | partly covered |
| `getDataQuotaAvailable()` | `AdvancedPeerRoutingTest.testROUTE008_UnitPositive_ReportsTheClassicDataQuota` | uncovered | — | uncovered | uncovered | partly covered |
| `getEventPriority(String)` | `EventListRoutingTest.testROUTE007_UnitPositive_ReadsEventPriorityByMappedClass` | uncovered | — | uncovered | uncovered | partly covered |
| `getHitByBulletEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHitRobotEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getHitWallEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getRobotDeathEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getScannedRobotEvents()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getStatusEvents()` | uncovered | `EventListRoutingTest.testEVT005_UnitNegative_HidesLateTickUntilFirstExecute` | — | uncovered | uncovered | partly covered |
| `isAdjustGunForBodyTurn()` | `StandardPeerRoutingTest.testROUTE023_UnitPositive_ReadsEachIndependenceFlagFromItsOwnSource` | uncovered | — | uncovered | uncovered | partly covered |
| `isAdjustRadarForBodyTurn()` | `StandardPeerRoutingTest.testROUTE023_UnitPositive_ReadsEachIndependenceFlagFromItsOwnSource` | uncovered | — | uncovered | uncovered | partly covered |
| `isAdjustRadarForGunTurn()` | `StandardPeerRoutingTest.testROUTE023_UnitPositive_ReadsEachIndependenceFlagFromItsOwnSource` | uncovered | — | uncovered | uncovered | partly covered |
| `removeCustomEvent(Condition)` | `AdvancedPeerRoutingTest.testROUTE007_UnitNegative_RemovingAnUnregisteredConditionIsNotForwarded`, `AdvancedPeerRoutingTest.testROUTE007_UnitPositive_RemovesTheSameConditionItAdded` | uncovered | — | uncovered | uncovered | partly covered |
| `setEventPriority(String, int)` | `AdvancedPeerRoutingTest.testROUTE007_UnitNegative_IgnoresTheUnsupportedPaintEventPriority`, `AdvancedPeerRoutingTest.testROUTE007_UnitPositive_RoutesEventPriorityByMappedClass` | uncovered | — | uncovered | uncovered | partly covered |
| `setInterruptible(boolean)` | `AdvancedPeerRoutingTest.testROUTE007_UnitPositive_RoutesSetInterruptible` | uncovered | — | uncovered | uncovered | partly covered |
| `setMaxTurnRate(double)` | `AdvancedPeerRoutingTest.testROUTE006_UnitPositive_RoutesRateLimits` | uncovered | — | `RoundCommandDefaultsTest.testROUTE016_UnitPositive_NewRoundStartsWithClassicsDefaults` | uncovered | partly covered |
| `setMaxVelocity(double)` | `AdvancedPeerRoutingTest.testROUTE006_UnitPositive_RoutesRateLimits` | uncovered | — | `RoundCommandDefaultsTest.testROUTE016_UnitPositive_NewRoundStartsWithClassicsDefaults` | uncovered | partly covered |
| `setMove(double)` | `AdvancedPeerRoutingTest.testROUTE006_UnitNegative_QueuedCommandsDoNotCompleteTheTurn`, `AdvancedPeerRoutingTest.testROUTE006_UnitNegative_TreatsNaNAsZero`, `AdvancedPeerRoutingTest.testROUTE006_UnitPositive_RoutesEachQueuedCommandToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `setResume()` | `StopResumeTest.testROUTE021_UnitPositive_StopSavesTheOrdersAndResumeBringsThemBack`, `StopResumeTest.testROUTE021_UnitNegative_ASecondResumeChangesNothing` | uncovered | — | `StopResumeTest.testROUTE021_UnitPositive_ResumeBeforeTheFirstStopReplacesTheOrders`, `StopResumeTest.testROUTE021_UnitPositive_TheFirstStopOfARoundSavesNothing` | uncovered | partly covered |
| `setStop(boolean)` | `StopResumeTest.testROUTE021_UnitPositive_StopSavesTheOrdersAndResumeBringsThemBack`, `StopResumeTest.testROUTE021_UnitPositive_ASecondStopSavesOnlyWhenItOverwrites` | uncovered | — | `StopResumeTest.testROUTE021_UnitPositive_TheFirstStopOfARoundSavesNothing` | uncovered | partly covered |
| `setTurnBody(double)` | `AdvancedPeerRoutingTest.testROUTE006_UnitNegative_QueuedCommandsDoNotCompleteTheTurn`, `AdvancedPeerRoutingTest.testROUTE006_UnitNegative_TreatsNaNAsZero`, `AdvancedPeerRoutingTest.testROUTE006_UnitPositive_RoutesEachQueuedCommandToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `setTurnGun(double)` | `AdvancedPeerRoutingTest.testROUTE006_UnitNegative_TreatsNaNAsZero`, `AdvancedPeerRoutingTest.testROUTE006_UnitPositive_RoutesEachQueuedCommandToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `setTurnRadar(double)` | `AdvancedPeerRoutingTest.testROUTE006_UnitNegative_TreatsNaNAsZero`, `AdvancedPeerRoutingTest.testROUTE006_UnitPositive_RoutesEachQueuedCommandToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `waitFor(Condition)` | `AdvancedPeerRoutingTest.testROUTE007_UnitPositive_RoutesWaitForWithACondition` | uncovered | — | uncovered | uncovered | partly covered |

### `robocode.robotinterfaces.peer.IBasicRobotPeer`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `execute()` | `BasicPeerRoutingTest.testROUTE001_UnitPositive_RoutesExecuteAndRescan` | uncovered | — | uncovered | uncovered | partly covered |
| `fire(double)` | `EventListRoutingTest.testROUTE014_UnitPositive_BlockingFireRoutesToTheBotApi`, `EventListRoutingTest.testROUTE014_UnitPositive_IgnoresNaNBlockingFireAndCompletesTurn` | uncovered | — | uncovered | uncovered | partly covered |
| `getBattleFieldHeight()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue` | uncovered | — | uncovered | uncovered | partly covered |
| `getBattleFieldWidth()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue` | uncovered | — | uncovered | uncovered | partly covered |
| `getBodyHeading()` | `BasicPeerRoutingTest.testROUTE001_UnitNegative_ReadingStateIssuesNoCommand`, `BasicPeerRoutingTest.testROUTE004_UnitNegative_DoesNotConfuseBodyGunAndRadarHeadings`, `BasicPeerRoutingTest.testROUTE004_UnitPositive_ConvertsHeadingsIntoTheRobocodeFrame`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_HeadingsAgreeAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `getBodyTurnRemaining()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ConvertsRemainingTurnAmountsWithoutCrossingThem`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_ARightTurnIsPositiveOnBothPaths`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_RemainingTurnsAgreeInSignNotJustMagnitude` | uncovered | — | uncovered | uncovered | partly covered |
| `getCall()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getDistanceRemaining()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ConvertsRemainingTurnAmountsWithoutCrossingThem`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `getEnergy()` | `BasicPeerRoutingTest.testROUTE001_UnitNegative_ReadingStateIssuesNoCommand`, `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | `ShotOfTheTurnTest.testROUTE024_UnitPositive_AShotCountsAtOnce`, `ShotOfTheTurnTest.testROUTE024_UnitPositive_TheNextTurnShowsTheServersNumbers`, `ShotOfTheTurnTest.testROUTE024_UnitPositive_AHandlerOfTheNextTurnSeesTheServersNumbers` | — | `ShotOfTheTurnTest.testROUTE024_UnitNegative_ANewRoundForgetsTheShot` | uncovered | partly covered |
| `getGraphics()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ProvidesGraphicsWithoutCallingTheBotApi` | uncovered | — | uncovered | uncovered | partly covered |
| `getGunCoolingRate()` | `EventListRoutingTest.testROUTE008_UnitPositive_ReadsGunCoolingRate` | uncovered | — | uncovered | uncovered | partly covered |
| `getGunHeading()` | `BasicPeerRoutingTest.testROUTE004_UnitNegative_DoesNotConfuseBodyGunAndRadarHeadings`, `BasicPeerRoutingTest.testROUTE004_UnitPositive_ConvertsHeadingsIntoTheRobocodeFrame`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_HeadingsAgreeAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `getGunHeat()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | `ShotOfTheTurnTest.testROUTE024_UnitPositive_AShotCountsAtOnce`, `ShotOfTheTurnTest.testROUTE024_UnitPositive_TheNextTurnShowsTheServersNumbers`, `ShotOfTheTurnTest.testROUTE024_UnitPositive_AHandlerOfTheNextTurnSeesTheServersNumbers` | — | `ShotOfTheTurnTest.testROUTE024_UnitNegative_ANewRoundForgetsTheShot` | uncovered | partly covered |
| `getGunTurnRemaining()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ConvertsRemainingTurnAmountsWithoutCrossingThem`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_RemainingTurnsAgreeInSignNotJustMagnitude` | uncovered | — | uncovered | uncovered | partly covered |
| `getName()` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_FallsBackWhenNameMapApiIsUnavailable`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ReportsClassicBotName` | uncovered | — | uncovered | uncovered | partly covered |
| `getNumRounds()` | `EventListRoutingTest.testROUTE008_UnitPositive_RebasesRoundNumberingToClassic` | uncovered | — | uncovered | uncovered | partly covered |
| `getNumSentries()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getOthers()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | `LateStatusTest.testEVT019_UnitNegative_CountsDeathsBeforeALateStartOnce`, `LateStatusTest.testEVT019_UnitPositive_ATeamRobotCountsADeathBeforeItIsDispatched`, `LateStatusTest.testEVT019_UnitPositive_EveryRobotLearnsOfADeathAsItArrives`, `LateStatusTest.testEVT019_UnitPositive_TimeAndOthersDoNotWaitForTheStatus`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_OthersStaysAtDeliveredTickUntilNextStatus`, `TeamOthersCountTest.testTEAM004_UnitNegative_TheCountInOnDeathIsRight` | — | uncovered | uncovered | partly covered |
| `getRadarHeading()` | `BasicPeerRoutingTest.testROUTE004_UnitNegative_DoesNotConfuseBodyGunAndRadarHeadings`, `BasicPeerRoutingTest.testROUTE004_UnitPositive_ConvertsHeadingsIntoTheRobocodeFrame`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_HeadingsAgreeAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `getRadarTurnRemaining()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ConvertsRemainingTurnAmountsWithoutCrossingThem`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_RemainingTurnsAgreeInSignNotJustMagnitude` | uncovered | — | uncovered | uncovered | partly covered |
| `getRoundNum()` | `EventListRoutingTest.testROUTE008_UnitPositive_RebasesRoundNumberingToClassic`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_TimeRoundAndSentryStateAgreesAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `getSentryBorderSize()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `getTime()` | `BasicPeerRoutingTest.testROUTE001_UnitNegative_ReadingStateIssuesNoCommand`, `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_MapsFirstTankRoyaleTurnToZeroBasedClassicTime`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_TimeRoundAndSentryStateAgreesAcrossBothPaths` | `EventListRoutingTest.testEVT005_UnitNegative_DeliversOneStatusPerTurnAdvance`, `LateStatusTest.testEVT019_UnitPositive_AHandlerBeforeTheStatusSeesTheNewTime`, `LateStatusTest.testEVT019_UnitPositive_TimeAndOthersDoNotWaitForTheStatus`, `StatusAndPeerAgreementTest.testROUTE012_UnitNegative_TimeStaysAtDeliveredTickUntilNextStatus` | — | uncovered | `EventListRoutingTest.testEVT005_UnitNegative_DeliversOnlyTheNewestQueuedTick` | partly covered |
| `getVelocity()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `getX()` | `BasicPeerRoutingTest.testROUTE001_UnitNegative_ReadingStateIssuesNoCommand`, `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `getY()` | `BasicPeerRoutingTest.testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue`, `StatusAndPeerAgreementTest.testROUTE012_UnitPositive_ScalarStateAgreesAcrossBothPaths` | uncovered | — | uncovered | uncovered | partly covered |
| `move(double)` | `BasicPeerRoutingTest.testROUTE001_UnitPositive_PreservesTurnDirection`, `BasicPeerRoutingTest.testROUTE001_UnitPositive_RoutesBlockingMovementAndTurnsInDegrees` | uncovered | — | uncovered | uncovered | partly covered |
| `rescan()` | `BasicPeerRoutingTest.testROUTE001_UnitPositive_RoutesExecuteAndRescan` | uncovered | — | uncovered | uncovered | partly covered |
| `setBodyColor(Color)` | `BasicPeerRoutingTest.testROUTE003_UnitPositive_RoutesEachColourToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `setBulletColor(Color)` | `BasicPeerRoutingTest.testROUTE003_UnitPositive_RoutesEachColourToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `setCall()` | uncovered | uncovered | — | uncovered | uncovered | uncovered |
| `setDebugProperty(String, String)` | `EventListRoutingTest.testROUTE008_UnitNegative_AcceptsADebugPropertyWithoutRoutingIt` | uncovered | — | uncovered | uncovered | partly covered |
| `setFire(double)` | `BasicPeerRoutingTest.testROUTE014_UnitNegative_DoesNotFireWithoutEnergyForTheSmallestShot`, `BasicPeerRoutingTest.testROUTE014_UnitNegative_FiringTouchesNoMovementCall`, `BasicPeerRoutingTest.testROUTE014_UnitPositive_FiresWithTheEnergyLeft`, `BasicPeerRoutingTest.testROUTE014_UnitPositive_FiresWithinClassicsPowerLimits`, `BasicPeerRoutingTest.testROUTE014_UnitPositive_IgnoresNaNQueuedFire`, `BasicPeerRoutingTest.testROUTE014_UnitPositive_RoutesFiringWithPowerUnchanged` | `ShotOfTheTurnTest.testROUTE024_UnitPositive_ASecondShotInTheTurnIsRefused`, `ShotOfTheTurnTest.testROUTE024_UnitPositive_TheNextTurnShowsTheServersNumbers` | — | uncovered | uncovered | partly covered |
| `setGunColor(Color)` | `BasicPeerRoutingTest.testROUTE003_UnitPositive_RoutesEachColourToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `setRadarColor(Color)` | `BasicPeerRoutingTest.testROUTE003_UnitNegative_SettingOneColourLeavesTheOthersAlone`, `BasicPeerRoutingTest.testROUTE003_UnitPositive_RoutesEachColourToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `setScanColor(Color)` | `BasicPeerRoutingTest.testROUTE003_UnitPositive_RoutesEachColourToItsOwnSetter` | uncovered | — | uncovered | uncovered | partly covered |
| `turnBody(double)` | `BasicPeerRoutingTest.testROUTE001_UnitNegative_DoesNotCrossMovementAndTurnChannels`, `BasicPeerRoutingTest.testROUTE001_UnitPositive_ConvertsAFullCircleRatherThanPassingRadiansThrough`, `BasicPeerRoutingTest.testROUTE001_UnitPositive_PreservesTurnDirection`, `BasicPeerRoutingTest.testROUTE001_UnitPositive_RoutesBlockingMovementAndTurnsInDegrees` | uncovered | — | uncovered | uncovered | partly covered |
| `turnGun(double)` | `BasicPeerRoutingTest.testROUTE001_UnitNegative_DoesNotCrossMovementAndTurnChannels`, `BasicPeerRoutingTest.testROUTE001_UnitPositive_RoutesBlockingMovementAndTurnsInDegrees` | uncovered | — | uncovered | uncovered | partly covered |

### `robocode.robotinterfaces.peer.IJuniorRobotPeer`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `turnAndMove(double, double)` | `TeamAndJuniorPeerRoutingTest.testROUTE010_UnitNegative_DoesNotDropWhatIsLeftOfTheCurve`, `TeamAndJuniorPeerRoutingTest.testROUTE010_UnitNegative_DoesNotLimitTheCurveToANegativeTurnRate`, `TeamAndJuniorPeerRoutingTest.testROUTE010_UnitNegative_DoesNotPassTheAngleThroughAsRadians`, `TeamAndJuniorPeerRoutingTest.testROUTE010_UnitPositive_RoutesTheJuniorTurnAndMove` | uncovered | — | uncovered | uncovered | partly covered |

### `robocode.robotinterfaces.peer.IStandardRobotPeer`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `resume()` | `StopResumeTest.testROUTE021_UnitPositive_TheBlockingFormsTakeOneTurn` | uncovered | — | uncovered | uncovered | partly covered |
| `setAdjustGunForBodyTurn(boolean)` | `StandardPeerRoutingTest.testROUTE023_UnitPositive_PassesTheFlagValueThroughRatherThanAssumingTrue`, `StandardPeerRoutingTest.testROUTE023_UnitPositive_RoutesEachIndependenceFlagToItsOwnSetter` | uncovered | — | `RoundCommandDefaultsTest.testROUTE016_UnitPositive_NewRoundStartsWithClassicsDefaults` | uncovered | partly covered |
| `setAdjustRadarForBodyTurn(boolean)` | `StandardPeerRoutingTest.testROUTE023_UnitNegative_RadarFlagForTheBodyStaysAsTheRobotSetIt`, `StandardPeerRoutingTest.testROUTE023_UnitPositive_RoutesEachIndependenceFlagToItsOwnSetter` | uncovered | — | `RoundCommandDefaultsTest.testROUTE016_UnitPositive_NewRoundForgetsThatTheRobotSetTheRadarFlagForTheBody`, `RoundCommandDefaultsTest.testROUTE016_UnitPositive_NewRoundStartsWithClassicsDefaults` | uncovered | partly covered |
| `setAdjustRadarForGunTurn(boolean)` | `StandardPeerRoutingTest.testROUTE023_UnitNegative_SettingAnIndependenceFlagLeavesUnrelatedOnesAlone`, `StandardPeerRoutingTest.testROUTE023_UnitPositive_RadarFlagForTheGunAlsoSetsTheOneForTheBody`, `StandardPeerRoutingTest.testROUTE023_UnitPositive_RoutesEachIndependenceFlagToItsOwnSetter` | uncovered | — | `RoundCommandDefaultsTest.testROUTE016_UnitPositive_NewRoundStartsWithClassicsDefaults` | uncovered | partly covered |
| `stop(boolean)` | `StopResumeTest.testROUTE021_UnitPositive_TheBlockingFormsTakeOneTurn`, `StopResumeTest.testROUTE021_UnitNegative_AStoppedRobotCanMove` | uncovered | — | uncovered | uncovered | partly covered |
| `turnRadar(double)` | `StandardPeerRoutingTest.testROUTE023_UnitPositive_RoutesRadarTurnInDegrees` | uncovered | — | uncovered | uncovered | partly covered |

### `robocode.robotinterfaces.peer.ITeamRobotPeer`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `broadcastMessage(Serializable)` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_PreservesLegacySerializationFailure`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_BatchesMultipleMessagesInOrder`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_PreservesTheSingleBroadcastCall`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_RetainsOverflowInOrderForTheNextTurn` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_PreservesTheSingleBroadcastCall`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_RetainsOverflowInOrderForTheNextTurn` | — | uncovered | uncovered | partly covered |
| `getMessageEvents()` | `HeldTeamMessagesTest.testROUTE008_UnitPositive_MessageListShowsDroppedMessagesWithoutConsumingThem`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_HidesDirectedMessageFromOtherTeammates`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ExpandsAnOrderedBatchForItsRecipient`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_MapsMessageSenderToClassicName`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_PreservesOrderAcrossSenderBatches`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ReadsMessageEventsFromTheBotApi` | uncovered | — | uncovered | uncovered | partly covered |
| `getTeammates()` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_ReportsAbsentTeammatesAsNull`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_ReportsEmptyTeammateSetAsNull`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_FallsBackToAnonymousTeammateAliases`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ReportsTeammatesAsNames` | uncovered | — | uncovered | uncovered | partly covered |
| `isTeammate(String)` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_TreatsAnUnparseableNameAsNotATeammate`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ChecksTeammateByClassicName`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_ChecksTeammateByNumericId`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_TreatsTheOwnNameAsATeammateWithoutATeam`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_TreatsTheRobotsOwnNameAsATeammate` | uncovered | — | uncovered | uncovered | partly covered |
| `sendMessage(String, Serializable)` | `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitNegative_RefusesAnUnaddressableTeammateName`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_AddressesASingleTeammateByNumericId`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_AddressesTeammateByClassicName`, `TeamAndJuniorPeerRoutingTest.testROUTE009_UnitPositive_BatchesMultipleMessagesInOrder` | uncovered | — | uncovered | uncovered | partly covered |

### `robocode.util.Utils`

| Member | Value | Turn point | Order | Round transitions | Skipped turns | Status |
|---|---|---|---|---|---|---|
| `NEAR_DELTA` | uncovered | — | — | — | — | uncovered |
| `angleToApproximateDirection(double)` | uncovered | — | — | — | — | uncovered |
| `assertEquals(String, Object, Object)` | uncovered | — | — | — | — | uncovered |
| `assertNear(String, double, double)` | uncovered | — | — | — | — | uncovered |
| `assertNotNull(String, Object)` | uncovered | — | — | — | — | uncovered |
| `assertTrue(String, boolean)` | uncovered | — | — | — | — | uncovered |
| `getRandom()` | uncovered | — | — | — | — | uncovered |
| `isNear(double, double)` | uncovered | — | — | — | — | uncovered |
| `normalAbsoluteAngle(double)` | uncovered | — | — | — | — | uncovered |
| `normalAbsoluteAngleDegrees(double)` | uncovered | — | — | — | — | uncovered |
| `normalNearAbsoluteAngle(double)` | uncovered | — | — | — | — | uncovered |
| `normalNearAbsoluteAngleDegrees(double)` | uncovered | — | — | — | — | uncovered |
| `normalRelativeAngle(double)` | uncovered | — | — | — | — | uncovered |
| `normalRelativeAngleDegrees(double)` | uncovered | — | — | — | — | uncovered |
