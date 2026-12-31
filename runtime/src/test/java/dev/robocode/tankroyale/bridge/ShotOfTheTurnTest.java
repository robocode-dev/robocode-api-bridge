package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.Condition;
import dev.robocode.tankroyale.botapi.events.TickEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import robocode.AdvancedRobot;
import robocode.StatusEvent;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** ROUTE-024: a shot changes the energy and the gun heat a robot reads at once, until the server's numbers contain it. */
class ShotOfTheTurnTest {

    private static final double EPSILON = 1e-9;

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create().returning("setFire", true).returning("getEnergy", 50.0)
                .returning("getTurnNumber", 10);
        // The Bot API keeps the firepower until a tick reports the shot as fired; see nextTurn()
        bot.onCall("setFire", () -> {
            var calls = bot.calls();
            bot.returning("getFirepower", calls.get(calls.size() - 1).doubleArg(0));
        });
        peer = new BotPeer(new StubRobot(), bot.asBot());
        peer.beginRoundRun();
        bot.clear();
    }

    @Test
    @DisplayName("ROUTE-024 positive: a shot costs its energy and heats the gun at once")
    void testROUTE024_UnitPositive_AShotCountsAtOnce() {
        assertEquals(2.0, peer.setFire(2).getPower(), EPSILON);

        assertReads(48, 1.4);
    }

    @Test
    @DisplayName("ROUTE-024 positive: the shot costs the power it is fired with, not the power asked for")
    void testROUTE024_UnitPositive_AShotCostsThePowerItIsFiredWith() {
        peer.setFire(98);
        assertReads(47, 1.6);
    }

    @Test
    @DisplayName("ROUTE-024 positive: a shot with the last energy leaves exactly none")
    void testROUTE024_UnitPositive_TheLastShotLeavesNoEnergy() {
        bot.returning("getEnergy", 1.5);
        assertEquals(1.5, peer.setFire(3).getPower());
        assertEquals(0.0, peer.getEnergy());
    }

    @Test
    @DisplayName("ROUTE-024 positive: a second shot in the turn is refused, and the first stays as it was")
    void testROUTE024_UnitPositive_ASecondShotInTheTurnIsRefused() {
        peer.setFire(1);
        assertNull(peer.setFire(3));

        assertEquals(1.0, bot.onlyCall("setFire").doubleArg(0), EPSILON);
        assertReads(49, 1.2);
    }

    @Test
    @DisplayName("ROUTE-024 positive: the next turn shows the server's numbers alone, and has room for a new shot")
    void testROUTE024_UnitPositive_TheNextTurnShowsTheServersNumbers() {
        peer.setFire(3);
        peer.sendTurn(() -> nextTurn(47, 0));

        assertReads(47, 0);
        assertNotNull(peer.setFire(1));
        assertReads(46, 1.2);
    }

    @Test
    @DisplayName("ROUTE-024 positive: a handler of the next turn sees the server's numbers, and its own shot counts after it")
    void testROUTE024_UnitPositive_AHandlerOfTheNextTurnSeesTheServersNumbers() {
        List<Double> read = new ArrayList<>();
        AdvancedRobot robot = new AdvancedRobot() {
            @Override
            public void onStatus(StatusEvent event) {
                read.add(peer.getEnergy());
                peer.setFire(2);
                read.add(peer.getEnergy());
            }
        };
        peer = new BotPeer(robot, bot.asBot());
        peer.beginRoundRun();
        peer.setFire(3);
        peer.sendTurn(() -> {
            nextTurn(47, 0);
            peer.dispatchStatusEvent(new TickEvent(11, 1, null, List.of(), List.of()));
        });

        assertEquals(List.of(47.0, 45.0), read);
        assertReads(45, 1.4);
    }

    @Test
    @DisplayName("ROUTE-024 positive: a custom condition of the next turn is tested against the server's numbers")
    void testROUTE024_UnitPositive_AConditionOfTheNextTurnSeesTheServersNumbers() {
        List<Double> read = new ArrayList<>();
        peer.addCustomEvent(new robocode.Condition("reads the energy") {
            @Override
            public boolean test() {
                read.add(peer.getEnergy());
                return false;
            }
        });
        Condition condition = (Condition) bot.onlyCall("addCustomEvent").args[0];
        peer.setFire(3);
        peer.sendTurn(() -> {
            nextTurn(47, 0);
            condition.test();
        });

        assertEquals(List.of(47.0), read);
    }

    @Test
    @DisplayName("ROUTE-024 negative: events handled before the turn is sent do not forget the shot")
    void testROUTE024_UnitNegative_TheShotCountsUntilTheTurnIsSent() {
        List<Double> read = new ArrayList<>();
        peer.setFire(3);
        peer.sendTurn(() -> {
            read.add(peer.getEnergy());
            assertNull(peer.setFire(1));
            nextTurn(47, 0);
        });

        assertEquals(List.of(47.0), read);
        assertReads(47, 0);
    }

    @Test
    @DisplayName("ROUTE-024 negative: a call that sent nothing itself does not forget a shot from a handler in it")
    void testROUTE024_UnitNegative_AnOuterCallKeepsTheShotOfItsHandler() {
        // The Bot API first dispatches what is still queued for the turn. A handler that sends the turn itself goes on
        // in the next one, and the call around it then has nothing left to send.
        peer.sendTurn(() -> {
            peer.sendTurn(() -> nextTurn(50, 0));
            peer.setFire(2);
        });

        assertReads(48, 1.4);
        assertNull(peer.setFire(1));
        peer.sendTurn(() -> nextTurn(48, 0));
        assertReads(48, 0);
    }

    @Test
    @DisplayName("ROUTE-024 negative: a shot the server has reported is not counted again")
    void testROUTE024_UnitNegative_AShotTheServerReportedIsNotCountedAgain() {
        // After two turns sent by a handler the call around it sends the third, and returns before that turn is over
        peer.sendTurn(() -> {
            peer.sendTurn(() -> nextTurn(50, 0));
            peer.sendTurn(() -> nextTurn(50, 0));
            peer.setFire(2);
        });
        assertReads(48, 1.4);
        assertNull(peer.setFire(1));

        // The robot thinks for longer than the turn, so the next tick arrives before its next call
        nextTurn(48, 1.3);
        assertReads(48, 1.3);
    }

    @Test
    @DisplayName("ROUTE-024 negative: a shot that is not sent yet still counts when a tick arrives")
    void testROUTE024_UnitNegative_AnUnsentShotCountsWhenATickArrives() {
        peer.setFire(2);
        turnWithoutTheShot(50);

        assertReads(48, 1.4);
        assertNull(peer.setFire(1));
    }

    @Test
    @DisplayName("ROUTE-024 negative: a shot that reaches the server a turn late does not give its energy back meanwhile")
    void testROUTE024_UnitNegative_ALateShotCountsUntilItIsFired() {
        peer.setFire(2);
        peer.sendTurn(() -> turnWithoutTheShot(50));

        assertReads(48, 1.4);
        assertNull(peer.setFire(1));
        peer.sendTurn(() -> nextTurn(48, 1.4));
        assertReads(48, 1.4);
    }

    @Test
    @DisplayName("ROUTE-024 negative: a shot the server refuses, as the robot has lost the energy for it, is not counted")
    void testROUTE024_UnitNegative_AShotTheRobotCanNoLongerPayIsNotCounted() {
        peer.setFire(3);
        peer.sendTurn(() -> turnWithoutTheShot(1));

        assertReads(1, 0);
        assertEquals(0.5, peer.setFire(0.5).getPower(), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-024 negative: a shot the robot has lost the energy for meanwhile, which the server refuses, is not counted")
    void testROUTE024_UnitNegative_AShotTheRobotHasLostTheEnergyForIsNotCounted() {
        peer.setFire(3);
        peer.sendTurn(() -> turnWithoutTheShot(2));

        assertReads(2, 0);
        assertNotNull(peer.setFire(3));
    }

    @Test
    @DisplayName("ROUTE-024 positive: each turn a handler sends forgets its own shot")
    void testROUTE024_UnitPositive_EachTurnAHandlerSendsForgetsItsShot() {
        List<Double> read = new ArrayList<>();
        peer.setFire(3);
        peer.sendTurn(() -> {
            nextTurn(47, 0);
            peer.sendTurn(() -> nextTurn(47, 0));
            read.add(peer.getEnergy());
            peer.setFire(1);
            peer.sendTurn(() -> nextTurn(46, 0));
            read.add(peer.getEnergy());
            peer.setFire(2);
        });

        assertEquals(List.of(47.0, 46.0), read);
        assertReads(44, 1.4);
    }

    @Test
    @DisplayName("ROUTE-024 negative: a shot the Bot API refuses changes nothing")
    void testROUTE024_UnitNegative_ARefusedShotChangesNothing() {
        bot.returning("setFire", false).returning("getGunHeat", 0.7).onCall("setFire", null);
        assertNull(peer.setFire(3));
        assertReads(50, 0.7);
    }

    @Test
    @DisplayName("ROUTE-024 negative: a shot from the last turn of a round is forgotten when the next round starts")
    void testROUTE024_UnitNegative_ANewRoundForgetsTheShot() {
        peer.setFire(3);
        bot.returning("getEnergy", 100.0).returning("getTurnNumber", 1).returning("getGunHeat", 3.0); // a round starts hot
        peer.beginRoundRun();
        assertReads(100, 3);
    }

    @Test
    @DisplayName("ROUTE-024 negative: the robot's status keeps the numbers of its turn")
    void testROUTE024_UnitNegative_TheStatusKeepsTheNumbersOfItsTurn() {
        peer.setFire(3);
        assertEquals(50.0, IBotToRobotStatusMapper.map(bot.asBot()).getEnergy(), EPSILON);
    }

    /** A tick that reports the shot, so that the Bot API clears the firepower. */
    private void nextTurn(double energy, double gunHeat) {
        turnWithoutTheShot(energy);
        bot.returning("getGunHeat", gunHeat).returning("getFirepower", 0.0);
    }

    /** A tick for a turn that ended before the shot reached the server. */
    private void turnWithoutTheShot(double energy) {
        bot.returning("getTurnNumber", bot.asBot().getTurnNumber() + 1).returning("getEnergy", energy);
    }

    private void assertReads(double energy, double gunHeat) {
        assertEquals(energy, peer.getEnergy(), EPSILON, "energy");
        assertEquals(gunHeat, peer.getGunHeat(), EPSILON, "gun heat");
    }
}
