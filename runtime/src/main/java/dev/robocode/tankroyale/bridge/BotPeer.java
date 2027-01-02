package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.*;
import dev.robocode.tankroyale.botapi.events.*;
import dev.robocode.tankroyale.botapi.events.BulletHitBulletEvent;
import dev.robocode.tankroyale.botapi.events.Condition;
import dev.robocode.tankroyale.botapi.events.CustomEvent;
import dev.robocode.tankroyale.botapi.events.DeathEvent;
import dev.robocode.tankroyale.botapi.events.HitByBulletEvent;
import dev.robocode.tankroyale.botapi.events.RoundEndedEvent;
import dev.robocode.tankroyale.botapi.events.SkippedTurnEvent;
import dev.robocode.tankroyale.bridge.sandbox.DisabledRobot;
import dev.robocode.tankroyale.bridge.sandbox.RobotSandbox;
import robocode.*;
import robocode.robotinterfaces.*;
import robocode.robotinterfaces.peer.IJuniorRobotPeer;
import robocode.robotinterfaces.peer.ITeamRobotPeer;

import java.awt.*;
import java.awt.Color;
import java.io.File;
import java.io.IOException;
import java.io.Serializable;
import java.util.*;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.DoubleSupplier;
import java.util.function.IntToDoubleFunction;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeBearingRad;
import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeHeadingRad;
import static dev.robocode.tankroyale.bridge.ResultsMapper.map;
import static java.lang.Math.toDegrees;
import static java.lang.Math.toRadians;

public final class BotPeer implements ITeamRobotPeer, IJuniorRobotPeer {

    private static final ThreadLocal<BotPeer> CURRENT_ROBOT_PEER = new ThreadLocal<>();
    /** On the thread that runs the robot through a round, that run. */
    private static final ThreadLocal<RoundRun> ROUND_RUN = new ThreadLocal<>();

    /** The robot's run through one round on a thread of its own. */
    private static final class RoundRun {
        /** Whether the round has ended, which ends the robot's endless loop. */
        private volatile boolean ended;
        /** How many of the robot's handlers are running on the thread, one inside another. */
        private int handlers;
    }
    private static final int MESSAGE_EVENT_PRIORITY = 75;
    /** The Bot API calls a turn done when less than this is left of it, in radians. Classic does not. */
    private static final double TURN_ROUNDING = toRadians(1e-5);

    private static final String SKIPPED_TURN_TELEMETRY_PROPERTY =
            "robocode.bridge.skippedTurnTelemetry";
    private static final boolean SKIPPED_TURN_TELEMETRY_ENABLED =
            Boolean.getBoolean(SKIPPED_TURN_TELEMETRY_PROPERTY);
    private static final String SCAN_TELEMETRY_PROPERTY = "robocode.bridge.scanTelemetry";
    private static final boolean SCAN_TELEMETRY_ENABLED = Boolean.getBoolean(SCAN_TELEMETRY_PROPERTY);
    private static final String SCAN_TELEMETRY_ROBOT_CLASS_PROPERTY =
            "robocode.bridge.scanTelemetryRobotClass";
    private static final String SCAN_TELEMETRY_ROBOT_CLASS =
            System.getProperty(SCAN_TELEMETRY_ROBOT_CLASS_PROPERTY, "");
    private static final int MAX_SCAN_TELEMETRY_RECORDS = 16;

    private volatile IBasicRobot robot;
    private volatile IBasicEvents basicEvents;
    private volatile IAdvancedEvents advancedEvents;
    private boolean firstRobotInstanceUsed;

    // Classic drains a robot's energy on its first security violation, which disables it for that round, and drains
    // it every round when the robot's classes cannot be loaded. The bridge cannot set a bot's energy, so a disabled
    // robot stops acting instead: it does not move, turn or fire for the rest of the round.
    private volatile boolean disabledForRound;
    // Whether the robot has set the radar's independence of the body itself in this round
    private volatile boolean radarForBodyTurnSet;
    // The turn in which the body's turn was last taken from the radar
    private int radarBodyTurnTakenTurn = -1;
    private boolean serverVersionChecked;
    private volatile boolean disabledInFirstRound;
    private final boolean disabledEveryRound;

    private final IBot bot;
    private final Set<BulletPeer> firedBullets = Collections.newSetFromMap(new ConcurrentHashMap<>());
    private final Map<Integer, BulletPeer> mappedBullets = new ConcurrentHashMap<>();
    private final ArrivedStates arrivedStates;
    private final Object deferredBulletHitLock = new Object();
    private final Set<BulletPeer> bulletsAwaitingCallerRegistration =
            Collections.newSetFromMap(new IdentityHashMap<>());
    private final List<BulletHitBotEvent> deferredBulletHitEvents = new ArrayList<>();
    private volatile int deliveredEnemyCount = -1;
    /** The turn of the robot's own death in this round, or {@link Integer#MAX_VALUE}. */
    private volatile int ownDeathTurn = Integer.MAX_VALUE;
    /** Whether the robot has been told of its death in this round. */
    private final AtomicBoolean deathHandled = new AtomicBoolean();
    /** The latest turn that showed the robot alive without energy and with enemies left, or -1. */
    private volatile int spentTurn = -1;
    /** The turns of the rounds that have ended. */
    private final AtomicInteger totalTurns = new AtomicInteger();

    /** Whether the robot has stopped and not resumed; as in Classic, each round starts as stopped. */
    private boolean stopped = true;
    private double stoppedDistance;
    private double stoppedTurn;
    private double stoppedGunTurn;
    private double stoppedRadarTurn;
    /** The other bots whose death has reached the robot's event handling. */
    private final Set<Integer> deadOtherBots = ConcurrentHashMap.newKeySet();
    /** The bots that are dead in the robot's own turn, also when the news still waits in the queue. */
    private final Set<Integer> countedDeadBots = ConcurrentHashMap.newKeySet();
    /** Each bot's death by the turn it arrived with, noted on the Bot API's network thread. */
    private final Map<Integer, Integer> arrivedDeaths = new ConcurrentHashMap<>();
    private final Graphics2D graphics2D = new Graphics2DImpl();

    /** The robot's custom conditions in the order it added them. Like Classic it can add the same one more than once. */
    private final List<OncePerTurnCondition> conditions = new CopyOnWriteArrayList<>();
    /** What the robot has set for events that are never sent to it here, by simple class name. */
    private final Map<String, Integer> unusedEventPriorities = new HashMap<>();
    private final AtomicReference<RobotStatus> currentRobotStatus = new AtomicReference<>();

    private volatile boolean initialStatusDispatched;
    private volatile boolean initialStatusCallbackActive;
    // The Tank Royale turn whose state the round's start status was taken from.
    private volatile int initialStatusTurn = 1;
    // Whether the robot has executed in this round; until then Classic has no pending status.
    // True outside a started round so event lists outside run() are unfiltered.
    private volatile boolean roundExecuted = true;
    // The Bot API receives ticks on its WebSocket thread. Classic robot time advances only when the
    // robot executes into the next turn, not on network receipt.
    private volatile long robotTurn = -1;
    /** The turns the robot has executed into whose status has not reached it yet (EVT-019). */
    private final Map<Integer, RobotStatus> owedStatuses = new ConcurrentHashMap<>();
    /** The turn the present call of go() sends, or -1 before the round's first. */
    private volatile int sentTurn = -1;
    /** Whether the turn that call ends in is noted. */
    private volatile boolean enteredTurnNoted;
    /** The Bot API turn a custom condition is being tested for, or -1 outside a test (EVT-017). */
    private volatile int conditionTestTurn = -1;
    /** The robot's run through the present round, or null before the first. */
    private volatile RoundRun roundRun;
    private volatile int suppressScansThroughTurn = -1;
    private boolean hitWallHandlerActive;
    private boolean hitWallHandlerBlocked;
    private boolean suppressScansForBlockedWallHandler;
    private final List<String> skippedTurnTelemetryRecords = SKIPPED_TURN_TELEMETRY_ENABLED
            ? new ArrayList<>() : Collections.emptyList();
    private final Set<String> skippedTurnTelemetryEventRecords = SKIPPED_TURN_TELEMETRY_ENABLED
            ? new HashSet<>() : Collections.emptySet();
    private final AtomicInteger scanTelemetryRecordCount = new AtomicInteger();
    private final List<PendingTeamMessage> pendingTeamMessages = new ArrayList<>();
    private final List<PendingSelfTeamMessage> pendingSelfTeamMessages = new ArrayList<>();
    private final List<MessageEvent> activeSelfTeamMessageEvents = new ArrayList<>();
    private final HeldTeamMessages heldTeamMessages = new HeldTeamMessages();
    private boolean teamMessagesHeld;
    /** Reads the Bot API's queued events without removing old ones; see {@link BotApiTickHook}. */
    private volatile Supplier<? extends Collection<? extends BotEvent>> queuedEvents;
    /**
     * The Bot API's dispatch priority context, so that a message the bridge delivers itself runs as
     * one the queue dispatched, and so does a bullet hit it has held back; see {@link BotApiTickHook}.
     */
    private volatile BotApiTickHook.DispatchContext dispatchContext;
    private BotApiTickHook.HandlerTurns handlerTurns;
    /** Queues the robot's custom events at their own priorities, or null when the Bot API must do it at one. */
    private OwnEvents ownEvents;

    /** Stops the robot's thread; see {@link BotApiTickHook}. */
    private Runnable threadStopper = () -> { };
    /** The Tank Royale turn of the robot's latest execution in this round, or -1 before the first. */
    private volatile int executionTurn = -1;
    /** The messages sent with the one whose handler is the innermost robot callback, or null when it is another. */
    private volatile HeldTeamMessages.Batch handledBatch;

    @SuppressWarnings("unused")
    public BotPeer(IBasicRobot robot, BotInfo botInfo) {
        this(robot, null, botInfo);
    }

    /**
     * Test seam: drives the peer against a supplied {@link IBot} instead of one that connects
     * to a server.
     * <p>
     * Almost everything this class does is route a robot's call to a Bot API call, and that
     * routing is only observable at the boundary between the two. Without a seam it can be
     * checked solely by running a battle, which reports a score minutes later and cannot say
     * which of eighty-odd call sites was wrong.
     * <p>
     * The field was already an interface, so nothing about the production path changes: the
     * public constructor still builds its own {@link BotImpl}.
     */
    BotPeer(IBasicRobot robot, IBot bot) {
        this(robot, bot, null);
    }

    private BotPeer(IBasicRobot robot, IBot suppliedBot, BotInfo botInfo) {
        log("BotPeer");

        this.robot = robot;
        disabledEveryRound = robot instanceof DisabledRobot;
        bot = suppliedBot != null ? suppliedBot : createBotImpl(robot, botInfo);
        arrivedStates = new ArrivedStates(bot);

        robot.setOut(System.out); // Redirect output to "our" System.out, which Tank Royale is overriding

        resolveEventListeners();
        followArrivingTicks();

        init();
    }

    /**
     * Follows the ticks as they arrive, before the Bot API's queue hands them to the robot. Every robot can be a team
     * member and then needs the deaths at once for its count of the others.
     * <p>
     * Classic also keeps a robot's team messages until it next executes, while the Bot API's event queue
     * discards them after two turns, so a team robot records each tick's messages as it arrives
     * and delivers itself those the queue dropped (AN-725).
     */
    private void followArrivingTicks() {
        if (bot instanceof BaseBot) {
            ownEvents = BotApiTickHook.ownEvents((BaseBot) bot, this::dispatchOwnEvent);
            threadStopper = BotApiTickHook.threadStopper((BaseBot) bot);
            handlerTurns = BotApiTickHook.handlerTurns((BaseBot) bot);
            var access = BotApiTickHook.subscribe((BaseBot) bot, this::recordArrived);
            if (access != null) {
                queuedEvents = access.queuedEvents;
                dispatchContext = access.dispatchContext;
                teamMessagesHeld = robot instanceof ITeamEvents;
            }
        }
    }

    private void recordArrived(TickEvent tick) {
        arrivedStates.record(tick);
        for (var event : tick.getEvents()) {
            if (event instanceof DeathEvent) ownDeathTurn = tick.getTurnNumber();
            if (event instanceof BotDeathEvent) {
                arrivedDeaths.putIfAbsent(((BotDeathEvent) event).getVictimId(), tick.getTurnNumber());
            }
        }
        noteSpent(tick);
        if (teamMessagesHeld) heldTeamMessages.recordArrived(tick.getEvents(), queuedEvents);
    }

    /** Only for ticks as they arrive: the robot can still handle an older one when the round ends. */
    private void noteSpent(TickEvent tick) {
        var state = tick.getBotState();
        if (state != null && ownDeathTurn == Integer.MAX_VALUE && state.getEnemyCount() > 0
                && IBotToRobotStatusMapper.toRobocodeEnergy(state.getEnergy()) == 0) {
            spentTurn = tick.getTurnNumber();
        }
    }

    /**
     * Whether the round ended in the given turn because every robot had run out of energy. Classic destroys them all
     * then. Tank Royale ends the round at once, destroys nobody and lets the bot with the highest score win. An enemy
     * is left in no other round that ends with this robot alive.
     */
    private boolean endedWithAllSpent(int lastTurn) {
        return spentTurn == lastTurn;
    }

    /** Test seam: the deaths noted so far, by the turn each arrived with. */
    Map<Integer, Integer> arrivedDeaths() {
        return arrivedDeaths;
    }

    /**
     * A team message the Bot API's queue dispatches; package access lets unit tests drive it. Classic queues every
     * message on its own, so the messages packed behind the first are held while its handler runs, and follow it
     * unless the robot has cleared them or they have grown old by then (TEAM-008).
     */
    void dispatchTeamMessageEvent(TeamMessageEvent teamMessageEvent) {
        int clears = heldTeamMessages.clears();
        int round = heldTeamMessages.rounds();
        int arrived = teamMessageEvent.getTurnNumber();
        heldTeamMessages.markDispatched(teamMessageEvent);
        dispatchHeldTeamMessagesBefore(teamMessageEvent);
        var messages = unpack(teamMessageEvent);
        if (messages.size() == 1 || !teamMessagesHeld || robotTurn() < 0) {
            dispatchMessageEvent(teamMessageEvent);
            return;
        }
        var batch = new HeldTeamMessages.Batch();
        heldTeamMessages.holdFirst(messages.subList(1, messages.size()), null, arrived, batch, clears);
        dispatchByBridge(messages.get(0), arrived, batch);
        if (heldTeamMessages.rounds() == round) {
            dispatchDroppedTeamMessages(teamMessageEvent);
        }
    }

    /**
     * The messages in an event, each as an event of its own. A teammate's bridge packs the messages its robot sent in
     * one turn into one Bot API message (see {@link #flushTeamMessages()}).
     */
    private static List<TeamMessageEvent> unpack(TeamMessageEvent event) {
        if (!(event.getMessage() instanceof TeamMessageBatch)) return List.of(event);
        return ((TeamMessageBatch) event.getMessage()).getMessages().stream()
                .map(message -> new TeamMessageEvent(event.getTurnNumber(), message, event.getSenderId()))
                .collect(Collectors.toList());
    }

    /** Test seam: the dispatch context the peer delivers its own messages in. */
    BotApiTickHook.DispatchContext dispatchContext() {
        return dispatchContext;
    }

    /**
     * Test seam: records a tick's events as if the Bot API had just received the tick. A stub bot
     * has no Bot API queue to read, so its {@code getEvents()} stands in for one.
     */
    void recordArrivedTick(TickEvent tickEvent) {
        if (queuedEvents == null) queuedEvents = bot::getEvents;
        if (dispatchContext == null) dispatchContext = new BotApiTickHook.LocalDispatchContext();
        teamMessagesHeld = true;
        recordArrived(tickEvent);
    }

    private void resolveEventListeners() {
        basicEvents = robot.getBasicEventListener();

        if (robot instanceof IAdvancedRobot) {
            advancedEvents = ((IAdvancedRobot) robot).getAdvancedEventListener();
        } else {
            advancedEvents = new AdvancedEventAdaptor();
        }
    }

    @SuppressWarnings("unused")
    public void start() {
        log("start()");
        bot.start();
    }

    private void init() {
        RobotName.setName(robot instanceof DisabledRobot
                ? ((DisabledRobot) robot).getRobotSimpleName() : robot.getClass().getSimpleName());
        RobotSandbox sandbox = RobotSandbox.get();
        sandbox.setViolationHandler(message -> disabledForRound = true);
        // A robot that broke the sandbox while it was loaded and created is disabled in the first round
        disabledInFirstRound = sandbox.takePendingPunishment();
        setupEventPriorities();
    }

    /** A priority above Classic's highest, that of a win. */
    private static final int ABOVE_EVERY_HANDLER = 101;

    private void setupEventPriorities() {
        setBotEventPriority(robocode.WinEvent.class.getSimpleName(), 100);
        setBotEventPriority(robocode.SkippedTurnEvent.class.getSimpleName(), 100);
        setBotEventPriority(robocode.StatusEvent.class.getSimpleName(), 99);
        setBotEventPriority(robocode.CustomEvent.class.getSimpleName(), 80);
        setBotEventPriority(robocode.MessageEvent.class.getSimpleName(), MESSAGE_EVENT_PRIORITY);
        setBotEventPriority(robocode.RobotDeathEvent.class.getSimpleName(), 70);
        setBotEventPriority(robocode.BulletMissedEvent.class.getSimpleName(), 60);
        setBotEventPriority(robocode.BulletHitBulletEvent.class.getSimpleName(), 55);
        setBotEventPriority(robocode.BulletHitEvent.class.getSimpleName(), 50);
        setBotEventPriority(robocode.HitRobotEvent.class.getSimpleName(), 40);
        setBotEventPriority(robocode.HitWallEvent.class.getSimpleName(), 30);
        setBotEventPriority(robocode.HitByBulletEvent.class.getSimpleName(), 20);
        setBotEventPriority(robocode.ScannedRobotEvent.class.getSimpleName(), 10);
        // The Bot API's death comes first in the queue and holds back the events behind it when its priority is lower than
        // that of a running handler. The bridge gives the robot its own death event instead, last and at Classic's -1.
        setBotEventPriority(robocode.DeathEvent.class.getSimpleName(), ownEvents == null ? -1 : ABOVE_EVERY_HANDLER);
    }

    //-------------------------------------------------------------------------
    // IBasicRobotPeer
    //-------------------------------------------------------------------------

    @Override
    public String getName() {
        log("getName()");
        try {
            var name = TankRoyaleBotNameResolver.getName(bot, bot.getMyId());
            if (name != null) return name;
        } catch (BotException ignored) {
            // Before game setup the Bot API may not yet know this bot's id; classic's local
            // robot name is still available and is the correct fallback at that point.
        }
        return RobotName.getName();
    }

    @Override
    public long getTime() {
        log("getTime()");
        if (initialStatusCallbackActive) return 0;
        if (conditionTestTurn >= 0) return IBotToRobotStatusMapper.toRobocodeTime(conditionTestTurn);
        long turn = robotTurn >= 0 ? robotTurn : bot.getTurnNumber();
        return IBotToRobotStatusMapper.toRobocodeTime(turn);
    }

    @Override
    public double getEnergy() {
        log("getEnergy()");

        // The wrapper turns `while(true)` in the run() method into `while(getEnergy() >= 0)`, and a negative energy ends it
        // when the round has ended. A handler, and any other thread, reads the energy the robot has.
        var run = ROUND_RUN.get();
        if (run != null && run.ended && run.handlers == 0) return -1;
        return IBotToRobotStatusMapper.toRobocodeEnergy(bot.getEnergy() - waitingShot());
    }

    /** Returns the energy for a transformed interface robot running on the current bot thread. */
    public static double getCurrentRobotEnergy() {
        BotPeer peer = CURRENT_ROBOT_PEER.get();
        if (peer == null) {
            throw new IllegalStateException("No robot peer is bound to the current robot thread");
        }
        return peer.getEnergy();
    }

    @Override
    public double getX() {
        log("getX()");
        return bot.getX();
    }

    @Override
    public double getY() {
        log("getY()");
        return bot.getY();
    }

    @Override
    public double getVelocity() {
        log("getVelocity()");
        double speed = bot.getSpeed();
        // Before the first turn the speed is 0, and the Bot API has no energy to tell
        return speed == 0 ? 0 : IBotToRobotStatusMapper.toRobocodeVelocity(speed, bot.getEnergy());
    }

    @Override
    public double getBodyHeading() {
        log("getBodyHeading()");
        return toRobocodeHeadingRad(bot.getDirection());
    }

    @Override
    public double getGunHeading() {
        log("getGunHeading()");
        return toRobocodeHeadingRad(bot.getGunDirection());
    }

    @Override
    public double getRadarHeading() {
        log("getRadarHeading()");
        return toRobocodeHeadingRad(bot.getRadarDirection());
    }

    @Override
    public double getGunHeat() {
        log("getGunHeat()");
        double waitingShot = waitingShot();
        return waitingShot > 0 ? Rules.getGunHeat(waitingShot) : IBotToRobotStatusMapper.toRobocodeGunHeat(bot);
    }

    /**
     * Returns the power of the shot that the server has not fired yet, or 0. Classic counts a shot at once, but the Bot
     * API's energy and gun heat contain it only when the server has fired it. Until then the Bot API keeps the firepower,
     * also over a turn that ended before the shot reached the server. The server does not fire with a hot gun, or when
     * the robot has lost the energy for the shot meanwhile.
     */
    private double waitingShot() {
        double firepower = bot.getFirepower();
        return firepower > 0 && bot.getGunHeat() <= 0 && bot.getEnergy() >= firepower ? firepower : 0;
    }

    @Override
    public double getBattleFieldWidth() {
        log("getBattleFieldWidth()");
        return bot.getArenaWidth();
    }

    @Override
    public double getBattleFieldHeight() {
        log("getBattleFieldHeight()");
        return bot.getArenaHeight();
    }

    @Override
    public int getOthers() {
        log("getOthers()");
        var teammates = bot.getTeammateIds();
        int enemies = deliveredEnemyCount >= 0 ? deliveredEnemyCount : bot.getEnemyCount();
        if (teammates == null) return enemies;
        // Tank Royale counts the living enemies without the living teammates
        return enemies + (int) teammates.stream().filter(id -> !countedDeadBots.contains(id)).count();
    }

    @Override
    public int getNumSentries() { // Not supported
        log("getNumSentries()");
        return 0;
    }

    @Override
    public int getSentryBorderSize() { // Not supported
        log("getSentryBorderSize()");
        return 0;
    }

    @Override
    public int getNumRounds() {
        log("getNumRounds()");
        return bot.getNumberOfRounds();
    }

    @Override
    public int getRoundNum() {
        log("getRoundNum()");
        return bot.getRoundNumber() - 1;
    }

    @Override
    public double getGunCoolingRate() {
        log("getGunCoolingRate()");
        return bot.getGunCoolingRate();
    }

    @Override
    public double getDistanceRemaining() {
        log("getDistanceRemaining()");
        return bot.getDistanceRemaining();
    }

    @Override
    public double getBodyTurnRemaining() {
        log("getBodyTurnRemaining()");
        return -toRadians(bot.getTurnRemaining());
    }

    @Override
    public double getGunTurnRemaining() {
        log("getGunTurnRemaining()");
        return -toRadians(bot.getGunTurnRemaining());
    }

    @Override
    public double getRadarTurnRemaining() {
        log("getRadarTurnRemaining()");
        return -toRadians(bot.getRadarTurnRemaining());
    }

    @Override
    public void execute() {
        dispatchDeferredBulletHitEvents();
        executeRobotTurn();
    }

    /**
     * The round has ended: the robot's thread is asked to stop, and the robot's threads are not counted until the next
     * round starts; package access for unit tests.
     */
    void endRound() {
        RobotSandbox.get().endRobotRound();
        robot.stopThread();
    }

    /**
     * Notes the turn the robot has executed into, the first time it gets control back from the call that sent its last
     * turn: in a handler or when the call returns. Classic gives one status for each such turn and shows its time at
     * once, but the status can wait in the queue behind an older event. The Bot API does not tell which turn it was, and
     * a tick in the queue can also belong to a turn the robot was too slow for.
     */
    private void noteEnteredTurn() {
        if (enteredTurnNoted) return;
        int turn;
        RobotStatus status;
        try {
            turn = bot.getTurnNumber();
            if (turn <= sentTurn) return; // the call has not sent its turn yet
            robotTurn = turn;
            deliveredEnemyCount = bot.getEnemyCount();
            countArrivedDeaths(turn);
            status = IBotToRobotStatusMapper.map(bot, IBotToRobotStatusMapper.toRobocodeTime(turn), getOthers());
        } catch (BotException noCurrentTick) {
            return; // the round is over
        }
        enteredTurnNoted = true;
        currentRobotStatus.set(status);
        owedStatuses.keySet().removeIf(owed -> owed < turn - 2); // the Bot API's queue has dropped their ticks
        owedStatuses.put(turn, status);
    }

    private void countArrivedDeaths(int turn) {
        arrivedDeaths.forEach((victimId, deathTurn) -> {
            if (deathTurn <= turn) countedDeadBots.add(victimId);
        });
    }

    /** Marks the start of the robot's run() in a round; package access lets unit tests drive it. */
    void beginRoundRun() {
        roundExecuted = false;
        robotTurn = -1;
        owedStatuses.clear();
        sentTurn = -1;
        enteredTurnNoted = true; // the initial status stands for every turn before the first call
        disabledForRound = disabledInFirstRound;
        disabledInFirstRound = false;
        warnAboutOldServer();
        resetCommandsForRound();
    }

    /** The present thread begins to run the robot through a round; package access for unit tests. */
    void beginRoundThread() {
        var run = new RoundRun();
        ROUND_RUN.set(run);
        roundRun = run;
    }

    private void warnAboutOldServer() {
        if (serverVersionChecked) return;
        serverVersionChecked = true;
        String version;
        try {
            version = bot.getVersion();
        } catch (RuntimeException noHandshake) {
            return;
        }
        if (ServerVersion.isTooOld(version)) {
            System.out.println("SYSTEM: This server is Tank Royale " + version + ", but this version of the bridge needs"
                    + " Tank Royale " + ServerVersion.MINIMUM + " or later. The robot will not play as it does in Classic Robocode.");
        }
    }

    // Classic gives a robot fresh commands each round, where only its colors are kept. The Bot API's bot lives through
    // the whole battle and keeps its flags and limits.
    private void resetCommandsForRound() {
        stopped = true; // what was saved in an earlier round is kept
        radarForBodyTurnSet = false;
        radarBodyTurnTakenTurn = -1;
        bot.setAdjustGunForBodyTurn(false);
        bot.setAdjustRadarForBodyTurn(false);
        bot.setAdjustRadarForGunTurn(false);
        applyFireAssist();
        bot.setMaxTurnRate(Rules.MAX_TURN_RATE);
        bot.setMaxSpeed(Rules.MAX_VELOCITY);
    }

    // Classic helps only a robot that is not advanced to hit what it scans, whatever its flags. The Bot API helps every
    // bot until it makes the radar independent of the gun, so this must follow every change of that flag.
    private void applyFireAssist() {
        bot.setFireAssist(!(robot instanceof IAdvancedRobot));
    }

    /** Whether the robot is disabled, so it does not act for the rest of the round; package access for unit tests. */
    boolean isDisabled() {
        return disabledEveryRound || disabledForRound;
    }

    // A disabled robot stands still: every distance and angle it has left is cleared before each turn is sent
    private void stopActing() {
        bot.setForward(0);
        bot.setTurnRight(0);
        bot.setTurnGunRight(0);
        bot.setTurnRadarRight(0);
    }

    // Classic cancels a robot's move and body turn when its energy runs out. The Bot API cancels everything, but only at
    // exactly zero, so with a remainder the server counts as none a blocking turn would wait for a turn that never comes.
    private boolean hasNoEnergy() {
        try {
            return IBotToRobotStatusMapper.toRobocodeEnergy(bot.getEnergy()) == 0;
        } catch (RuntimeException noCurrentTick) {
            return false;
        }
    }

    // A disabled robot's blocking move or turn does not start: it spends one turn standing still instead, so a
    // robot that goes on calling ahead() or turnRight() after its violation still lets the battle go on
    private boolean standStillIfDisabled() {
        if (!isDisabled()) {
            return false;
        }
        executeRobotTurn();
        return true;
    }

    /**
     * Prepares every turn the bot sends through go(), which the Bot API's blocking calls also use; package access
     * lets unit tests drive it without a server.
     */
    void prepareTurnSentByGo() {
        dispatchDeferredBulletHitEvents();
        // Blocking Bot API calls advance turns internally. Flush here so messages
        // queued by the robot or an event handler reach the very next turn too.
        flushTeamMessages();
        roundExecuted = true;
        // A blocking call advances turns through go() without returning to execute(), so the
        // robot's execution and the delivery of dropped team messages are noted here too.
        beginExecution();
        // Classic counts the robot's threads as each turn begins, blocking calls' turns included
        RobotSandbox.get().checkThreadCount();
        // The Bot API's blocking calls send their turns here, so a robot disabled by a violation in an event
        // handler during a blocking move stands still too: the cleared move ends after this turn
        if (isDisabled() || hasNoEnergy()) {
            stopActing();
        } else {
            takeBodyTurnFromRadar();
        }
    }

    // As Classic: a radar that is independent of the body, but follows a gun that is too, loses the body's turn from the
    // turn it has left. The robot can read that, and it stays lost.
    private void takeBodyTurnFromRadar() {
        if (!bot.isAdjustGunForBodyTurn() || !bot.isAdjustRadarForBodyTurn() || bot.isAdjustRadarForGunTurn()) return;
        double remaining = bot.getRadarTurnRemaining();
        if (Double.isInfinite(remaining)) return;
        int turn;
        double bodyTurn;
        try {
            turn = bot.getTurnNumber();
            bodyTurn = RadarBodyTurn.bodyTurn(bot.getTurnRate(), bot.getSpeed());
        } catch (RuntimeException noCurrentTick) {
            return; // the server turns nothing before the first tick
        }
        if (turn == radarBodyTurnTakenTurn) return; // the Bot API sends only one intent in a turn
        radarBodyTurnTakenTurn = turn;
        if (bodyTurn != 0) {
            bot.setTurnRadarLeft(remaining - bodyTurn);
        }
    }

    /**
     * Sends a turn with the Bot API's {@code go}, around which the peer does its own part. A turn sent by the handler
     * of a message that came packed with others makes the ones behind it older, but not a turn sent by the handler of
     * another event that runs meanwhile. Package access lets unit tests drive it without a server.
     */
    void sendTurn(Runnable go) {
        var context = dispatchContext;
        var batch = context == null || context.currentPriority() <= messagePriority() ? handledBatch : null;
        prepareTurnSentByGo();
        noteEnteredTurn(); // a handler that goes on in the turn the call around it has ended in
        dieBeforeWaiting();
        int outerSentTurn = sentTurn;
        boolean outerEnteredTurnNoted = enteredTurnNoted;
        sentTurn = currentTurnOr(outerSentTurn);
        enteredTurnNoted = false;
        try {
            go.run();
        } finally {
            noteEnteredTurn(); // also when the handler is interrupted
            sentTurn = outerSentTurn;
            enteredTurnNoted = outerEnteredTurnNoted;
        }
        if (hasNoEnergy()) {
            stopActing(); // before the blocking call sees what it has left
        }
        if (batch != null) batch.turnSent();
        endBlockingCall();
    }

    /**
     * Takes a turn for a handler as Classic does: first the turn, then the events. The Bot API's {@code go()} begins with
     * the events that wait, so one of them could interrupt the handler before it has taken its turn. Classic also drops
     * the events that are two turns old by then. The Bot API's report of a bullet the robot has fired is no event in
     * Classic, so it is not dropped but taken in at once: without it the bridge does not know whose bullet hits later.
     * Returns false, without doing anything, when no handler is running and on another thread than the robot's.
     * Package access lets unit tests drive it.
     */
    boolean takeTurnInHandler() {
        var turns = handlerTurns;
        int turn = currentTurnOr(-1);
        if (turns == null || turn < 0 || !turns.isHandlerRunning() || !turns.isRobotsThread()) return false;
        for (var fired : turns.takeFiredBullets()) {
            try {
                registerFiredBullet(fired.getBullet());
            } catch (BotException unknown) {
                unknown.printStackTrace(); // as the Bot API does when it hands over the report
            }
        }
        List<BotEvent> dropped = new ArrayList<>(turns.dropOldEvents(turn));
        synchronized (deferredBulletHitLock) {
            deferredBulletHitEvents.removeIf(hit -> hit.getTurnNumber() < turn && dropped.add(hit));
        }
        dropped.forEach(this::endBullet);
        turns.take(turn);
        return true;
    }

    /** Ends the robot's bullet of an event the robot does not get. Classic updates a bullet apart from its event. */
    private void endBullet(BotEvent event) {
        if (event instanceof BulletHitBotEvent) {
            var hit = (BulletHitBotEvent) event;
            resolveOwnBullet(hit.getBullet(), TankRoyaleBotNameResolver.getNameOrAlias(bot, hit.getVictimId()));
        } else if (event instanceof BulletHitWallEvent) {
            resolveOwnBullet(((BulletHitWallEvent) event).getBullet(), null);
        } else if (event instanceof BulletHitBulletEvent) {
            resolveOwnBullet(((BulletHitBulletEvent) event).getBullet(), null);
            resolveOwnBullet(((BulletHitBulletEvent) event).getHitBullet(), null);
        }
    }

    private int currentTurnOr(int noTurn) {
        try {
            return bot.getTurnNumber();
        } catch (BotException noCurrentTick) {
            return noTurn;
        }
    }

    private void executeRobotTurn() {
        log("execute()");
        roundExecuted = true;
        beginExecution();
        RobotSandbox.get().checkThreadCount();
        if (isDisabled() || hasNoEnergy()) {
            stopActing();
        }
        bot.go();
        endBlockingCall();
        dispatchPendingSelfTeamMessages(robotTurn);
    }

    /**
     * The robot executes: the Bot API is about to dispatch the events of the current tick. Classic
     * queues a robot's team messages at each execution, stamped with the robot's time, before it
     * processes its events, so every held message that arrived by this tick is stamped with it, and
     * this turn becomes the robot's clock for aging them. Package access lets unit tests drive it.
     */
    void beginExecution() {
        if (!teamMessagesHeld) return;
        int turn;
        try {
            turn = bot.getTurnNumber();
        } catch (RuntimeException noCurrentTick) {
            return; // Before the first tick nothing can be held.
        }
        if (executionTurn >= 0 && isBelowMessagePriority()) heldTeamMessages.keepLoaded(executionTurn, turn);
        executionTurn = turn;
        heldTeamMessages.markLoaded(turn);
    }

    /**
     * A blocking call has returned. A robot that skipped turns resumes here, so dropped team
     * messages are delivered here too, unless the call was made inside a handler of message priority
     * or higher, where Classic delivers none. Package access lets unit tests drive it.
     */
    void endBlockingCall() {
        if (isBelowMessagePriority()) {
            dispatchDroppedTeamMessages();
        }
    }

    /**
     * The robot's own clock, which Classic measures event age against: the turn of its latest
     * execution, which stays put while the robot is stalled however many ticks arrive meanwhile,
     * or -1 before its first execution in the round, when Classic has queued no team message yet.
     */
    private int robotTurn() {
        return executionTurn;
    }

    /**
     * Whether a message may be delivered after a blocking call: Classic delivers none inside a
     * handler of the same or higher priority, while one of lower priority lets it through.
     */
    private boolean isBelowMessagePriority() {
        var context = dispatchContext;
        return context == null || context.currentPriority() < messagePriority();
    }

    /** The priority of a team message, which a robot may have changed with {@code setEventPriority}. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private int messagePriority() {
        return bot.getEventPriority((Class) TeamMessageEvent.class);
    }

    /**
     * Runs the handler of a message the bridge delivers itself as the queue runs the handler of one
     * it dispatches, so that a blocking call inside it lets through no event of the same or lower
     * priority. Without the Bot API's dispatch context it runs the handler as before.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void dispatchAsQueuedMessage(TeamMessageEvent message, robocode.MessageEvent event,
                                         HeldTeamMessages.Batch batch) {
        Runnable handler = () -> dispatchRobotCallback(batch, () -> ((ITeamEvents) robot).onMessageReceived(event));
        var context = dispatchContext;
        if (context == null) {
            handler.run();
        } else {
            context.runAs(message, messagePriority(), handler);
        }
    }

    /** Turn-boundary transport; package access lets unit tests drive it without a server. */
    void flushTeamMessages() {
        List<PendingTeamMessage> pending;
        synchronized (pendingTeamMessages) {
            if (pendingTeamMessages.isEmpty()) return;
            int messageCount = Math.min(
                    pendingTeamMessages.size(), Constants.MAX_LOGICAL_TEAM_MESSAGES_PER_TURN);
            pending = new ArrayList<>(pendingTeamMessages.subList(0, messageCount));
            pendingTeamMessages.subList(0, messageCount).clear();
        }
        if (pending.size() == 1) {
            sendTeamMessage(pending.get(0));
            return;
        }
        broadcastPendingTeamMessageBatch(pending);
    }

    private void broadcastPendingTeamMessageBatch(List<PendingTeamMessage> pending) {
        try {
            bot.broadcastTeamMessageBatch(pending.stream()
                    .map(message -> message.batchMessage)
                    .collect(Collectors.toList()));
        } catch (IllegalArgumentException exception) {
            String message = exception.getMessage();
            if (message == null || !message.startsWith("The team message is larger than the limit of ")) {
                throw exception;
            }

            // The Bot API caps each encoded packet at 48 KiB. Split only that failure, retaining
            // classic message order and routing; per-turn limits and other validation still apply.
            if (pending.size() == 1) {
                sendTeamMessage(pending.get(0));
                return;
            }
            int midpoint = pending.size() / 2;
            broadcastPendingTeamMessageBatch(pending.subList(0, midpoint));
            broadcastPendingTeamMessageBatch(pending.subList(midpoint, pending.size()));
        }
    }

    private void sendTeamMessage(PendingTeamMessage message) {
        if (message.recipientId == null) {
            bot.broadcastTeamMessage(message.transportMessage);
        } else {
            bot.sendTeamMessage(message.recipientId, message.transportMessage);
        }
    }

    void dispatchStatusEvent(TickEvent tickEvent) {
        log("-> onStatus");

        countDeaths(tickEvent);
        noteEnteredTurn();
        if (tickEvent.getTurnNumber() >= robotTurn) { // a late tick does not turn the time back
            robotTurn = tickEvent.getTurnNumber();
            if (tickEvent.getBotState() != null) {
                deliveredEnemyCount = tickEvent.getBotState().getEnemyCount();
            }
        }

        // Update fired bullets
        firedBullets.forEach(bulletPeer -> {
            Optional<BulletState> bulletStateOpt = tickEvent.getBulletStates().stream().filter(
                    bulletState -> bulletPeer.getBulletId() == bulletState.getBulletId()).findFirst();

            bulletStateOpt.ifPresent(bulletState ->
                    bulletPeer.setPosition(bulletState.getX(), bulletState.getY()));
        });

        // Classic has already delivered the start status before run(). Tank Royale retains the
        // ticks up to the one it was taken from until execute(), so consume their callbacks here.
        if (initialStatusDispatched && tickEvent.getTurnNumber() <= initialStatusTurn) {
            return;
        }

        // Classic creates one StatusEvent per execute, for the turn the robot executes into, so the tick of
        // a turn the robot was too slow for reaches no onStatus.
        RobotStatus owed = owedStatuses.remove(tickEvent.getTurnNumber());
        if (owed == null) {
            return;
        }
        dispatchStatusCallback(owed, false);
    }

    /** Counts the deaths in a tick the robot gets, for a bot whose ticks the bridge does not see arrive. */
    private void countDeaths(TickEvent tickEvent) {
        for (var event : tickEvent.getEvents()) {
            if (event instanceof DeathEvent) ownDeathTurn = tickEvent.getTurnNumber();
            if (event instanceof BotDeathEvent) {
                var victimId = ((BotDeathEvent) event).getVictimId();
                if (victimId != bot.getMyId()) {
                    deadOtherBots.add(victimId);
                    countedDeadBots.add(victimId);
                }
            }
        }
    }

    void dispatchInitialStatusEvent() {
        if (initialStatusDispatched) {
            return;
        }

        // The first Tank Royale tick supplies the complete state needed for Classic's start
        // StatusEvent. Deliver it before the robot's run() and mark it consumed before invoking
        // user code, which may inspect the pending event list or block on execute(). Classic
        // always delivers it, so it is delivered even when the robot's first turn ran out
        // before run() started and a later tick is already current.
        initialStatusDispatched = true;
        initialStatusTurn = bot.getTurnNumber();
        robotTurn = initialStatusTurn;
        deliveredEnemyCount = bot.getEnemyCount();
        countArrivedDeaths(initialStatusTurn);
        RobotStatus robotStatus = IBotToRobotStatusMapper.map(bot, 0, getOthers());
        currentRobotStatus.set(robotStatus);
        dispatchStatusCallback(robotStatus, true);
    }

    private void dispatchStatusCallback(RobotStatus robotStatus, boolean initial) {
        var robocodeEvent = StatusEventMapper.map(robotStatus);
        boolean previousInitialStatusCallback = initialStatusCallbackActive;
        initialStatusCallbackActive = initial;
        try {
            dispatchRobotCallback(() -> basicEvents.onStatus(robocodeEvent));
        } finally {
            initialStatusCallbackActive = previousInitialStatusCallback;
        }
    }

    /** A scan the Bot API dispatches; package access lets unit tests drive it. */
    void dispatchScannedRobotEvent(BotEvent botEvent) {
        dispatchHeldTeamMessagesBefore(botEvent);
        log("-> onScannedRobot");
        var scannedBotEvent = (ScannedBotEvent) botEvent;
        if (shouldSuppressScannedEvent(scannedBotEvent)) {
            return;
        }
        var scannedRobotEvent = ScannedRobotEventMapper.map(scannedBotEvent, bot);
        if (SCAN_TELEMETRY_ENABLED
                && (SCAN_TELEMETRY_ROBOT_CLASS.isEmpty()
                || SCAN_TELEMETRY_ROBOT_CLASS.equals(robot.getClass().getName()))
                && scanTelemetryRecordCount.getAndIncrement() < MAX_SCAN_TELEMETRY_RECORDS) {
            System.out.println("BRIDGE_SCAN_EVENT botId=" + bot.getMyId()
                    + " eventTurn=" + scannedBotEvent.getTurnNumber()
                    + " eventTime=" + scannedRobotEvent.getTime()
                    + " peerTime=" + getTime()
                    + " targetBotId=" + scannedBotEvent.getScannedBotId());
        }
        dispatchRobotCallback(() -> basicEvents.onScannedRobot(scannedRobotEvent));
    }

    /**
     * Classic drops scans after their target dies and expires lower-priority scans while a
     * higher-priority wall handler is blocked on a radar turn. The Bot API queue can retain
     * those events, so the bridge discards the stale scans here.
     */
    boolean shouldSuppressScannedEvent(ScannedBotEvent scannedBotEvent) {
        if (hitWallHandlerActive && hitWallHandlerBlocked && suppressScansForBlockedWallHandler) {
            return true;
        }
        if (deadOtherBots.contains(scannedBotEvent.getScannedBotId())) {
            return true;
        }
        int throughTurn = suppressScansThroughTurn;
        if (throughTurn < 0) {
            return false;
        }
        if (scannedBotEvent.getTurnNumber() <= throughTurn) {
            return true;
        }
        suppressScansThroughTurn = -1;
        return false;
    }

    /** A bullet event the Bot API dispatches; package access lets unit tests drive it. */
    void dispatchBulletMissedEvent(BotEvent botEvent) {
        dispatchHeldTeamMessagesBefore(botEvent);
        log("-> onBulletMissed");
        var bulletHitWallEvent = (BulletHitWallEvent) botEvent;
        Bullet bullet = BulletMapper.map(bulletHitWallEvent.getBullet(), null, bot, this::resolveOwnBullet);
        var robocodeEvent = new robocode.BulletMissedEvent(bullet);
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(bulletHitWallEvent.getTurnNumber()));
        dispatchRobotCallback(() -> basicEvents.onBulletMissed(robocodeEvent));
    }

    /** A bullet event the Bot API dispatches; package access lets unit tests drive it. */
    void dispatchBulletHitEvent(BotEvent botEvent) {
        var bulletHitBotEvent = (BulletHitBotEvent) botEvent;
        synchronized (deferredBulletHitLock) {
            if (isAwaitingCaller(bulletHitBotEvent)) {
                deferredBulletHitEvents.add(bulletHitBotEvent);
                return;
            }
        }
        dispatchBulletHitEventNow(bulletHitBotEvent);
    }

    /** Whether the fire() that shot this bullet has not returned it yet; called with the lock held. */
    private boolean isAwaitingCaller(BulletHitBotEvent event) {
        var bullet = mappedBullets.get(event.getBullet().getBulletId());
        return bullet != null && bulletsAwaitingCallerRegistration.contains(bullet);
    }

    /** Delivers the hits that came while fire() was still about to return their bullet, before the robot's next turn. */
    private void dispatchDeferredBulletHitEvents() {
        for (var event = nextDeferredBulletHit(); event != null; event = nextDeferredBulletHit()) {
            var hit = event;
            var context = dispatchContext;
            if (context == null) {
                dispatchBulletHitEventNow(hit);
            } else {
                context.runAs(hit, bulletHitPriority(), () -> dispatchBulletHitEventNow(hit));
            }
        }
    }

    /** Takes one hit that need not wait: its bullet has been returned, and no handler of its priority or above runs. */
    private BulletHitBotEvent nextDeferredBulletHit() {
        synchronized (deferredBulletHitLock) {
            if (deferredBulletHitEvents.isEmpty()) return null;
            var context = dispatchContext;
            if (context != null && context.currentPriority() >= bulletHitPriority()) return null;
            for (var event : deferredBulletHitEvents) {
                if (isAwaitingCaller(event)) continue;
                deferredBulletHitEvents.remove(event);
                return event;
            }
            return null;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private int bulletHitPriority() {
        return bot.getEventPriority((Class) BulletHitBotEvent.class);
    }

    private void dispatchBulletHitEventNow(BulletHitBotEvent bulletHitBotEvent) {
        dispatchHeldTeamMessagesBefore(bulletHitBotEvent);
        log("-> onBulletHit");
        var bulletState = bulletHitBotEvent.getBullet();
        var victimName = TankRoyaleBotNameResolver.getNameOrAlias(bot, bulletHitBotEvent.getVictimId());
        var bullet = BulletMapper.map(bulletState, victimName, bot, this::resolveOwnBullet);

        var robocodeEvent = new robocode.BulletHitEvent(victimName,
                IBotToRobotStatusMapper.toRobocodeEnergy(bulletHitBotEvent.getEnergy()), bullet);
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(bulletHitBotEvent.getTurnNumber()));
        dispatchRobotCallback(() -> basicEvents.onBulletHit(robocodeEvent));
    }

    /** A bullet event the Bot API dispatches; package access lets unit tests drive it. */
    void dispatchHitByBulletEvent(BotEvent botEvent) {
        dispatchHeldTeamMessagesBefore(botEvent);
        log("-> onHitByBullet");
        var hitByBulletEvent = (HitByBulletEvent) botEvent;
        BulletState bullet = hitByBulletEvent.getBullet();
        double bearing = HitByBulletEventMapper.bearing(hitByBulletEvent, arrivedStates);
        var robocodeEvent = new robocode.HitByBulletEvent(
                bearing, BulletMapper.map(bullet, TankRoyaleBotNameResolver.getNameOrAlias(bot, bot.getMyId()), bot, this::resolveOwnBullet));
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(hitByBulletEvent.getTurnNumber()));
        dispatchRobotCallback(() -> basicEvents.onHitByBullet(robocodeEvent));
    }

    /** A wall event the Bot API dispatches; package access lets unit tests drive it. */
    void dispatchHitWallEvent(BotEvent botEvent) {
        dispatchHeldTeamMessagesBefore(botEvent);
        log("-> onHitWall");
        var hitWallEvent = (dev.robocode.tankroyale.botapi.events.HitWallEvent) botEvent;
        hitWallHandlerActive = true;
        hitWallHandlerBlocked = false;
        suppressScansForBlockedWallHandler = scansHaveLowerPriorityThanWall();
        try {
            var robocodeEvent = new robocode.HitWallEvent(HitWallEventMapper.bearing(hitWallEvent, bot, arrivedStates));
            robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(hitWallEvent.getTurnNumber()));
            dispatchRobotCallback(() -> basicEvents.onHitWall(robocodeEvent));
        } finally {
            if (hitWallHandlerBlocked && suppressScansForBlockedWallHandler) {
                suppressScansThroughTurn = bot.getTurnNumber();
            }
            hitWallHandlerActive = false;
            hitWallHandlerBlocked = false;
            suppressScansForBlockedWallHandler = false;
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private boolean scansHaveLowerPriorityThanWall() {
        return bot.getEventPriority((Class) ScannedBotEvent.class)
                < bot.getEventPriority((Class) dev.robocode.tankroyale.botapi.events.HitWallEvent.class);
    }

    void dispatchHitRobotEvent(BotEvent botEvent) {
        dispatchHeldTeamMessagesBefore(botEvent);
        log("-> onHitRobot");

        var hitBotEvent = (HitBotEvent) botEvent;

        double bearing = toRobocodeBearingRad(bot.bearingTo(hitBotEvent.getX(), hitBotEvent.getY()));
        var robocodeEvent = new robocode.HitRobotEvent(
                TankRoyaleBotNameResolver.getNameOrAlias(bot, hitBotEvent.getVictimId()), bearing,
                IBotToRobotStatusMapper.toRobocodeEnergy(hitBotEvent.getEnergy()), hitBotEvent.isRammed()
        );
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(hitBotEvent.getTurnNumber()));
        dispatchRobotCallback(() -> basicEvents.onHitRobot(robocodeEvent));
    }

    private void dispatchRobotDeathEvent(BotDeathEvent botDeathEvent) {
        dispatchHeldTeamMessagesBefore(botDeathEvent);
        log("-> onRobotDeath");
        if (botDeathEvent.getVictimId() != bot.getMyId()) {
            deadOtherBots.add(botDeathEvent.getVictimId());
            countedDeadBots.add(botDeathEvent.getVictimId());
        }
        var robocodeEvent = new robocode.RobotDeathEvent(TankRoyaleBotNameResolver.getNameOrAlias(bot, botDeathEvent.getVictimId()));
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(botDeathEvent.getTurnNumber()));
        dispatchRobotCallback(() -> basicEvents.onRobotDeath(robocodeEvent));
    }

    void dispatchSkippedTurnEvent(BotEvent botEvent) {
        log("-> onSkippedTurn");
        var skippedTurnEvent = (SkippedTurnEvent) botEvent;
        if (SKIPPED_TURN_TELEMETRY_ENABLED) {
            String record = "BRIDGE_SKIPPED_TURN botId=" + bot.getMyId()
                    + " round=" + bot.getRoundNumber()
                    + " turn=" + skippedTurnEvent.getTurnNumber();
            if (skippedTurnTelemetryEventRecords.add(record)) {
                skippedTurnTelemetryRecords.add(record);
            }
        }
        var robocodeEvent = new robocode.SkippedTurnEvent(skippedTurnEvent.getTurnNumber());
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(skippedTurnEvent.getTurnNumber()));
        dispatchRobotCallback(() -> advancedEvents.onSkippedTurn(robocodeEvent));
    }

    private void flushSkippedTurnTelemetry() {
        if (SKIPPED_TURN_TELEMETRY_ENABLED) {
            for (String record : skippedTurnTelemetryRecords) {
                System.out.println(record);
            }
            System.out.println("BRIDGE_SKIPPED_TURN_TELEMETRY_COMPLETE botId=" + bot.getMyId()
                    + " eventCount=" + skippedTurnTelemetryEventRecords.size());
            skippedTurnTelemetryRecords.clear();
            skippedTurnTelemetryEventRecords.clear();
        }
    }

    /**
     * The Bot API hands over the robot's death ahead of the turn's other events. Classic handles it after them, so it
     * goes to the end of the queue; package access lets unit tests drive it.
     */
    void receiveDeathEvent(DeathEvent deathEvent) {
        if (ownEvents == null) {
            dispatchDeathEvent(deathEvent);
        } else {
            ownDeathTurn = deathEvent.getTurnNumber();
            ownEvents.queue(new OwnDeathEvent(ownDeathTurn));
        }
    }

    /**
     * A destroyed robot is about to wait for a turn that does not come. Classic ends the handler it is in, drops the
     * other events and team messages, and calls {@code onDeath}.
     */
    private void dieBeforeWaiting() {
        int deathTurn = ownDeathTurn;
        if (robotTurn >= deathTurn) die(deathTurn);
    }

    void dispatchDeathEvent(BotEvent botEvent) {
        ownDeathTurn = botEvent.getTurnNumber();
        dispatchHeldTeamMessagesBefore(botEvent);
        die(ownDeathTurn);
    }

    /** Tells the robot of its death, once in a round. From then on it gets no more events of the round. */
    private void die(int turn) {
        if (!deathHandled.compareAndSet(false, true)) return;
        log("-> onDeath");
        var robocodeEvent = new robocode.DeathEvent();
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(turn));
        runRobotCallback(null, () -> basicEvents.onDeath(robocodeEvent));
    }

    /**
     * The end of the round; package access lets unit tests drive it. The Bot API tells of it on its own thread and stops
     * the robot's thread afterwards. Classic runs all of the robot's code on one thread, so that one is stopped first.
     */
    void dispatchRoundEnded(RoundEndedEvent roundEndedEvent) {
        stopThread(); // first, so that an endless loop ends at once and is not waited for
        if (robot instanceof robocode.JuniorRobot) robot.stopThread(); // its loop reads a field of its own
        threadStopper.run();
        log("-> onRoundEnded");
        int turnNumber = roundEndedEvent.getTurnNumber();
        int newTotalTurns = totalTurns.addAndGet(turnNumber);

        try {
            if (basicEvents instanceof IBasicEvents3) {
                var event = new robocode.RoundEndedEvent(roundEndedEvent.getRoundNumber() - 1, turnNumber, newTotalTurns);
                event.setTime(IBotToRobotStatusMapper.toRobocodeTime(turnNumber));
                runAfterLastTurn(() -> ((IBasicEvents3) basicEvents).onRoundEnded(event));
            }
        } finally {
            if (endedWithAllSpent(turnNumber)) {
                if (ownEvents == null) {
                    runAfterLastTurn(() -> dispatchDeathEvent(new DeathEvent(turnNumber)));
                } else {
                    ownDeathTurn = turnNumber;
                    ownEvents.queue(new DeathEvent(turnNumber)); // the Bot API hands over its queue after this
                }
            }
        }
    }

    /** The end of the battle, told as {@link #dispatchRoundEnded}; package access lets unit tests drive it. */
    void dispatchBattleEnded(GameEndedEvent gameEndedEvent) {
        threadStopper.run();
        log("-> onBattleEnded");
        if (basicEvents instanceof IBasicEvents2) {
            var event = new robocode.BattleEndedEvent(false,
                    map(gameEndedEvent.getResults(), String.valueOf(bot.getMyId())));
            event.setTime(IBotToRobotStatusMapper.toRobocodeTime(bot.getTurnNumber()));
            ((IBasicEvents2) basicEvents).onBattleEnded(event);
        }
    }

    /**
     * Runs a handler on the Bot API's own thread, after the last turn of the round. The Bot API ends a blocking call in
     * it with an error, because there is no turn to wait for. That is no fault of the robot, so it does not leave the
     * handler.
     */
    private static void runAfterLastTurn(Runnable handler) {
        try {
            handler.run();
        } catch (Error error) {
            if (!BotApiTickHook.isEndOfBlockingCall(error)) throw error;
        }
    }

    /** The round is won; package access lets unit tests drive it. */
    void dispatchWinEvent(WonRoundEvent wonRoundEvent) {
        if (endedWithAllSpent(wonRoundEvent.getTurnNumber())) return;
        log("-> onWin");
        var robocodeEvent = new robocode.WinEvent();
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(wonRoundEvent.getTurnNumber()));
        try {
            dispatchRobotCallback(() -> basicEvents.onWin(robocodeEvent));
        } catch (Error error) {
            // On Classic the robot goes on in onWin for the turns a round has left, a victory dance as a rule, and the
            // other events of the turn are gone by then
            if (BotApiTickHook.isEndOfBlockingCall(error)) clearAllEvents();
            throw error;
        }
    }

    /** A bullet event the Bot API dispatches; package access lets unit tests drive it. */
    void dispatchBulletHitBulletEvent(BotEvent botEvent) {
        dispatchHeldTeamMessagesBefore(botEvent);
        log("-> onBulletHitBullet");
        var bulletHitBulletEvent = (BulletHitBulletEvent) botEvent;
        Bullet bullet = BulletMapper.map(bulletHitBulletEvent.getBullet(), null, bot, this::resolveOwnBullet);
        Bullet hitBullet = BulletMapper.map(bulletHitBulletEvent.getHitBullet(), null, bot, this::resolveOwnBullet);

        var robocodeEvent = new robocode.BulletHitBulletEvent(bullet, hitBullet);
        robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(bulletHitBulletEvent.getTurnNumber()));
        dispatchRobotCallback(() -> basicEvents.onBulletHitBullet(robocodeEvent));
    }

    /** An event the bridge has queued: a custom event at the priority of its condition, or the robot's death. */
    private void dispatchOwnEvent(BotEvent botEvent) {
        if (botEvent instanceof OwnDeathEvent) {
            dispatchDeathEvent(botEvent);
            return;
        }
        var ownEvent = (OwnEvent) botEvent;
        // When the round has ended, another thread hands over the events that were left. The Bot API leaves its custom
        // events out then, because a blocking call in their handler has no turn to wait for
        if (!ownEvent.isQueuedByThisThread()) return;
        dispatchHeldTeamMessagesBefore(ownEvent);
        log("-> onCustomEvent");
        dispatchRobotCallback(() -> advancedEvents.onCustomEvent(ownEvent.getRobocodeEvent()));
    }

    /** A custom event the Bot API has queued, at the one priority it has for them all. */
    void dispatchCustomEvent(BotEvent botEvent) {
        log("-> onCustomEvent");

        var customEvent = (CustomEvent) botEvent;
        Condition trCondition = customEvent.getCondition();
        if (trCondition instanceof OncePerTurnCondition) {
            var robocodeEvent = new robocode.CustomEvent(((OncePerTurnCondition) trCondition).condition);
            robocodeEvent.setTime(IBotToRobotStatusMapper.toRobocodeTime(customEvent.getTurnNumber()));
            dispatchRobotCallback(() -> advancedEvents.onCustomEvent(robocodeEvent));
        }
    }

    /**
     * Classic Robocode reports exceptions thrown by robot event handlers to the battle while
     * allowing event processing to continue. Tank Royale's event dispatcher swallows those
     * exceptions, so this boundary restores the observable classic behavior for the bridge.
     */
    private void dispatchRobotCallback(Runnable callback) {
        dispatchRobotCallback(null, callback);
    }

    /**
     * @param batch the messages sent with the one {@code callback} handles, or null when it handles anything else.
     *              A callback the bridge runs inside a message handler, such as the robot's message to itself, is
     *              another handler, whose turns do not count against the messages that wait behind that message
     */
    private void dispatchRobotCallback(HeldTeamMessages.Batch batch, Runnable callback) {
        if (deathHandled.get()) return; // Classic tells a dead robot nothing more
        runRobotCallback(batch, callback);
    }

    private void runRobotCallback(HeldTeamMessages.Batch batch, Runnable callback) {
        noteEnteredTurn();
        var outerBatch = handledBatch;
        handledBatch = batch;
        var run = ROUND_RUN.get();
        if (run != null) run.handlers++;
        try {
            callback.run();
        } catch (Exception exception) {
            if (exception instanceof RuntimeException
                    && isLateCallbackWithoutCurrentTick((RuntimeException) exception)) {
                return;
            }
            exception.printStackTrace();
        } finally {
            if (run != null) run.handlers--;
            handledBatch = outerBatch;
        }
    }

    /**
     * A callback that is already on the old bot thread can overlap the next round's cleanup.
     * The Bot API deliberately clears its current tick when that round starts, so a state read
     * in this stale callback reports "tick has not occurred yet". Classic stops the old robot
     * thread instead of exposing that internal cleanup exception to the battle. The callback's
     * effects can no longer affect the finished round; suppress only this exact stale-thread
     * signature and keep active-bot and bot-owned exceptions visible.
     */
    boolean isLateCallbackWithoutCurrentTick(RuntimeException exception) {
        return !bot.isRunning()
                && exception instanceof BotException
                && exception.getMessage() != null
                && exception.getMessage().contains("tick has not occurred yet");
    }

    private void dispatchMessageEvent(TeamMessageEvent botEvent) {
        log("-> onMessageReceived");
        if (!(robot instanceof ITeamEvents)) {
            return;
        }
        var robocodeEvents = MessageEventMapper.map(botEvent, bot);
        for (var robocodeEvent : robocodeEvents) {
            dispatchRobotCallback(() -> ((ITeamEvents) robot).onMessageReceived(robocodeEvent));
        }
    }

    /**
     * Delivers the team messages the bridge holds that must come before {@code nextEvent}: the
     * messages the Bot API's queue dropped (IDR-001), at the robot's own message priority, and then
     * the robot's own sent messages, at Classic's default message priority. Every Bot API handler
     * calls this first, so the order of both kinds depends on each call staying in place.
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void dispatchHeldTeamMessagesBefore(BotEvent nextEvent) {
        int priority = bot.getEventPriority((Class) nextEvent.getClass());
        if (priority <= messagePriority()) {
            // The event comes after every message the bridge recovers that arrived by its turn.
            dispatchDroppedTeamMessages(nextEvent);
        }
        if (priority <= MESSAGE_EVENT_PRIORITY) {
            dispatchPendingSelfTeamMessages(nextEvent.getTurnNumber());
        }
    }

    private void dispatchPendingSelfTeamMessages(long nextTurn) {
        if (!(robot instanceof ITeamEvents)) return;

        List<PendingSelfTeamMessage> ready = new ArrayList<>();
        synchronized (pendingSelfTeamMessages) {
            var iterator = pendingSelfTeamMessages.iterator();
            while (iterator.hasNext()) {
                var message = iterator.next();
                if (message.sentTurn < nextTurn) {
                    ready.add(message);
                    iterator.remove();
                }
            }
        }

        for (var message : ready) {
            var event = new MessageEvent(message.senderName, message.message);
            event.setTime(IBotToRobotStatusMapper.toRobocodeTime(nextTurn));
            activeSelfTeamMessageEvents.add(event);
            try {
                dispatchRobotCallback(() -> ((ITeamEvents) robot).onMessageReceived(event));
            } finally {
                activeSelfTeamMessageEvents.remove(event);
            }
        }
    }

    /**
     * The held team messages the Bot API's queue dropped that Classic would list as pending: queued
     * at the robot's last execution and not yet two turns old, or about to be delivered along with the
     * one being handled, each at the time it is delivered with.
     * Reading them leaves them held for delivery.
     */
    private List<robocode.Event> droppedTeamMessageEvents(List<BotEvent> queueSnapshot) {
        if (!teamMessagesHeld || !(robot instanceof ITeamEvents)) return List.of();
        int turn = robotTurn();
        List<robocode.Event> events = new ArrayList<>();
        for (var held : heldTeamMessages.peekDropped(() -> queueSnapshot, turn)) {
            try {
                events.addAll(MessageEventMapper.map(
                        held.event, bot, IBotToRobotStatusMapper.toRobocodeTime(held.dateTurn())));
            } catch (RuntimeException undecodable) {
                // Classic never queues such a message. It is reported when it is due.
            }
        }
        return events;
    }

    /**
     * Delivers, in arrival order, the team messages the Bot API's event queue discarded before
     * dispatching them, as Classic delivers them after a stall: each at the time Classic queued it,
     * at the robot's first execution after it arrived, and none Classic would have discarded by now
     * as two turns old. Before an event the Bot API dispatches, the overload taking that event
     * also delivers the ones that arrived by its turn since the robot's last execution, dated by that turn
     * rather than by an execution. They are older than any message still queued, so this runs before the next
     * message the Bot API dispatches. They are taken one at a time, so a message handler that makes
     * a blocking call cannot have a later dropped message overtaken by one taken in the same batch,
     * and each runs as a message the queue dispatched, so its handler is never entered again by a
     * later message or a lower event.
     */
    private void dispatchDroppedTeamMessages() {
        dispatchDroppedTeamMessages(null);
    }

    /**
     * @param nextEvent the event the Bot API is about to dispatch, which every message that arrived by its turn
     *                  goes before even if the robot has not executed since, or {@code null} when there is none.
     *                  Before a team message only those go, to keep the messages in order. Before any other
     *                  event so does every message the robot's own execution has loaded
     */
    private void dispatchDroppedTeamMessages(BotEvent nextEvent) {
        if (!teamMessagesHeld || !(robot instanceof ITeamEvents)) return;
        while (true) {
            int turn = robotTurn();
            if (turn < 0) return; // the robot has not executed in this round, so Classic has queued nothing
            int arrivedBy = nextEvent == null ? turn
                    : nextEvent instanceof TeamMessageEvent ? nextEvent.getTurnNumber()
                    : Math.max(turn, nextEvent.getTurnNumber());
            int clears = heldTeamMessages.clears();
            var held = heldTeamMessages.takeNextDropped(queuedEvents, turn, arrivedBy);
            if (held == null) return;
            var messages = unpack(held.event);
            // The loop takes the others next, unless the first one's handler clears them or outlives them.
            var batch = held.batch != null ? held.batch : messages.size() > 1 ? new HeldTeamMessages.Batch() : null;
            heldTeamMessages.holdFirst(messages.subList(1, messages.size()), held.loadTurn, held.earlyTurn,
                    batch, clears);
            dispatchByBridge(messages.get(0), held.dateTurn(), batch);
        }
    }

    /** Delivers a message as one the Bot API's queue dispatched, dated by the given turn. */
    private void dispatchByBridge(TeamMessageEvent message, int dateTurn, HeldTeamMessages.Batch batch) {
        List<robocode.MessageEvent> events;
        try {
            events = MessageEventMapper.map(message, bot, IBotToRobotStatusMapper.toRobocodeTime(dateTurn));
        } catch (RuntimeException undecodable) {
            // As the Bot API's own dispatch does for a message it delivers: report it and go on,
            // rather than let it escape into the robot's run() from a blocking call.
            undecodable.printStackTrace();
            return;
        }
        for (var event : events) {
            if (batch != null) batch.handlerStarts();
            dispatchAsQueuedMessage(message, event, batch);
        }
    }

    @Override
    public void move(double distance) {
        log("move()");
        if (standStillIfDisabled()) {
            return;
        }
        // The Bot API's forward() also waits for the speed to be 0, which is a turn more when it starts from standstill.
        bot.setForward(distance);
        do {
            bot.go();
        } while (bot.isRunning() && bot.getDistanceRemaining() != 0);
    }

    /**
     * Waits for a turn, as Classic's blocking calls do. Classic counts down what is left of a turn in radians. When the
     * rounding leaves a little, it takes one turn more, in which the robot is as good as still.
     */
    private void waitForTurn(double radians, IntToDoubleFunction rate, DoubleSupplier remaining) {
        double classicRest = Math.abs(radians);
        int turn = currentTurnOr(0);
        do {
            bot.go();
            for (; turn < currentTurnOr(0); turn++) {
                double step = rate.applyAsDouble(turn);
                classicRest = classicRest < step ? 0 : classicRest - step;
            }
        } while (bot.isRunning() && (remaining.getAsDouble() != 0 || classicRest > 0 && classicRest < TURN_ROUNDING));
    }

    /** How far the body can turn in the turn that follows the given one, in radians and worked out as Classic does. */
    private double bodyTurnRate(int turn) {
        return Math.min(toRadians(bot.getMaxTurnRate()),
                (.4 + .6 * (1 - (Math.abs(arrivedStates.speed(turn)) / Rules.MAX_VELOCITY))) * Rules.MAX_TURN_RATE_RADIANS);
    }

    @Override
    public void turnBody(double radians) {
        log("turnBody()");
        if (standStillIfDisabled()) {
            return;
        }
        bot.setTurnRight(toDegrees(radians));
        waitForTurn(radians, this::bodyTurnRate, bot::getTurnRemaining);
    }

    @Override
    public void turnGun(double radians) {
        log("turnGun()");
        if (standStillIfDisabled()) {
            return;
        }
        bot.setTurnGunRight(toDegrees(radians));
        waitForTurn(radians, turn -> Rules.GUN_TURN_RATE_RADIANS, bot::getGunTurnRemaining);
    }

    @Override
    public void turnRadar(double radians) {
        log("turnRadar()");
        if (standStillIfDisabled()) {
            return;
        }
        if (hitWallHandlerActive) {
            hitWallHandlerBlocked = true;
        }
        bot.setTurnRadarRight(toDegrees(radians));
        waitForTurn(radians, turn -> Rules.RADAR_TURN_RATE_RADIANS, bot::getRadarTurnRemaining);
    }

    @Override
    public Bullet fire(double power) {
        log("fire()");
        dispatchDeferredBulletHitEvents();
        var bullet = setFire(power);
        if (bullet instanceof BulletPeer) {
            synchronized (deferredBulletHitLock) {
                // Classic returns the bullet before delivering its hit callback, giving callers
                // such as fireBullet() time to register the returned object.
                bulletsAwaitingCallerRegistration.add((BulletPeer) bullet);
            }
        }
        try {
            executeRobotTurn();
        } finally {
            synchronized (deferredBulletHitLock) {
                bulletsAwaitingCallerRegistration.remove(bullet);
            }
        }
        return bullet;
    }

    @Override
    public Bullet setFire(double power) {
        log("setFire()");
        if (rejectNaNFirepower(power) || isDisabled()) {
            return null;
        }
        if (waitingShot() > 0) {
            return null; // the gun is hot from that shot, which this one would replace in the Bot API
        }
        if (IBotToRobotStatusMapper.toRobocodeGunHeat(bot) > 0) {
            return null; // the Bot API's gun is ready a turn before Classic's at the start of a round
        }
        // As Classic, a robot with less energy than the shot costs fires with the energy it has left
        double firepower = Math.min(Math.min(Math.max(power, Rules.MIN_BULLET_POWER), Rules.MAX_BULLET_POWER), bot.getEnergy());
        if (firepower < Rules.MIN_BULLET_POWER) {
            return null; // Tank Royale has no weaker bullet
        }
        if (bot.setFire(firepower)) {
            return createAndAddBullet(firepower);
        }
        return null;
    }

    private boolean rejectNaNFirepower(double power) {
        if (Double.isNaN(power)) {
            System.out.println("SYSTEM: You cannot call fire(NaN)");
            return true;
        }
        return false;
    }

    private BulletPeer createAndAddBullet(double power) {
        BulletPeer bullet = new BulletPeer(bot, power);
        firedBullets.add(bullet);
        return bullet;
    }

    @Override
    public void setBodyColor(Color color) {
        log("setBodyColor()");
        bot.setBodyColor(ColorMapper.map(color));
    }

    @Override
    public void setGunColor(Color color) {
        log("setGunColor()");
        bot.setTurretColor(ColorMapper.map(color)); // yes, turret!
    }

    @Override
    public void setRadarColor(Color color) {
        log("setRadarColor()");
        bot.setRadarColor(ColorMapper.map(color));
    }

    @Override
    public void setBulletColor(Color color) {
        log("setBulletColor()");
        bot.setBulletColor(ColorMapper.map(color));
    }

    @Override
    public void setScanColor(Color color) {
        log("setScanColor()");
        bot.setScanColor(ColorMapper.map(color));
    }

    @Override
    public void getCall() { // ignore
        log("getCall()");
    }

    @Override
    public void setCall() { // ignore
        log("setCall()");
    }

    @Override
    public Graphics2D getGraphics() {
        log("getGraphics()");
        return graphics2D;
    }

    @Override
    public void setDebugProperty(String key, String value) { // ignore for now
        log("setDebugProperty()");
    }

    @Override
    public void rescan() {
        log("rescan()");
        bot.rescan();
    }

    //-------------------------------------------------------------------------
    // IStandardRobotPeer
    //-------------------------------------------------------------------------

    // Classic's stop only replaces the robot's orders, so a stopped robot can still move and turn. The Bot API's stop
    // ignores every order until the bot resumes, so it is not used. One thread at a time runs the robot's code, so these fields need no lock.
    private void stopOrders(boolean overwrite) {
        if (!stopped || overwrite) {
            stoppedDistance = bot.getDistanceRemaining();
            stoppedTurn = bot.getTurnRemaining();
            stoppedGunTurn = bot.getGunTurnRemaining();
            stoppedRadarTurn = bot.getRadarTurnRemaining();
        }
        stopped = true;
        setOrders(0, 0, 0, 0);
    }

    private void resumeOrders() {
        if (stopped) {
            stopped = false;
            setOrders(stoppedDistance, stoppedTurn, stoppedGunTurn, stoppedRadarTurn);
        }
    }

    private void setOrders(double distance, double turn, double gunTurn, double radarTurn) {
        bot.setForward(distance);
        bot.setTurnLeft(turn);
        bot.setTurnGunLeft(gunTurn);
        bot.setTurnRadarLeft(radarTurn);
    }

    @Override
    public void stop(boolean overwrite) {
        log("stop()");
        stopOrders(overwrite);
        execute();
    }

    @Override
    public void resume() {
        log("resume()");
        resumeOrders();
        execute();
    }

    @Override
    public void setAdjustGunForBodyTurn(boolean adjust) {
        log("setAdjustGunForBodyTurn()");
        bot.setAdjustGunForBodyTurn(adjust);
    }

    @Override
    public void setAdjustRadarForGunTurn(boolean adjust) {
        log("setAdjustRadarForGunTurn()");
        bot.setAdjustRadarForGunTurn(adjust);
        applyFireAssist();
        // As in Classic, the radar's independence of the body follows until the robot sets it itself
        if (!radarForBodyTurnSet) {
            bot.setAdjustRadarForBodyTurn(adjust);
        }
    }

    @Override
    public void setAdjustRadarForBodyTurn(boolean adjust) {
        log("setAdjustRadarForBodyTurn()");
        radarForBodyTurnSet = true;
        bot.setAdjustRadarForBodyTurn(adjust);
    }

    //-------------------------------------------------------------------------
    // IAdvancedRobotPeer
    //-------------------------------------------------------------------------

    @Override
    public boolean isAdjustGunForBodyTurn() {
        log("isAdjustGunForBodyTurn()");
        return bot.isAdjustGunForBodyTurn();
    }

    @Override
    public boolean isAdjustRadarForGunTurn() {
        log("isAdjustRadarForGunTurn()");
        return bot.isAdjustRadarForGunTurn();
    }

    @Override
    public boolean isAdjustRadarForBodyTurn() {
        log("isAdjustRadarForBodyTurn()");
        return bot.isAdjustRadarForBodyTurn();
    }

    @Override
    public void setStop(boolean overwrite) {
        log("setStop()");
        stopOrders(overwrite);
    }

    @Override
    public void setResume() {
        log("setResume()");
        resumeOrders();
    }

    @Override
    public void setMove(double distance) {
        log("setMove()");
        if (Double.isNaN(distance)) {
            distance = 0;
        }
        bot.setForward(distance);
    }

    @Override
    public void setTurnBody(double radians) {
        log("setTurnBody()");
        if (Double.isNaN(radians)) {
            radians = 0; // orig. Robocode treats NaN as 0
        }
        bot.setTurnRight(toDegrees(radians));
    }

    @Override
    public void setTurnGun(double radians) {
        log("setTurnGun()");
        if (Double.isNaN(radians)) {
            radians = 0; // orig. Robocode treats NaN as 0
        }
        bot.setTurnGunRight(toDegrees(radians));
    }

    @Override
    public void setTurnRadar(double radians) {
        log("setTurnRadar()");
        if (Double.isNaN(radians)) {
            radians = 0; // orig. Robocode treats NaN as 0
        }
        bot.setTurnRadarRight(toDegrees(radians));
    }

    @Override
    public void setMaxTurnRate(double newMaxTurnRate) {
        log("setMaxTurnRate()");
        if (Double.isNaN(newMaxTurnRate)) { // orig. Robocode keeps the former maximum
            System.out.println("You cannot setMaxTurnRate to: " + newMaxTurnRate);
            return;
        }
        // Radians here, degrees in the Bot API. A negative maximum counts by its size, where the Bot API makes it zero.
        bot.setMaxTurnRate(toDegrees(Math.abs(newMaxTurnRate)));
    }

    @Override
    public void setMaxVelocity(double newMaxVelocity) {
        log("setMaxVelocity()");
        if (Double.isNaN(newMaxVelocity)) { // orig. Robocode keeps the former maximum
            System.out.println("You cannot setMaxVelocity to: " + newMaxVelocity);
            return;
        }
        // RateControlRobot sets a negative maximum to drive backwards; the Bot API would make it zero.
        bot.setMaxSpeed(Math.abs(newMaxVelocity));
    }

    @Override
    public void waitFor(robocode.Condition condition) {
        log("waitFor()");
        bot.waitFor(new Condition(condition.getName()) {
            @Override
            public boolean test() {
                return condition.test();
            }
        });
    }

    @Override
    public void setInterruptible(boolean interruptible) {
        log("setInterruptible()");
        var batch = handledBatch;
        if (batch != null) batch.setInterruptible(interruptible);
        try {
            bot.setInterruptible(interruptible);
        } catch (NullPointerException ignore) {
            // Bot API 0.33.1 throws an NPE when there is no current event, i.e. when called outside
            // an event handler; classic Robocode just ignores the call in that situation
        }
    }

    /** Changes the priority of a class of events, by the same rules as Classic (EVT-024). */
    @Override
    public void setEventPriority(String eventClass, int priority) {
        log("setEventPriority()");
        if (eventClass == null) return;

        String name = EventClassMapper.toSimpleName(eventClass);
        if (!EventClassMapper.isEventClass(name)) {
            System.out.println("SYSTEM: Unknown event class: " + eventClass);
            return;
        }
        if (EventClassMapper.SYSTEM_EVENT_PRIORITIES.containsKey(name)) {
            System.out.println("SYSTEM: You may not change the priority of a system event.");
            return;
        }
        int allowed = Math.max(0, Math.min(99, priority));
        if (allowed != priority) {
            System.out.println("SYSTEM: Priority must be between 0 and 99");
            System.out.println("SYSTEM: Priority for robocode." + name + " will be " + allowed);
        }
        if (EventClassMapper.UNUSED_EVENT_PRIORITIES.containsKey(name)) {
            unusedEventPriorities.put(name, allowed);
        } else {
            setBotEventPriority(name, allowed);
        }
    }

    @SuppressWarnings("unchecked")
    private void setBotEventPriority(String name, int priority) {
        bot.setEventPriority((Class<BotEvent>) EventClassMapper.toBotEventClass(name), priority);
    }

    @Override
    @SuppressWarnings("unchecked")
    public int getEventPriority(String eventClass) {
        log("getEventPriority()");
        String name = eventClass == null ? "" : EventClassMapper.toSimpleName(eventClass);
        if (!EventClassMapper.isEventClass(name)) return -1;
        Integer fixed = EventClassMapper.SYSTEM_EVENT_PRIORITIES.get(name);
        if (fixed != null) return fixed;
        Integer unused = EventClassMapper.UNUSED_EVENT_PRIORITIES.get(name);
        if (unused != null) return unusedEventPriorities.getOrDefault(name, unused);
        return bot.getEventPriority((Class<BotEvent>) EventClassMapper.toBotEventClass(name));
    }

    @Override
    public void addCustomEvent(robocode.Condition condition) {
        log("addCustomEvent()");
        var trCondition = new OncePerTurnCondition(condition);
        conditions.add(trCondition);

        bot.addCustomEvent(trCondition);
    }

    /**
     * Classic tests a robot's custom conditions once per turn, after the turn's status has been
     * applied. The Bot API tests them every time it dispatches events, which can be several times
     * in one turn, and the first time before the bridge has delivered that turn's status, so the
     * robot's clock still shows the previous turn. A condition true at one turn then fired once
     * more, a turn late (AN-731). This wrapper tests the robot's condition once per Bot API turn,
     * with {@link #getTime()} showing that turn while it runs. When the condition is true, the
     * bridge queues its event itself, at the condition's own priority (EVT-022).
     */
    private final class OncePerTurnCondition extends Condition {
        private final robocode.Condition condition;
        private int testedRound = -1;
        private int testedTurn = -1;

        OncePerTurnCondition(robocode.Condition condition) {
            this.condition = condition;
        }

        @Override
        public boolean test() {
            int round = bot.getRoundNumber();
            int turn = bot.getTurnNumber();
            if (round == testedRound && turn == testedTurn) {
                return false;
            }
            testedRound = round;
            testedTurn = turn;
            conditionTestTurn = turn;
            boolean met;
            try {
                met = condition.test();
            } finally {
                conditionTestTurn = -1;
            }
            if (met && ownEvents != null) {
                // A test that outlasts its round has no robot left to tell
                if (bot.getRoundNumber() == round) ownEvents.add(condition, turn);
                return false; // the Bot API must not queue it as well
            }
            return met;
        }
    }

    @Override
    public void removeCustomEvent(robocode.Condition condition) {
        log("removeCustomEvent()");
        for (var trCondition : conditions) {
            if (trCondition.condition.equals(condition)) {
                conditions.remove(trCondition);
                bot.removeCustomEvent(trCondition);
                return; // one for each call, as in Classic
            }
        }
    }

    @Override
    public void clearAllEvents() {
        log("clearAllEvents()");
        Collection<? extends BotEvent> events =
                ownEvents == null || queuedEvents == null ? List.of() : queuedEvents.get();
        bot.clearEvents();
        for (var event : events) {
            if (event.isCritical()) ownEvents.queue(event); // Classic keeps its system events
        }
        heldTeamMessages.clear();
    }

    @Override
    public List<robocode.Event> getAllEvents() {
        log("getAllEvents()");
        var botEvents = bot.getEvents();
        // Dropped messages are judged against this same snapshot, so none is listed twice.
        var queueSnapshot = botEvents;
        if (!roundExecuted) {
            // Classic creates a StatusEvent only when the robot executes, so none is pending
            // before the round's first execute(). Tank Royale queues a later tick on arrival,
            // which happens when the robot's first turn ran out before run() looked.
            botEvents = botEvents.stream()
                    .filter(event -> !(event instanceof TickEvent))
                    .collect(Collectors.toList());
        } else if (initialStatusDispatched) {
            // The start status is already delivered before run(), so it is no longer pending to
            // the legacy robot even though Tank Royale keeps its first TickEvent queued.
            botEvents = botEvents.stream()
                    .filter(event -> !(event instanceof TickEvent && event.getTurnNumber() <= initialStatusTurn))
                    .collect(Collectors.toList());
        }
        var events = AllEventsMapper.map(botEvents, bot, currentRobotStatus.get(), arrivedStates);
        events.addAll(activeSelfTeamMessageEvents);
        // Classic lists the oldest event first, and these are older than what the queue still holds.
        events.addAll(0, droppedTeamMessageEvents(queueSnapshot));
        return events;
    }

    @Override
    public List<robocode.StatusEvent> getStatusEvents() {
        log("getStatusEvents()");
        return getAllEvents().stream()
                .filter(StatusEvent.class::isInstance)
                .map(StatusEvent.class::cast)
                .collect(Collectors.toList());
    }


    @Override
    public List<robocode.BulletMissedEvent> getBulletMissedEvents() {
        log("getBulletMissedEvents()");
        return getAllEvents().stream()
                .filter(BulletMissedEvent.class::isInstance)
                .map(BulletMissedEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<robocode.BulletHitBulletEvent> getBulletHitBulletEvents() {
        log("getBulletHitBulletEvents()");
        return getAllEvents().stream()
                .filter(robocode.BulletHitBulletEvent.class::isInstance)
                .map(robocode.BulletHitBulletEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<robocode.BulletHitEvent> getBulletHitEvents() {
        log("getBulletHitEvents()");
        return getAllEvents().stream()
                .filter(BulletHitEvent.class::isInstance)
                .map(BulletHitEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<robocode.HitByBulletEvent> getHitByBulletEvents() {
        log("getHitByBulletEvents()");
        return getAllEvents().stream()
                .filter(robocode.HitByBulletEvent.class::isInstance)
                .map(robocode.HitByBulletEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<robocode.HitRobotEvent> getHitRobotEvents() {
        log("getHitRobotEvents()");
        return getAllEvents().stream()
                .filter(HitRobotEvent.class::isInstance)
                .map(HitRobotEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<robocode.HitWallEvent> getHitWallEvents() {
        log("getHitWallEvents()");
        return getAllEvents().stream()
                .filter(robocode.HitWallEvent.class::isInstance)
                .map(robocode.HitWallEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<robocode.RobotDeathEvent> getRobotDeathEvents() {
        log("getRobotDeathEvents()");
        return getAllEvents().stream()
                .filter(RobotDeathEvent.class::isInstance)
                .map(RobotDeathEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public List<robocode.ScannedRobotEvent> getScannedRobotEvents() {
        log("getScannedRobotEvents()");
        return getAllEvents().stream()
                .filter(ScannedRobotEvent.class::isInstance)
                .map(ScannedRobotEvent.class::cast)
                .collect(Collectors.toList());
    }

    @Override
    public File getDataDirectory() {
        log("getDataDirectory()");
        // Must be the same directory that getDataFile() resolves against, like in classic Robocode
        return RobotData.getDataDirectory();
    }

    @Override
    public File getDataFile(String filename) {
        log("getDataFile()");
        return RobotData.getDataFile(filename, robot.getClass());
    }

    @Override
    public long getDataQuotaAvailable() {
        log("getDataQuotaAvailable()");
        return RobotData.getMaxQuota() - RobotData.getQuotaUsed();
    }


    //-------------------------------------------------------------------------
    // IJuniorRobotPeer
    //-------------------------------------------------------------------------

    @Override
    public void turnAndMove(double distance, double radians) {
        log("turnAndMove()");
        if (distance == 0) {
            turnBody(radians);
            return;
        }
        JuniorRobotImpl.turnAndMove(bot, distance, toDegrees(radians));
    }

    //-------------------------------------------------------------------------
    // ITeamRobotPeer
    //-------------------------------------------------------------------------

    @Override
    public String[] getTeammates() {
        log("getTeammates()");
        var teammates = bot.getTeammateIds();
        return (teammates != null && !teammates.isEmpty())
                ? teammates.stream().map(id -> TankRoyaleBotNameResolver.getNameOrAlias(bot, id)).toArray(String[]::new)
                : null;
    }

    @Override
    public boolean isTeammate(String name) {
        log("isTeammate()");
        // Classic counts a robot as its own teammate, with or without a team
        if (name != null && name.equals(getName())) return true;
        var id = parseBotId(name);
        if (id == null) id = findTeammateId(name);
        return id != null && bot.isTeammate(id);
    }

    @Override
    public void broadcastMessage(Serializable message) throws IOException {
        log("broadcastMessage()");
        synchronized (pendingTeamMessages) {
            Serializable transportMessage = BridgeTeamMessage.forTransport(message);
            pendingTeamMessages.add(new PendingTeamMessage(null, transportMessage, transportMessage));
        }
    }

    @Override
    public void sendMessage(String name, Serializable message) throws IOException {
        log("sendMessage()");
        String ownName = getName();
        if (robot instanceof ITeamEvents && name != null && name.equals(ownName)) {
            synchronized (pendingSelfTeamMessages) {
                pendingSelfTeamMessages.add(new PendingSelfTeamMessage(
                        bot.getTurnNumber(), ownName, message));
            }
            return;
        }
        var id = parseBotId(name);
        if (id == null) id = findTeammateId(name);
        if (id == null) {
            throw new BotException("sendMessage: Cannot find receiver of team message: " + name);
        }
        if (!bot.isTeammate(id)) {
            throw new BotException("sendMessage: Cannot find receiver of team message: " + name);
        }
        synchronized (pendingTeamMessages) {
            Serializable transportMessage = BridgeTeamMessage.forTransport(message);
            Serializable batchMessage = BridgeTeamMessage.forRecipient(id, message);
            pendingTeamMessages.add(new PendingTeamMessage(id, transportMessage, batchMessage));
        }
    }

    private static final class PendingTeamMessage {
        private final Integer recipientId;
        private final Serializable transportMessage;
        private final Serializable batchMessage;

        private PendingTeamMessage(Integer recipientId, Serializable transportMessage, Serializable batchMessage) {
            this.recipientId = recipientId;
            this.transportMessage = transportMessage;
            this.batchMessage = batchMessage;
        }
    }

    private static final class PendingSelfTeamMessage {
        private final int sentTurn;
        private final String senderName;
        private final Serializable message;

        private PendingSelfTeamMessage(int sentTurn, String senderName, Serializable message) {
            this.sentTurn = sentTurn;
            this.senderName = senderName;
            this.message = message;
        }
    }

    private Integer findTeammateId(String name) {
        if (name == null) return null;
        var teammateIds = bot.getTeammateIds();
        if (teammateIds == null) return null;
        return teammateIds.stream()
                .filter(id -> name.equals(TankRoyaleBotNameResolver.getNameOrAlias(bot, id)))
                .findFirst()
                .orElse(null);
    }

    private static Integer parseBotId(String name) {
        if (name == null) return null;
        try {
            return Integer.valueOf(name);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @Override
    public List<MessageEvent> getMessageEvents() {
        log("getMessageEvents()");
        return getAllEvents().stream()
                .filter(e -> e instanceof MessageEvent)
                .map(e -> (MessageEvent) e)
                .collect(Collectors.toList());
    }

    /**
     * Returns the {@code Bullet} the robot got back when it fired this bullet, updated to its
     * final state, so every event about the bullet carries the same object; null for a bullet
     * the robot did not fire. Package access lets unit tests drive it (API-012).
     */
    Bullet resolveOwnBullet(BulletState state, String victimName) {
        if (state.getOwnerId() != bot.getMyId()) return null;
        var bullet = mappedBullets.get(state.getBulletId());
        if (bullet == null) return null;
        bullet.updateState(state, victimName, false);
        firedBullets.remove(bullet);
        return bullet;
    }

    /**
     * Ties the Bot API's fired-bullet report to the {@code Bullet} the robot got back when it
     * fired. Package access lets unit tests drive it (API-012).
     */
    void registerFiredBullet(BulletState bulletState) {
        BulletPeer bullet = findBulletByXAndY(bulletState);
        if (bullet == null) {
            throw new BotException("onBulletFired: Could not find bullet: " + bulletState.getX() + "," + bulletState.getY());
        }
        bullet.setBulletId(bulletState.getBulletId());
        bullet.updateState(bulletState, null, true);
        mappedBullets.put(bulletState.getBulletId(), bullet);
    }

    private BulletPeer findBulletById(BulletState bulletState) {
        var bulletPeer = firedBullets.stream().filter(
                        bullet -> bulletState.getBulletId() == bullet.getBulletId())
                .findFirst()
                .orElse(null);

        if (bulletPeer == null) {
            bulletPeer = findBulletByXAndY(bulletState);
        }
        if (bulletPeer == null) {
            throw new BotException("findBulletById: Could not find bullet: " + bulletState.getBulletId());
        }
        return bulletPeer;
    }

    private BulletPeer findBulletByXAndY(BulletState bulletState) {
        var foundBullet = new AtomicReference<BulletPeer>();
        var minDist = new AtomicReference<>(Double.MAX_VALUE);

        firedBullets.stream().filter(bullet -> bullet.getBulletId() == -1).forEach(bullet -> {
            var dist = Math.pow(bullet.getX() - bulletState.getX(), 2) + Math.pow(bullet.getY() - bulletState.getY(), 2);
            if (dist < minDist.get()) {
                foundBullet.set(bullet);
                minDist.set(dist);
            }
        });
        return foundBullet.get();
    }

    //-------------------------------------------------------------------------
    // IBasicEvents3 and IAdvancedEvents event triggers
    //-------------------------------------------------------------------------

    /**
     * Tank Royale reads droid status from the connecting {@code Bot} instance's own type
     * ({@code WebSocketHandler}: {@code isDroid = baseBot instanceof Droid}), not from bot-info
     * or a handshake flag the wrapper can set independently. A classic robot declares itself a
     * droid by implementing {@link robocode.Droid} on the robot class itself, so the peer mirrors
     * that onto which {@code BotImpl} it constructs.
     */
    private IBot createBotImpl(IBasicRobot robot, BotInfo botInfo) {
        return isDroidRobot(robot) ? new DroidBotImpl(botInfo) : new BotImpl(botInfo);
    }

    /** Package-private test seam: the connecting-class decision without constructing a {@code Bot}. */
    static boolean isDroidRobot(IBasicRobot robot) {
        return robot instanceof robocode.Droid;
    }

    private class BotImpl extends Bot implements BulletMapper.Resolver, IBotToRobotStatusMapper.OthersResolver {

        @Override
        public int getClassicOthers() {
            return BotPeer.this.getOthers();
        }

        @Override
        public Bullet resolveBullet(BulletState state, String victimName) {
            return resolveOwnBullet(state, victimName);
        }

        BotImpl(BotInfo botInfo) {
            super(botInfo);
        }

        @Override
        public void go() {
            sendTurn(() -> {
                if (!takeTurnInHandler()) super.go();
            });
        }

        @Override
        public void run() { // Called by the Bot API on a new thread at the start of each round
            log("Bot.run()");

            beginRoundThread();
            beginRoundRun();
            // As Classic's run thread, this thread passes the robot's class loader to every thread the robot starts,
            // which is how the robot's threads are counted
            RobotSandbox.get().beginRobotRound();

            prepareRobotForRound();
            dispatchInitialStatusEvent();

            if (disabledEveryRound) {
                System.out.println("SYSTEM: Skipping robot: " + RobotSandbox.get().getRobotName());
            }
            Runnable runnable = disabledEveryRound ? null : robot.getRobotRunnable();
            if (runnable != null) {
                BotPeer previousPeer = CURRENT_ROBOT_PEER.get();
                CURRENT_ROBOT_PEER.set(BotPeer.this);
                try {
                    runnable.run();
                } catch (RuntimeException | Error e) {
                    // A robot disabled by a security violation goes on standing still for the rest of the round,
                    // whatever its code does with the SecurityException it got
                    if (!isDisabled()) {
                        throw e;
                    }
                } finally {
                    if (previousPeer == null) {
                        CURRENT_ROBOT_PEER.remove();
                    } else {
                        CURRENT_ROBOT_PEER.set(previousPeer);
                    }
                }
            }

            // Like in classic Robocode, a robot whose run() method returns must keep executing
            // turns so that its event handlers keep firing. Restarting run() instead would rerun
            // setup code endlessly, and without go() no intent is ever sent to the server, making
            // every turn last the full turn timeout with the robot unable to act.
            while (bot.isRunning() && !roundRun.ended) {
                BotPeer.this.execute();
            }

            log("Bot.run() -> exit");
        }

        /**
         * Classic Robocode creates a fresh robot instance every round (only static fields
         * survive). Reusing the same instance makes robots with per-round instance state
         * misbehave from round 2 onwards, e.g. a `won` flag checked in the run() loop.
         * The instance created by the wrapper has not run yet, so it is used for the first
         * round; every following round gets a new instance.
         */
        private void prepareRobotForRound() {
            if (disabledEveryRound) {
                return; // The robot's classes could not be loaded, so there is no robot to create
            }
            if (!firstRobotInstanceUsed) {
                firstRobotInstanceUsed = true;
                // Conditions registered before the battle started (e.g. in setPeer) were cleared
                // by the Bot API at round start; re-register them for the first round.
                conditions.forEach(bot::addCustomEvent);
                return;
            }
            try {
                IBasicRobot newRobot = robot.getClass().getDeclaredConstructor().newInstance();

                // Classic Robocode also drops all custom events between rounds; the new robot
                // instance re-registers its own conditions (via setPeer or run()). The Bot API
                // has already cleared its own conditions at round start.
                conditions.clear();

                robot = newRobot;
                robot.setOut(System.out);
                robot.setPeer(BotPeer.this);
                resolveEventListeners();
            } catch (Exception e) {
                System.err.println("Could not create a new robot instance for this round; reusing the previous instance: " + e);
            }
        }

        //---------------------------------------------------------------------
        // Bot API event handlers dispatched via the Bot API event queue, which
        // handles event priorities and interruptible events like classic Robocode
        //---------------------------------------------------------------------

        @Override
        public void onTick(TickEvent tickEvent) {
            dispatchStatusEvent(tickEvent);
        }

        @Override
        public void onScannedBot(ScannedBotEvent scannedBotEvent) {
            dispatchScannedRobotEvent(scannedBotEvent);
        }

        @Override
        public void onBulletHitWall(BulletHitWallEvent bulletHitWallEvent) {
            dispatchBulletMissedEvent(bulletHitWallEvent);
        }

        @Override
        public void onBulletHit(BulletHitBotEvent bulletHitBotEvent) {
            dispatchBulletHitEvent(bulletHitBotEvent);
        }

        @Override
        public void onHitByBullet(HitByBulletEvent hitByBulletEvent) {
            dispatchHitByBulletEvent(hitByBulletEvent);
        }

        @Override
        public void onHitWall(dev.robocode.tankroyale.botapi.events.HitWallEvent hitWallEvent) {
            dispatchHitWallEvent(hitWallEvent);
        }

        @Override
        public void onHitBot(HitBotEvent hitBotEvent) {
            dispatchHitRobotEvent(hitBotEvent);
        }

        @Override
        public void onDeath(dev.robocode.tankroyale.botapi.events.DeathEvent deathEvent) {
            receiveDeathEvent(deathEvent);
        }

        @Override
        public void onBotDeath(BotDeathEvent botDeathEvent) {
            dispatchRobotDeathEvent(botDeathEvent);
        }

        @Override
        public void onSkippedTurn(SkippedTurnEvent skippedTurnEvent) {
            dispatchSkippedTurnEvent(skippedTurnEvent);
        }

        @Override
        public void onWonRound(WonRoundEvent wonRoundEvent) {
            dispatchWinEvent(wonRoundEvent);
        }

        @Override
        public void onBulletHitBullet(BulletHitBulletEvent bulletHitBulletEvent) {
            dispatchBulletHitBulletEvent(bulletHitBulletEvent);
        }

        @Override
        public void onCustomEvent(CustomEvent customEvent) {
            dispatchCustomEvent(customEvent);
        }

        @Override
        public void onTeamMessage(TeamMessageEvent teamMessageEvent) {
            dispatchTeamMessageEvent(teamMessageEvent);
        }

        @Override
        public void onGameStarted(GameStartedEvent gameStatedEvent) {
            totalTurns.set(0);
            if (SKIPPED_TURN_TELEMETRY_ENABLED) {
                skippedTurnTelemetryRecords.add(
                        "BRIDGE_SKIPPED_TURN_TELEMETRY_READY botId=" + bot.getMyId());
            }
            // Legacy robots may read battlefield dimensions from setPeer(). The Bot API fills
            // GameSetup immediately before publishing this callback, so attach the peer here
            // instead of before the connection has received game setup.
            robot.setPeer(BotPeer.this);
        }

        @Override
        public void onGameEnded(GameEndedEvent gameEndedEvent) {
            flushSkippedTurnTelemetry();
            dispatchBattleEnded(gameEndedEvent);
        }

        @Override
        public void onRoundStarted(RoundStartedEvent roundStartedEvent) {
            // no event handler for `round started` in orig. Robocode
            initialStatusDispatched = false;
            suppressScansThroughTurn = -1;
            synchronized (pendingSelfTeamMessages) {
                pendingSelfTeamMessages.clear();
            }
            heldTeamMessages.startRound();
            executionTurn = -1;
            handledBatch = null;
            activeSelfTeamMessageEvents.clear();
            firedBullets.clear();
            mappedBullets.clear();
            arrivedStates.clear();
            synchronized (deferredBulletHitLock) {
                bulletsAwaitingCallerRegistration.clear();
                deferredBulletHitEvents.clear();
            }
            deliveredEnemyCount = -1;
            ownDeathTurn = Integer.MAX_VALUE;
            deathHandled.set(false);
            spentTurn = -1;
            deadOtherBots.clear();
            countedDeadBots.clear();
            arrivedDeaths.clear();
        }

        @Override
        public void onRoundEnded(RoundEndedEvent roundEndedEvent) {
            try {
                dispatchRoundEnded(roundEndedEvent);
            } finally {
                BotPeer.this.endRound();
            }
        }

        @Override
        public void onBulletFired(BulletFiredEvent bulletFiredEvent) {
            registerFiredBullet(bulletFiredEvent.getBullet());
        }
    }

    /**
     * Identical to {@link BotImpl}; the {@code dev.robocode.tankroyale.botapi.Droid} marker is
     * all {@code WebSocketHandler} checks.
     */
    private class DroidBotImpl extends BotImpl implements dev.robocode.tankroyale.botapi.Droid {
        DroidBotImpl(BotInfo botInfo) {
            super(botInfo);
        }
    }

    private static void log(String message) {
//        System.out.println(message);
    }

    @Override
    public void stopThread() {
        var run = roundRun;
        if (run != null) run.ended = true;
    }
}
