package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.HitBotEvent;
import dev.robocode.tankroyale.botapi.events.ScannedBotEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.HitRobotEvent;
import robocode.ScannedRobotEvent;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Acceptance evidence for EVT-039: the bearing and the distance of a scanned robot, and the bearing of a robot that was
 * run into, are seen from where the robot was in the turn of the event.
 * <p>
 * Directions are Tank Royale's here: 0 is east and they grow against the clock. The expected bearings are Classic's:
 * they grow with the clock.
 */
class SeenFromTest {

    private static final int MY_ID = 7;
    private static final int ENEMY_ID = 9;

    private RecordingBot bot;
    private StubRobot robot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create()
                .named(MY_ID, "sample.Mover")
                .named(ENEMY_ID, "sample.Target")
                .returning("getMyId", MY_ID);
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

    /** The enemy is at 330,440 in every event. */
    private static ScannedBotEvent scan(int turn) {
        return new ScannedBotEvent(turn, MY_ID, ENEMY_ID, 51, 330, 440, 5, 3);
    }

    private static HitBotEvent ram(int turn) {
        return new HitBotEvent(turn, ENEMY_ID, 51, 330, 440, true);
    }

    private <T> T told(Class<T> type) {
        var events = robot.handlerEvents();
        return type.cast(events.get(events.size() - 1));
    }

    @Test
    @DisplayName("EVT-039 positive: an event of this turn is seen from where the robot is")
    void testEVT039_UnitPositive_AnEventOfThisTurnIsSeenFromHere() {
        arrive(20, 300, 400, 90);
        arrive(21, 330, 400, 80); // the enemy is 40 straight up, and the robot points 10 degrees to the right of it

        peer.dispatchScannedRobotEvent(scan(21));
        assertEquals(-10, told(ScannedRobotEvent.class).getBearing(), 1e-9);
        assertEquals(40, told(ScannedRobotEvent.class).getDistance(), 1e-9);
        peer.dispatchHitRobotEvent(ram(21));
        assertEquals(-10, told(HitRobotEvent.class).getBearing(), 1e-9);
    }

    @Test
    @DisplayName("EVT-039 positive: the bearing is the short way round, also behind the robot")
    void testEVT039_UnitPositive_TheBearingIsTheShortWayRound() {
        arrive(21, 370, 440, 350); // the enemy is 40 to the west, and the robot points east, 10 degrees to the right

        peer.dispatchScannedRobotEvent(scan(21));
        assertEquals(170, told(ScannedRobotEvent.class).getBearing(), 1e-9);
    }

    @Test
    @DisplayName("EVT-039 negative: what the robot does after the event does not change what a late event says")
    void testEVT039_UnitNegative_LaterMovesDoNotChangeALateEvent() {
        arrive(21, 300, 400, 90); // the enemy is 50 away
        arrive(22, 330, 400, 80); // an event of turn 21 is handled a turn late

        double bearing = Math.toDegrees(Math.atan2(30, 40));
        peer.dispatchScannedRobotEvent(scan(21));
        assertEquals(bearing, told(ScannedRobotEvent.class).getBearing(), 1e-9);
        assertEquals(50, told(ScannedRobotEvent.class).getDistance(), 1e-9);
        peer.dispatchHitRobotEvent(ram(21));
        assertEquals(bearing, told(HitRobotEvent.class).getBearing(), 1e-9);

        bot.returning("getEvents", List.<BotEvent>of(scan(21), ram(21)));
        assertEquals(bearing, peer.getScannedRobotEvents().get(0).getBearing(), 1e-9);
        assertEquals(50, peer.getScannedRobotEvents().get(0).getDistance(), 1e-9);
        assertEquals(bearing, peer.getHitRobotEvents().get(0).getBearing(), 1e-9);
    }
}
