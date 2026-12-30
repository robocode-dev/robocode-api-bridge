package conformance.probes;

import robocode.AdvancedRobot;
import robocode.Condition;
import robocode.CustomEvent;
import robocode.RoundEndedEvent;
import robocode.ScannedRobotEvent;

/**
 * Does everything in a custom event of priority 0, as cs.Nene does, and has no loop in run(). It reports how many turns
 * it took there, and how many of its scans came while it did. A scan has a higher priority, so on Classic all but the
 * first few come inside the custom event.
 */
public class OwnEventLoopProbe extends AdvancedRobot {
    private int turns;
    private int scans;
    private int scansInside;
    private boolean inside;

    @Override
    public void run() {
        setAdjustRadarForRobotTurn(true);
        setTurnRadarRight(Double.POSITIVE_INFINITY);
        addCustomEvent(new Condition("act", 0) {
            @Override
            public boolean test() {
                return true;
            }
        });
    }

    @Override
    public void onCustomEvent(CustomEvent event) {
        inside = true;
        for (int i = 0; i < 100; i++) {
            turns++;
            setAhead(i % 40 < 20 ? 100 : -100);
            setTurnRight(5);
            execute();
        }
        inside = false;
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        scans++;
        if (inside) scansInside++;
    }

    @Override
    public void onRoundEnded(RoundEndedEvent event) {
        out.println("OwnLoop:turns=" + turns + ":scans=" + scans + ":inside=" + scansInside);
    }
}
