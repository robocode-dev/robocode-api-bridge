package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BotState;
import dev.robocode.tankroyale.botapi.events.BotDeathEvent;
import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.DeathEvent;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.StatusEvent;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Acceptance evidence for TEAM-004: a team robot's {@code getOthers()} and its status count its
 * living teammates as well as its enemies, as Classic counts others, and fall as robots die.
 * <p>
 * Tank Royale's enemy count leaves teammates out, so a team robot of two teammates and three
 * enemies has five others in Classic but an enemy count of three. The enemy count is kept at
 * values that differ from every expected answer, so reading it back cannot pass. Up to 1.7.0, Tank
 * Royale's server counts the living teammates of a robot that has died as its enemies too; later servers do not.
 */
class TeamOthersCountTest {

    private static final int MY_ID = 7;
    private static final int TEAMMATE_A = 3;
    private static final int TEAMMATE_B = 4;
    private static final int ENEMY = 11;

    private RecordingBot bot;
    private StubRobot robot;
    private BotPeer peer;
    private int turn;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create()
                .returning("getMyId", MY_ID)
                .returning("getTeammateIds", Set.of(TEAMMATE_A, TEAMMATE_B))
                .returning("getEnemyCount", 3);
        robot = new StubRobot();
        peer = new BotPeer(robot, bot.asBot());
        turn = 1;
        bot.returning("getTurnNumber", turn);
    }

    private static BotState state(int enemyCount) {
        return new BotState(false, 90.0, 200.0, 300.0, 10.0, 20.0, 30.0, 0.0, 4.0, 0.0, 0.0, 0.0, 0.4,
                enemyCount, null, null, null, null, null, null, null, false);
    }

    /** Delivers the next turn's tick and returns the others count its status reported. */
    private int tick(int enemyCount, BotEvent... events) {
        turn++;
        peer.sendTurn(() -> {
            bot.returning("getTurnNumber", turn).returning("getEnemyCount", enemyCount);
            peer.dispatchStatusEvent(new TickEvent(turn, 1, state(enemyCount), List.of(), List.of(events)));
        });
        List<Object> handled = robot.handlerEvents();
        return ((StatusEvent) handled.get(handled.size() - 1)).getStatus().getOthers();
    }

    @Test
    @DisplayName("TEAM-004 positive: others counts living teammates and enemies, and falls as each dies")
    void testTEAM004_UnitPositive_OthersCountsLivingTeammatesAndFallsOnDeaths() {
        assertEquals(5, tick(3), "two teammates and three enemies in the status");
        assertEquals(5, peer.getOthers());

        assertEquals(4, tick(3, new BotDeathEvent(turn + 1, TEAMMATE_A)), "a teammate died");
        assertEquals(4, peer.getOthers());

        assertEquals(3, tick(2, new BotDeathEvent(turn + 1, ENEMY)), "an enemy died");
        assertEquals(3, peer.getOthers());
    }

    @Test
    @DisplayName("TEAM-004 negative: onDeath does not count the living teammates twice")
    void testTEAM004_UnitNegative_TheCountInOnDeathIsRight() {
        bot.returning("getVersion", "1.7.0");
        assertEquals(5, tick(3));

        peer.sendTurn(() -> {
            turn++;
            peer.recordArrivedTick(new TickEvent(turn, 1, state(4), List.of(),
                    List.of(new DeathEvent(turn), new BotDeathEvent(turn, ENEMY))));
            bot.returning("getTurnNumber", turn).returning("getEnemyCount", 4);
            peer.dispatchDeathEvent(new DeathEvent(turn)); // before the turn's tick, as the Bot API does
            assertEquals(4, peer.getOthers(), "two teammates and two enemies are left");
        });
        assertEquals(4, peer.getOthers());
    }

    @Test
    @DisplayName("TEAM-004 negative: onDeath does not leave the living teammates out on a server that counts only enemies")
    void testTEAM004_UnitNegative_TheCountInOnDeathIsRightOnNewerServers() {
        bot.returning("getVersion", "1.8.0");
        assertEquals(5, tick(3));

        peer.sendTurn(() -> {
            turn++;
            peer.recordArrivedTick(new TickEvent(turn, 1, state(2), List.of(),
                    List.of(new DeathEvent(turn), new BotDeathEvent(turn, ENEMY))));
            bot.returning("getTurnNumber", turn).returning("getEnemyCount", 2);
            peer.dispatchDeathEvent(new DeathEvent(turn));
            assertEquals(4, peer.getOthers(), "two teammates and two enemies are left");
        });
        assertEquals(4, peer.getOthers());
        assertEquals(3, tick(2, new BotDeathEvent(turn + 1, TEAMMATE_A)), "a teammate dies after the robot");
    }

    @Test
    @DisplayName("TEAM-004 negative: the robot's own death and a repeated death report do not lower the count")
    void testTEAM004_UnitNegative_OwnDeathAndRepeatedReportsAreNotCounted() {
        bot.returning("getVersion", "1.7.0");
        assertEquals(5, tick(3));
        assertEquals(4, tick(3, new BotDeathEvent(turn + 1, TEAMMATE_B)));
        assertEquals(4, tick(3, new BotDeathEvent(turn + 1, TEAMMATE_B)), "the same teammate reported dead again");
        assertEquals(4, tick(4, new DeathEvent(turn + 1)), "the robot's own death is not one of the others");
        assertEquals(4, peer.getOthers());
    }
}
