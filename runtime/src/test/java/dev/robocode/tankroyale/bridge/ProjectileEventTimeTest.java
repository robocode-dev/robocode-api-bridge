package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BulletState;
import dev.robocode.tankroyale.botapi.events.BulletHitBotEvent;
import dev.robocode.tankroyale.botapi.events.BulletHitWallEvent;
import dev.robocode.tankroyale.botapi.events.HitByBulletEvent;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.Event;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Acceptance evidence for API-011: bullet-missed, bullet-hit, hit-by-bullet and
 * bullet-hit-bullet events carry the Classic time of the turn they happened in.
 * <p>
 * Each event comes from a different Tank Royale turn, and none of them is the bot's current
 * turn, so an event stamped with the robot's clock, with the one-based turn, or with no time at
 * all fails.
 */
class ProjectileEventTimeTest {

    private static List<Long> deliverOneOfEach(int firstTurn) {
        RecordingBot bot = RecordingBot.create()
                .named(7, "sample.Shooter")
                .named(9, "sample.Target")
                .returning("getMyId", 7)
                .returning("getTurnNumber", firstTurn + 20);
        StubRobot robot = new StubRobot();
        BotPeer peer = new BotPeer(robot, bot.asBot());
        BulletState enemyBullet = new BulletState(5, 9, 2.0, 140, 260, 45.0, null);
        BulletState ownBullet = new BulletState(6, 7, 1.0, 300, 420, 135.0, null);

        peer.dispatchBulletMissedEvent(new BulletHitWallEvent(firstTurn, ownBullet));
        peer.dispatchBulletHitEvent(new BulletHitBotEvent(firstTurn + 1, 9, ownBullet, 4.0, 80.0));
        peer.dispatchHitByBulletEvent(new HitByBulletEvent(firstTurn + 2, enemyBullet, 10.0, 60.0));
        peer.dispatchBulletHitBulletEvent(new dev.robocode.tankroyale.botapi.events.BulletHitBulletEvent(
                firstTurn + 3, ownBullet, enemyBullet));

        assertEquals(List.of("onBulletMissed", "onBulletHit", "onHitByBullet", "onBulletHitBullet"), robot.handlerCalls());
        return robot.handlerEvents().stream().map(e -> ((Event) e).getTime()).collect(Collectors.toList());
    }

    @Test
    @DisplayName("API-011 positive: each projectile event carries the Classic time of its own turn")
    void testAPI011_UnitPositive_ProjectileEventsCarryTheirTurnsClassicTime() {
        assertEquals(List.of(16L, 17L, 18L, 19L), deliverOneOfEach(17));
    }

    @Test
    @DisplayName("API-011 negative: a projectile event in the first turn is not given Tank Royale's one-based turn")
    void testAPI011_UnitNegative_FirstTurnProjectileEventIsTimeZero() {
        assertEquals(List.of(0L, 1L, 2L, 3L), deliverOneOfEach(1));
    }
}
