package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.BotException;
import dev.robocode.tankroyale.botapi.IBot;
import robocode.RobotStatus;

import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeHeadingRad;
import static java.lang.Math.toRadians;

final class IBotToRobotStatusMapper {

    /** The heat of every gun at the start of a round, in both engines. */
    private static final double START_GUN_HEAT = 3;

    interface OthersResolver {
        int getClassicOthers();
    }

    public static robocode.RobotStatus map(IBot bot) {
        return map(bot, toRobocodeTime(bot.getTurnNumber()));
    }

    static long toRobocodeTime(long tankRoyaleTurn) {
        // Tank Royale starts turn numbers at 1; Classic's first robot time is 0.
        return Math.max(0, tankRoyaleTurn - 1);
    }

    /**
     * Tank Royale reports a destroyed bot's energy below zero, where Classic reports 0 (PHY-010). The server
     * also counts a remainder this small as none.
     */
    static double toRobocodeEnergy(double tankRoyaleEnergy) {
        return tankRoyaleEnergy < 1E-6 ? 0 : tankRoyaleEnergy;
    }

    /**
     * Tank Royale stops a living bot without energy at once, but goes on reporting the velocity it had (PHY-010). A
     * destroyed bot has negative energy, and Classic too reports the velocity it had when it was destroyed.
     */
    static double toRobocodeVelocity(double tankRoyaleSpeed, double tankRoyaleEnergy) {
        return tankRoyaleEnergy >= 0 && toRobocodeEnergy(tankRoyaleEnergy) == 0 ? 0 : tankRoyaleSpeed;
    }

    /**
     * Classic shows a robot the heat of 3 in a round's first turn, and cools the gun after it. Tank Royale has cooled the
     * gun once by then, so its gun is ready a turn earlier (ROUTE-029). While the heat is the one the round started with,
     * less one cooling for every turn, the robot therefore gets the heat of the turn before. That changes nothing after a
     * shot, or on a server that starts a round as Classic does.
     */
    static double toRobocodeGunHeat(IBot bot) {
        double heat = bot.getGunHeat();
        int turn;
        double coolingRate;
        try {
            turn = bot.getTurnNumber();
            coolingRate = bot.getGunCoolingRate();
        } catch (BotException noCurrentTickOrGame) {
            return heat;
        }
        double turnBefore = START_GUN_HEAT;
        double startHeat = START_GUN_HEAT;
        for (int cooled = 0; cooled < turn && turnBefore > 0; cooled++) {
            turnBefore = startHeat;
            startHeat = Math.max(0, startHeat - coolingRate); // in steps, which round as the engines' do
        }
        // Once the gun has been ready, the heat is the server's to the last bit: a rest from rounding still costs a turn
        return turnBefore > 0 && Math.abs(heat - startHeat) < 1E-6 ? turnBefore : heat;
    }

    public static robocode.RobotStatus map(IBot bot, long time) {
        return map(bot, time, bot instanceof OthersResolver
                ? ((OthersResolver) bot).getClassicOthers() : bot.getEnemyCount());
    }

    /** Maps the status with the others count the caller computed, as Classic counts others. */
    static robocode.RobotStatus map(IBot bot, long time, int others) {
        return new RobotStatus(
                toRobocodeEnergy(bot.getEnergy()),
                bot.getX(),
                bot.getY(),
                toRobocodeHeadingRad(bot.getDirection()),
                toRobocodeHeadingRad(bot.getGunDirection()),
                toRobocodeHeadingRad(bot.getRadarDirection()),
                toRobocodeVelocity(bot.getSpeed(), bot.getEnergy()),
                // Negated, because the engines disagree about which way is positive: Tank
                // Royale reports a positive turn remaining when turning left, Robocode when
                // turning right. A remainder is a signed rotation, so crossing the frame
                // flips it -- unlike a command such as turnRight, which names its direction.
                // BotPeer's own getters negate; this path did not, so the same quantity had
                // opposite signs depending on whether a robot read it directly or from its
                // status (AN-007).
                //
                // RobotStatus also takes radar before gun here, unlike the body/gun/radar
                // order it uses for the headings above. Classic's constructor is the same
                // shape, and ARCH-002 fixes the signature, so the argument order bends.
                -toRadians(bot.getTurnRemaining()),
                -toRadians(bot.getRadarTurnRemaining()),
                -toRadians(bot.getGunTurnRemaining()),
                bot.getDistanceRemaining(),
                toRobocodeGunHeat(bot),
                others,
                0, // numSentries, not supported
                bot.getRoundNumber() - 1,
                bot.getNumberOfRounds(),
                time
        );
    }
}
