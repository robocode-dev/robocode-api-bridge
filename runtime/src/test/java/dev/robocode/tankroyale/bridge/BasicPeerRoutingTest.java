package dev.robocode.tankroyale.bridge;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.util.List;
import java.util.stream.Collectors;

import static java.lang.Math.PI;
import static java.lang.Math.toRadians;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for the {@code IBasicRobotPeer} half of ROUTE — movement, turning,
 * firing, colours, and the state a robot reads back.
 *
 * Every assertion names the Bot API call and the argument. That is the whole point: a
 * conversion test can prove degrees become radians correctly while the value still arrives
 * at the wrong Bot API method, and a battle can only report that the score differed.
 */
class BasicPeerRoutingTest {

    private static final double EPSILON = 1e-9;

    private RecordingBot bot;
    private BotPeer peer;

    @BeforeEach
    void setUp() {
        bot = RecordingBot.create();
        peer = new BotPeer(new StubRobot(), bot.asBot());
        bot.clear(); // construction sets event priorities; a test asserts on what it does
    }

    @Test
    @DisplayName("ROUTE-001 positive: blocking movement and turns reach their Bot API calls in degrees")
    void testROUTE001_UnitPositive_RoutesBlockingMovementAndTurnsInDegrees() {
        peer.move(150);
        assertEquals(150.0, bot.onlyCall("setForward").doubleArg(0), EPSILON);

        bot.clear();
        peer.turnBody(toRadians(90));
        assertEquals(90.0, bot.onlyCall("setTurnRight").doubleArg(0), EPSILON,
                "the peer takes radians and the Bot API takes degrees");

        bot.clear();
        peer.turnGun(toRadians(45));
        assertEquals(45.0, bot.onlyCall("setTurnGunRight").doubleArg(0), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-001 positive: a negative turn keeps its sign rather than reversing")
    void testROUTE001_UnitPositive_PreservesTurnDirection() {
        peer.turnBody(toRadians(-90));
        assertEquals(-90.0, bot.onlyCall("setTurnRight").doubleArg(0), EPSILON);

        bot.clear();
        peer.move(-100);
        assertEquals(-100.0, bot.onlyCall("setForward").doubleArg(0), EPSILON,
                "moving back is negative distance, not a different call");
    }

    @Test
    @DisplayName("ROUTE-001 negative: a turn does not reach the movement call, nor the gun the body")
    void testROUTE001_UnitNegative_DoesNotCrossMovementAndTurnChannels() {
        peer.turnBody(toRadians(30));
        assertTrue(!bot.called("setForward"), "turning the body must not move it: " + bot.names());
        assertTrue(!bot.called("setTurnGunRight"), "turning the body must not turn the gun");

        bot.clear();
        peer.turnGun(toRadians(30));
        assertTrue(!bot.called("setTurnRight"), "turning the gun must not turn the body");
        assertTrue(!bot.called("setTurnRadarRight"), "turning the gun must not turn the radar");
    }

    @Test
    @DisplayName("ROUTE-014 positive: firing routes to the Bot API with a power within the limits unchanged")
    void testROUTE014_UnitPositive_RoutesFiringWithPowerUnchanged() {
        peer.setFire(2.5);
        assertEquals(2.5, bot.onlyCall("setFire").doubleArg(0), EPSILON,
                "power is the same quantity in both engines and must not be scaled");
    }

    @Test
    @DisplayName("ROUTE-014 negative: firing does not move or turn the robot")
    void testROUTE014_UnitNegative_FiringTouchesNoMovementCall() {
        peer.setFire(1.0);

        assertTrue(!bot.called("forward") && !bot.called("setForward"), bot.names());
        assertTrue(!bot.called("setTurnRight"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-014 positive: a power outside classic's limits fires with the nearest limit")
    void testROUTE014_UnitPositive_FiresWithinClassicsPowerLimits() {
        bot.returning("setFire", true);

        assertEquals(3.0, peer.setFire(98).getPower(), EPSILON, "the robot's bullet has the power it is fired with");
        assertEquals(3.0, bot.onlyCall("setFire").doubleArg(0), EPSILON,
                "Tank Royale takes the whole requested power from the robot's energy");

        bot.clear();
        assertEquals(3.0, peer.setFire(Double.POSITIVE_INFINITY).getPower(), EPSILON);
        assertEquals(3.0, bot.onlyCall("setFire").doubleArg(0), EPSILON);

        bot.clear();
        assertEquals(0.1, peer.setFire(-5).getPower(), EPSILON);
        assertEquals(0.1, bot.onlyCall("setFire").doubleArg(0), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-014 positive: a shot that costs more than the energy left is fired with that energy")
    void testROUTE014_UnitPositive_FiresWithTheEnergyLeft() {
        bot.returning("setFire", true);
        for (double energy : new double[] {0.4, 3.0}) {
            bot.returning("getEnergy", energy);
            bot.clear();

            assertEquals(energy, peer.setFire(3).getPower());
            assertEquals(energy, bot.onlyCall("setFire").doubleArg(0));
        }
    }

    @Test
    @DisplayName("ROUTE-014 positive: a robot whose energy runs out has nothing left to do when its turn returns")
    void testROUTE014_UnitPositive_CancelsWhatIsLeftWhenTheEnergyRunsOut() {
        peer.sendTurn(() -> {
            bot.clear();
            bot.returning("getEnergy", 5e-7);
        });

        for (String part : new String[] {"setForward", "setTurnRight", "setTurnGunRight", "setTurnRadarRight"}) {
            assertEquals(0.0, bot.onlyCall(part).doubleArg(0), EPSILON,
                    "the Bot API's blocking calls wait for what is left, and the server no longer turns the robot");
        }
    }

    @Test
    @DisplayName("ROUTE-014 positive: a robot without energy cannot start a move")
    void testROUTE014_UnitPositive_CancelsWhatARobotWithoutEnergyStarts() {
        bot.returning("getEnergy", 0.0);
        peer.setMove(100);
        peer.execute();

        List<Double> moves = bot.calls().stream().filter(call -> call.name.equals("setForward"))
                .map(call -> call.doubleArg(0)).collect(Collectors.toList());
        assertEquals(List.of(100.0, 0.0), moves);
    }

    @Test
    @DisplayName("ROUTE-014 positive: a blocking move ends when the energy runs out while the robot drives")
    void testROUTE014_UnitPositive_BlockingMoveEndsWhenTheEnergyRunsOut() {
        bot.returning("isRunning", true).returning("getSpeed", 8.0).returning("getDistanceRemaining", 50.0);
        int[] turns = {0};
        bot.onCall("go", () -> {
            if (++turns[0] == 3) bot.returning("getEnergy", 5e-7).returning("getDistanceRemaining", 0.0);
            assertTrue(turns[0] <= 3, "the server goes on reporting the velocity, so waiting for it never ends");
        });

        peer.move(100);

        assertEquals(3, turns[0]);
    }

    @Test
    @DisplayName("ROUTE-001 positive: a blocking move ends when the distance is covered, whatever the speed")
    void testROUTE001_UnitPositive_BlockingMoveEndsWhenTheDistanceIsCovered() {
        bot.returning("isRunning", true).returning("getSpeed", 8.0).returning("getDistanceRemaining", 12.0);
        int[] turns = {0};
        bot.onCall("go", () -> {
            turns[0]++;
            if (turns[0] == 2) bot.returning("getDistanceRemaining", 0.0);
        });

        peer.move(100);

        assertEquals(2, turns[0]);
        assertEquals(100.0, bot.onlyCall("setForward").doubleArg(0), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-027 positive: a turn that Classic's rounding leaves a little of takes one turn more")
    void testROUTE027_UnitPositive_TheRestOfClassicsRoundingTakesATurn() {
        assertEquals(19, turnsOfGunTurn(360), "18 turns of 20 degrees leave a little in radians");
        assertEquals(19, turnsOfGunTurn(-360));
        assertEquals(19, turnsOfBodyTurn(180), "18 turns of 10 degrees too");
        assertEquals(19, turnsOf(180, 10, "getTurnRemaining", () -> peer.turnAndMove(0, toRadians(180))), "a JuniorRobot's too");
        assertEquals(2, turnsOfGunTurn(20.000001), "the Bot API calls so little done, and Classic does not");
    }

    @Test
    @DisplayName("ROUTE-027 negative: a turn that comes out even takes no turn more")
    void testROUTE027_UnitNegative_AnEvenTurnTakesNoTurnMore() {
        assertEquals(1, turnsOfGunTurn(20));
        assertEquals(9, turnsOfGunTurn(180));
        assertEquals(5, turnsOfGunTurn(90), "the last turn is shorter");
        assertEquals(9, turnsOfBodyTurn(90));
    }

    private int turnsOfGunTurn(double degrees) {
        return turnsOf(degrees, 20, "getGunTurnRemaining", () -> peer.turnGun(toRadians(degrees)));
    }

    private int turnsOfBodyTurn(double degrees) {
        return turnsOf(degrees, 10, "getTurnRemaining", () -> peer.turnBody(toRadians(degrees)));
    }

    /** The Bot API calls a turn done when less than this is left of it. */
    private static double left(double degrees) {
        return degrees < .00001 ? 0 : degrees;
    }

    /** Plays the server, which turns the robot by the given degrees in each turn. */
    private int turnsOf(double degrees, double rate, String remaining, Runnable call) {
        int[] turns = {0};
        bot.returning("isRunning", true).returning("getTurnNumber", 1).returning("getMaxTurnRate", 10.0)
                .returning(remaining, degrees);
        bot.onCall("go", () -> bot.returning("getTurnNumber", ++turns[0] + 1)
                .returning(remaining, left(Math.abs(degrees) - turns[0] * rate)));
        call.run();
        bot.onCall("go", null);
        return turns[0];
    }

    @Test
    @DisplayName("ROUTE-014 negative: a robot with little energy goes on with what it is doing")
    void testROUTE014_UnitNegative_KeepsWhatIsLeftWhileThereIsEnergy() {
        bot.returning("getEnergy", 0.01);
        peer.sendTurn(() -> { });
        peer.execute();

        assertTrue(!bot.called("setForward") && !bot.called("setTurnRight"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-014 negative: a robot without the energy for the smallest shot does not fire")
    void testROUTE014_UnitNegative_DoesNotFireWithoutEnergyForTheSmallestShot() {
        bot.returning("setFire", true).returning("getEnergy", 0.05);
        assertNull(peer.setFire(1));

        bot.returning("getEnergy", 0.0);
        assertNull(peer.setFire(0.1));

        assertTrue(!bot.called("setFire"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-014 positive: queued NaN fire is ignored at the classic bridge boundary")
    void testROUTE014_UnitPositive_IgnoresNaNQueuedFire() {
        assertNull(peer.setFire(Double.NaN));

        assertTrue(!bot.called("setFire"), "NaN must not reach the strict Bot API validator: " + bot.names());
        assertTrue(!bot.called("go"), "queued fire must not complete the turn: " + bot.names());
    }

    @Test
    @DisplayName("ROUTE-003 positive: each colour reaches its own Bot API setter")
    void testROUTE003_UnitPositive_RoutesEachColourToItsOwnSetter() {
        peer.setBodyColor(Color.RED);
        assertTrue(bot.called("setBodyColor"), bot.names());

        bot.clear();
        peer.setGunColor(Color.GREEN);
        // Tank Royale calls the gun a turret; the peer must bridge the naming rather than
        // fall through to the body colour, which would be invisible in any battle.
        assertTrue(bot.called("setTurretColor"), "gun colour routes to the turret: " + bot.names());
        assertTrue(!bot.called("setBodyColor"), "and not to the body");

        bot.clear();
        peer.setRadarColor(Color.BLUE);
        assertTrue(bot.called("setRadarColor"), bot.names());

        bot.clear();
        peer.setBulletColor(Color.WHITE);
        assertTrue(bot.called("setBulletColor"), bot.names());

        bot.clear();
        peer.setScanColor(Color.YELLOW);
        assertTrue(bot.called("setScanColor"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-003 negative: setting one colour sets no other")
    void testROUTE003_UnitNegative_SettingOneColourLeavesTheOthersAlone() {
        peer.setRadarColor(Color.BLUE);

        assertTrue(!bot.called("setBodyColor"), bot.names());
        assertTrue(!bot.called("setTurretColor"), bot.names());
        assertTrue(!bot.called("setBulletColor"), bot.names());
        assertTrue(!bot.called("setScanColor"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-004 positive: state getters read the matching Bot API value")
    void testROUTE004_UnitPositive_ReadsStateFromTheMatchingBotApiValue() {
        bot.returning("getEnergy", 63.5)
           .returning("getX", 210.0)
           .returning("getY", 340.0)
           .returning("getSpeed", 7.5)
           .returning("getGunHeat", 1.25)
           .returning("getTurnNumber", 91)
           .returning("getEnemyCount", 6)
           .returning("getArenaWidth", 1000)
           .returning("getArenaHeight", 800);

        assertEquals(63.5, peer.getEnergy(), EPSILON);
        assertEquals(210.0, peer.getX(), EPSILON);
        assertEquals(340.0, peer.getY(), EPSILON);
        assertEquals(7.5, peer.getVelocity(), EPSILON, "velocity reads the Bot API's speed");
        assertEquals(1.25, peer.getGunHeat(), EPSILON);
        assertEquals(90L, peer.getTime());
        assertEquals(6, peer.getOthers());
        assertEquals(1000.0, peer.getBattleFieldWidth(), EPSILON);
        assertEquals(800.0, peer.getBattleFieldHeight(), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-004 positive: headings convert from the Bot API's frame into Robocode's")
    void testROUTE004_UnitPositive_ConvertsHeadingsIntoTheRobocodeFrame() {
        bot.returning("getDirection", 0.0)        // east
           .returning("getGunDirection", 90.0)    // north
           .returning("getRadarDirection", 180.0); // west

        assertEquals(toRadians(90), peer.getBodyHeading(), EPSILON, "east is 90 to a robot");
        assertEquals(toRadians(0), peer.getGunHeading(), EPSILON, "north is 0");
        assertEquals(toRadians(270), peer.getRadarHeading(), EPSILON, "west is 270");
    }

    @Test
    @DisplayName("ROUTE-004 negative: a heading getter does not return another component's heading")
    void testROUTE004_UnitNegative_DoesNotConfuseBodyGunAndRadarHeadings() {
        bot.returning("getDirection", 10.0)
           .returning("getGunDirection", 20.0)
           .returning("getRadarDirection", 30.0);

        // Three getters of the same type reading three near-identical Bot API values is the
        // shape AN-005 was: a swap there is invisible in every battle.
        assertEquals(AngleConverter.toRobocodeHeadingRad(10.0), peer.getBodyHeading(), EPSILON);
        assertEquals(AngleConverter.toRobocodeHeadingRad(20.0), peer.getGunHeading(), EPSILON);
        assertEquals(AngleConverter.toRobocodeHeadingRad(30.0), peer.getRadarHeading(), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-004 positive: remaining turn amounts convert to radians without crossing")
    void testROUTE004_UnitPositive_ConvertsRemainingTurnAmountsWithoutCrossingThem() {
        bot.returning("getDistanceRemaining", 55.0)
           .returning("getTurnRemaining", 30.0)
           .returning("getGunTurnRemaining", 60.0)
           .returning("getRadarTurnRemaining", 120.0);

        assertEquals(55.0, peer.getDistanceRemaining(), EPSILON, "a distance stays a distance");

        // Negated, because the two engines disagree about which way is positive. Tank
        // Royale's documentation is explicit: a positive turn remaining means turning left.
        // Robocode's is positive for a right turn. A remainder is a signed rotation, so
        // crossing the frame flips it -- unlike a command such as turnRight, which names its
        // own direction and needs no flip.
        assertEquals(toRadians(-30), peer.getBodyTurnRemaining(), EPSILON);
        assertEquals(toRadians(-60), peer.getGunTurnRemaining(), EPSILON);
        assertEquals(toRadians(-120), peer.getRadarTurnRemaining(), EPSILON);
    }

    @Test
    @DisplayName("ROUTE-001 positive: execute and rescan route to their Bot API equivalents")
    void testROUTE001_UnitPositive_RoutesExecuteAndRescan() {
        peer.execute();
        assertTrue(bot.called("go"), "execute completes the turn: " + bot.names());

        bot.clear();
        peer.rescan();
        assertTrue(bot.called("rescan"), bot.names());
    }

    @Test
    @DisplayName("ROUTE-004 positive: the graphics surface is available without touching the Bot API")
    void testROUTE004_UnitPositive_ProvidesGraphicsWithoutCallingTheBotApi() {
        assertNotNull(peer.getGraphics(), "a robot that paints must get a surface");
    }

    @Test
    @DisplayName("ROUTE-001 negative: reading state issues no command")
    void testROUTE001_UnitNegative_ReadingStateIssuesNoCommand() {
        peer.getEnergy();
        peer.getX();
        peer.getBodyHeading();
        peer.getTime();

        for (RecordingBot.Call call : bot.calls()) {
            assertTrue(call.name.startsWith("get"),
                    "reading state must not command the bot, but saw: " + call);
        }
    }

    @Test
    @DisplayName("ROUTE-001 positive: a full circle in radians becomes 360 degrees, not 6.28")
    void testROUTE001_UnitPositive_ConvertsAFullCircleRatherThanPassingRadiansThrough() {
        peer.turnBody(2 * PI);

        // The failure this catches is passing radians into a degrees parameter: the robot
        // would turn about six degrees instead of a full circle, every time, forever.
        assertEquals(360.0, bot.onlyCall("setTurnRight").doubleArg(0), EPSILON);
    }
}
