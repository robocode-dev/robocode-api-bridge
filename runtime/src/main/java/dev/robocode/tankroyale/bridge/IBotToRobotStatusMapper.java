package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.IBot;
import robocode.RobotStatus;

import java.util.function.IntFunction;

import static dev.robocode.tankroyale.bridge.AngleConverter.toRobocodeHeadingRad;
import static java.lang.Math.toRadians;

final class IBotToRobotStatusMapper {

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
     * Tank Royale reports a destroyed bot's energy below zero, where Classic reports 0 (PHY-010). A robot that has
     * fired its last energy has a remainder left that the server counts as none (ROUTE-014).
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

    public static robocode.RobotStatus map(IBot bot, long time) {
        return map(bot, time, bot instanceof OthersResolver
                ? ((OthersResolver) bot).getClassicOthers() : bot.getEnemyCount());
    }

    /** Maps the status with the others count the caller computed, as Classic counts others. */
    static robocode.RobotStatus map(IBot bot, long time, int others) {
        return snapshot(bot, time).apply(others);
    }

    /** Takes the bot's state as it is now; the status can then be made later, with the others count known by then. */
    static IntFunction<RobotStatus> snapshot(IBot bot, long time) {
        double energy = toRobocodeEnergy(bot.getEnergy());
        double x = bot.getX();
        double y = bot.getY();
        double bodyHeading = toRobocodeHeadingRad(bot.getDirection());
        double gunHeading = toRobocodeHeadingRad(bot.getGunDirection());
        double radarHeading = toRobocodeHeadingRad(bot.getRadarDirection());
        double velocity = toRobocodeVelocity(bot.getSpeed(), bot.getEnergy());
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
        double bodyTurnRemaining = -toRadians(bot.getTurnRemaining());
        double radarTurnRemaining = -toRadians(bot.getRadarTurnRemaining());
        double gunTurnRemaining = -toRadians(bot.getGunTurnRemaining());
        double distanceRemaining = bot.getDistanceRemaining();
        double gunHeat = bot.getGunHeat();
        int round = bot.getRoundNumber() - 1;
        int numberOfRounds = bot.getNumberOfRounds();
        return others -> new RobotStatus(energy, x, y, bodyHeading, gunHeading, radarHeading, velocity,
                bodyTurnRemaining, radarTurnRemaining, gunTurnRemaining, distanceRemaining, gunHeat, others,
                0, // numSentries, not supported
                round, numberOfRounds, time);
    }
}
