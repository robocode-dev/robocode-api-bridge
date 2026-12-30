package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BulletState;
import dev.robocode.tankroyale.botapi.events.BulletHitBotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitWallEvent;
import dev.robocode.tankroyale.botapi.events.HitByBulletEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.Bullet;
import robocode.BulletHitEvent;
import robocode.BulletMissedEvent;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for API-012 (a fired bullet is the same object in every later event about
 * it) and EVT-018 (a bullet's hit callback waits until the call that fired it has returned it).
 * <p>
 * The Bot API reports a fired bullet with its own identity one dispatch after the robot fired,
 * and a blocking {@code fire()} advances the turn inside the call, where the Bot API dispatches
 * that turn's events. These tests play the Bot API's part through the peer's package entry
 * points, with distinct ids, owners and positions so that a mix-up cannot pass.
 */
class FiredBulletTest {

    private static final int MY_ID = 7;
    private static final int ENEMY_ID = 9;

    private RecordingBot bot;
    private StubRobot robot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create()
                .named(MY_ID, "sample.Shooter")
                .named(ENEMY_ID, "sample.Target")
                .returning("getMyId", MY_ID)
                .returning("getX", 120.0)
                .returning("getY", 340.0)
                .returning("getGunDirection", 30.0)
                .returning("setFire", true)
                .returning("getTurnNumber", 12);
        robot = new StubRobot();
        peer = new BotPeer(robot, bot.asBot());
    }

    private static BulletState state(int bulletId, int ownerId, double power, double x, double y) {
        return new BulletState(bulletId, ownerId, power, x, y, 30.0, null);
    }

    /** Fires at the bot's current position, then reports the shot as the Bot API does. */
    private Bullet fireAt(double x, double y, int bulletId, double power) {
        bot.returning("getX", x).returning("getY", y);
        Bullet bullet = peer.setFire(power);
        peer.registerFiredBullet(state(bulletId, MY_ID, power, x, y));
        int turn = bot.asBot().getTurnNumber() + 1;
        peer.sendTurn(() -> bot.returning("getTurnNumber", turn)); // the gun has room for one shot a turn
        return bullet;
    }

    private <T> List<T> events(Class<T> type) {
        List<T> found = new ArrayList<>();
        for (Object event : robot.handlerEvents()) {
            if (type.isInstance(event)) found.add(type.cast(event));
        }
        return found;
    }

    @Test
    @DisplayName("API-012 positive: each fired bullet is the object its hit, miss and bullet-hit-bullet events carry")
    void testAPI012_UnitPositive_EveryLaterEventCarriesTheFiredBullet() {
        Bullet hits = fireAt(120, 340, 41, 1.5);
        Bullet misses = fireAt(220, 440, 42, 2.5);
        Bullet collides = fireAt(320, 540, 43, 0.5);

        peer.dispatchBulletHitEvent(new BulletHitBotEvent(13, ENEMY_ID, state(41, MY_ID, 1.5, 150, 360), 6.0, 54.0));
        peer.dispatchBulletMissedEvent(new BulletHitWallEvent(14, state(42, MY_ID, 2.5, 0, 470)));
        peer.dispatchBulletHitBulletEvent(new dev.robocode.tankroyale.botapi.events.BulletHitBulletEvent(
                15, state(43, MY_ID, 0.5, 330, 550), state(88, ENEMY_ID, 3.0, 331, 551)));

        BulletHitEvent hit = events(BulletHitEvent.class).get(0);
        assertSame(hits, hit.getBullet());
        assertEquals("sample.Target", hits.getVictim());
        assertFalse(hits.isActive(), "a bullet that hit is no longer active");
        assertSame(misses, events(BulletMissedEvent.class).get(0).getBullet());
        robocode.BulletHitBulletEvent collision = events(robocode.BulletHitBulletEvent.class).get(0);
        assertSame(collides, collision.getBullet());
        assertNotSame(collides, collision.getHitBullet());
        assertEquals(330.0, collides.getX(), "the fired bullet is updated to where it ended");
    }

    @Test
    @DisplayName("API-012 positive: a bullet fired with a blocking fire() is the object its hit event carries")
    void testAPI012_UnitPositive_BlockingFireReturnsTheBulletItsEventCarries() {
        bot.onCall("go", () -> peer.registerFiredBullet(state(51, MY_ID, 3.0, 120, 340)));
        Bullet fired = peer.fire(3.0);
        bot.onCall("go", null);

        // A hit on a bullet from a blocking fire() is held until the robot next executes (EVT-018).
        peer.dispatchBulletHitEvent(new BulletHitBotEvent(14, ENEMY_ID, state(51, MY_ID, 3.0, 160, 380), 16.0, 20.0));
        peer.execute();

        assertNotNull(fired);
        assertSame(fired, events(BulletHitEvent.class).get(0).getBullet());
    }

    @Test
    @DisplayName("API-012 negative: an enemy's bullet with the same id never becomes the robot's own bullet")
    void testAPI012_UnitNegative_AnotherRobotsBulletIsNotTheRobotsOwn() {
        Bullet mine = fireAt(120, 340, 61, 1.5);

        peer.dispatchHitByBulletEvent(new HitByBulletEvent(14, state(61, ENEMY_ID, 2.0, 125, 345), 10.0, 60.0));

        Bullet incoming = events(robocode.HitByBulletEvent.class).get(0).getBullet();
        assertNotSame(mine, incoming);
        assertEquals("sample.Target", incoming.getName());
        assertTrue(mine.isActive(), "the robot's own bullet is still in flight");
    }

    @Test
    @DisplayName("EVT-018 positive: a hit reported during a blocking fire() reaches the robot after fire() returned, with that bullet")
    void testEVT018_UnitPositive_HitDuringFireIsDeliveredAtTheNextExecution() {
        bot.onCall("go", () -> {
            peer.registerFiredBullet(state(71, MY_ID, 3.0, 120, 340));
            peer.dispatchBulletHitEvent(new BulletHitBotEvent(13, ENEMY_ID, state(71, MY_ID, 3.0, 125, 345), 16.0, 4.0));
        });
        Bullet fired = peer.fire(3.0);
        bot.onCall("go", null);
        assertTrue(events(BulletHitEvent.class).isEmpty(), "the hit was delivered before fire() returned");

        peer.execute();

        List<BulletHitEvent> hits = events(BulletHitEvent.class);
        assertEquals(1, hits.size(), "the held hit is delivered once");
        assertSame(fired, hits.get(0).getBullet());
    }

    @Test
    @DisplayName("EVT-018 negative: the hit callback does not run before fire() has returned its bullet")
    void testEVT018_UnitNegative_NoHitCallbackBeforeFireReturns() {
        List<String> seenDuringFire = new ArrayList<>();
        bot.onCall("go", () -> {
            peer.registerFiredBullet(state(81, MY_ID, 3.0, 120, 340));
            peer.dispatchBulletHitEvent(new BulletHitBotEvent(13, ENEMY_ID, state(81, MY_ID, 3.0, 125, 345), 16.0, 4.0));
            seenDuringFire.addAll(robot.handlerCalls());
        });

        peer.fire(3.0);

        assertFalse(seenDuringFire.contains("onBulletHit"), "onBulletHit ran inside fire(): " + seenDuringFire);
        assertFalse(robot.handlerCalls().contains("onBulletHit"), "onBulletHit ran before the robot used the returned bullet");
    }
}
