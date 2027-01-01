package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.Bot;
import dev.robocode.tankroyale.botapi.BotInfo;
import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.BulletState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitBotEvent;
import dev.robocode.tankroyale.botapi.events.HitByBulletEvent;
import dev.robocode.tankroyale.botapi.events.HitWallEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * Acceptance evidence for EVT-033 (the bearings of a bullet and a wall that hit the robot) and EVT-035 (a hit by a
 * bullet from a blocking fire is told in its own turn).
 * <p>
 * Directions are Tank Royale's here: 0 is east and they grow against the clock. The expected bearings are Classic's:
 * they grow with the clock.
 */
class HitInformationTest {

    private static final int MY_ID = 7;
    private static final int ENEMY_ID = 9;

    private RecordingBot bot;
    private StubRobot robot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create()
                .named(MY_ID, "sample.Mover")
                .named(ENEMY_ID, "sample.Shooter")
                .returning("getMyId", MY_ID)
                .returning("getArenaWidth", 800)
                .returning("getArenaHeight", 600)
                .returning("setFire", true);
        robot = new StubRobot();
        peer = new BotPeer(robot, bot.asBot());
    }

    /** The robot's state in a turn, as it arrives from the server. */
    private void arrive(int turn, double x, double y, double direction) {
        BotState state = new BotState(false, 100, x, y, direction, 11, 22, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        peer.recordArrivedTick(new TickEvent(turn, 1, state, List.of(), List.of()));
        bot.returning("getTurnNumber", turn).returning("getX", x).returning("getY", y).returning("getDirection", direction);
    }

    /** A bullet that flies in the given direction and is off the line through the middle of the robot. */
    private static HitByBulletEvent hitByBullet(int turn, double bulletDirection) {
        return new HitByBulletEvent(turn, new BulletState(5, ENEMY_ID, 2, 312, 285, bulletDirection, null), 10, 60);
    }

    private double bearingTold() {
        var events = robot.handlerEvents();
        Object event = events.get(events.size() - 1);
        return event instanceof robocode.HitWallEvent ? ((robocode.HitWallEvent) event).getBearing()
                : ((robocode.HitByBulletEvent) event).getBearing();
    }


    @Test
    @DisplayName("EVT-033 positive: a bullet's bearing is where it came from, against the heading before the turn")
    void testEVT033_UnitPositive_ABulletsBearingIsWhereItCameFrom() {
        arrive(20, 300, 300, 90); // north
        arrive(21, 300, 308, 80); // it has turned 10 degrees to the right

        peer.dispatchHitByBulletEvent(hitByBullet(21, 180)); // flies to the west, so it comes from the east

        assertEquals(90, bearingTold(), 1e-9);
    }

    @Test
    @DisplayName("EVT-033 positive: a wall's bearing points at the wall the robot hit")
    void testEVT033_UnitPositive_AWallsBearingPointsAtThatWall() {
        double[][] hits = { // x, y, direction, bearing
                {300, 582, 90, 0}, {300, 582, 70, -20}, {300, 18, 290, 20}, {18, 300, 160, -20}, {782, 300, 20, 20},
                {18, 30, 180, 0}, {782, 570, 30, 30}, // a side wall near a corner
                {18, 18, 225, -45}, {782, 582, 45, -45}, // into both walls of a corner, where Classic gives the bottom or the top
                {782, 582, 0, 0}, {18, 582, 180, 0}, {782, 18, 0, 0}, {18, 18, 180, 0}, {782, 582, 180, 180}, // along those
                {782, 582, 90, 0}, {18, 18, 270, 0}}; // along a side wall
        int turn = 30;
        for (double[] hit : hits) {
            arrive(++turn, hit[0], hit[1], hit[2]);
            peer.dispatchHitWallEvent(new HitWallEvent(turn));
            String where = "at " + hit[0] + "," + hit[1] + " direction " + hit[2];
            assertEquals(0, robocode.util.Utils.normalRelativeAngleDegrees(hit[3] - bearingTold()), 1e-9, where);
            bot.returning("getEvents", List.<BotEvent>of(new HitWallEvent(turn)));
            double listed = peer.getHitWallEvents().get(0).getBearing();
            assertEquals(0, robocode.util.Utils.normalRelativeAngleDegrees(hit[3] - listed), 1e-9, where + " in the list");
        }
    }

    @Test
    @DisplayName("EVT-033 positive: the event lists give the same bearings as the handlers")
    void testEVT033_UnitPositive_TheEventListsGiveTheSameBearings() {
        arrive(20, 300, 582, 90);
        arrive(21, 300, 582, 80);
        bot.returning("getEvents", List.<BotEvent>of(hitByBullet(21, 180), new HitWallEvent(21)));

        assertEquals(90, peer.getHitByBulletEvents().get(0).getBearing(), 1e-9);
        assertEquals(-10, peer.getHitWallEvents().get(0).getBearing(), 1e-9);
    }

    @Test
    @DisplayName("EVT-033 negative: what the robot does after the hit does not change the bearings of a late event")
    void testEVT033_UnitNegative_LaterMovesDoNotChangeTheBearings() {
        arrive(20, 300, 582, 90);
        arrive(21, 300, 582, 80);
        arrive(22, 30, 300, 170); // an event of turn 21 is handled a turn late

        peer.dispatchHitByBulletEvent(hitByBullet(21, 180));
        assertEquals(90, bearingTold(), 1e-9);
        peer.dispatchHitWallEvent(new HitWallEvent(21));
        assertEquals(-10, bearingTold(), 1e-9);
    }

    @Test
    @DisplayName("EVT-035 positive: a hit by a bullet from a returned fire() is told at once")
    void testEVT035_UnitPositive_AHitAfterFireReturnedIsToldAtOnce() {
        robocode.Bullet fired = fire(41, false);

        peer.dispatchBulletHitEvent(hit(14, 41));

        assertEquals(List.of("onBulletHit"), robot.handlerCalls());
        assertSame(fired, ((robocode.BulletHitEvent) robot.handlerEvents().get(0)).getBullet());
    }

    @Test
    @DisplayName("EVT-035 positive: a hit in the turn of the shot is told when the next blocking call sends its turn")
    void testEVT035_UnitPositive_AHitDuringFireIsToldAtTheNextBlockingCall() {
        robocode.Bullet fired = fire(41, true);
        assertEquals(List.of(), robot.handlerCalls());

        peer.sendTurn(() -> { }); // every blocking call sends its turns this way
        peer.sendTurn(() -> { });

        assertEquals(List.of("onBulletHit"), robot.handlerCalls());
        assertSame(fired, ((robocode.BulletHitEvent) robot.handlerEvents().get(0)).getBullet());
    }

    @Test
    @DisplayName("EVT-035 negative: a handler that waits for a turn during fire() is not told of that bullet's hit")
    void testEVT035_UnitNegative_AHandlerDuringFireDoesNotGetTheHeldHit() {
        bot.onCall("go", () -> {
            bot.onCall("go", null);
            register(41);
            peer.dispatchBulletHitEvent(hit(13, 41));
            peer.sendTurn(() -> { }); // the handler of another event of this turn makes a blocking call
            assertEquals(List.of(), robot.handlerCalls(), "fire() has not returned the bullet yet");
        });
        peer.fire(3);
        peer.sendTurn(() -> { });

        assertEquals(List.of("onBulletHit"), robot.handlerCalls());
    }

    @Test
    @DisplayName("EVT-035 negative: a held hit waits while a handler of a higher priority runs")
    void testEVT035_UnitNegative_AHeldHitWaitsForAHandlerOfAHigherPriority() throws ReflectiveOperationException {
        // With the Bot API's own queue, as in a battle, and a robot that is not in a team.
        var info = BotInfo.builder().setName("hits").setVersion("1").addAuthor("test").build();
        var realBot = new Bot(info) {
            private Runnable onGo = () -> { };

            @Override
            public void go() {
                onGo.run();
            }
        };
        peer = new BotPeer(robot, realBot);
        Object internals = BotApiTickHook.internals(realBot);
        invoke(internals, "setMyId", Integer.class, MY_ID);
        BotState state = new BotState(false, 100, 50, 60, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1,
                null, null, null, null, null, null, null, false);
        invoke(internals, "setTickEvent", TickEvent.class, new TickEvent(12, 1, state, List.of(), List.of()));
        realBot.onGo = () -> {
            register(41);
            peer.dispatchBulletHitEvent(hit(13, 41));
        };
        var queue = BotApiTickHook.dispatchContext(realBot);
        var event = new HitWallEvent(13);

        queue.runAs(event, 51, () -> { // onBulletHit has priority 50
            peer.fire(3);
            peer.sendTurn(() -> { });
            assertEquals(List.of(), robot.handlerCalls(), "a handler of a higher priority is running");
        });
        queue.runAs(event, 49, () -> peer.sendTurn(() -> { }));

        assertEquals(List.of("onBulletHit"), robot.handlerCalls());
    }

    private static void invoke(Object target, String name, Class<?> type, Object argument)
            throws ReflectiveOperationException {
        var method = target.getClass().getDeclaredMethod(name, type);
        method.setAccessible(true);
        method.invoke(target, argument);
    }

    private robocode.Bullet fire(int bulletId, boolean hitInTheSameTurn) {
        bot.onCall("go", () -> {
            register(bulletId);
            if (hitInTheSameTurn) peer.dispatchBulletHitEvent(hit(13, bulletId));
        });
        robocode.Bullet fired = peer.fire(3);
        bot.onCall("go", null);
        return fired;
    }

    private void register(int bulletId) {
        peer.registerFiredBullet(new BulletState(bulletId, MY_ID, 3, 0, 0, 30, null));
    }

    private static BulletHitBotEvent hit(int turn, int bulletId) {
        return new BulletHitBotEvent(turn, ENEMY_ID, new BulletState(bulletId, MY_ID, 3, 125, 345, 30, null), 16, 4);
    }
}
