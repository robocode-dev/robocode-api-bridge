package conformance.probes;

import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;

import robocode.AdvancedRobot;
import robocode.ScannedRobotEvent;
import robocode.StatusEvent;

/**
 * Reports the number of scan callbacks of each turn, by the scans' own time. A robot that was too slow for a turn gets
 * the scans of that turn but no status for it, on both engines, so counting from one status to the next can add up two
 * turns.
 */
public class MeleeScanProbe extends AdvancedRobot {

    /** An event is dropped when it is older than this many turns, so the count of such a turn is final. */
    private static final int EVENT_AGE = 3;

    private final Map<Long, Integer> scans = new TreeMap<>();

    @Override
    public void run() {
        setAdjustRadarForRobotTurn(true);
        while (true) {
            setTurnRadarRight(360);
            execute();
        }
    }

    @Override
    public void onStatus(StatusEvent event) {
        scans.merge(event.getTime(), 0, Integer::sum);
        for (Iterator<Map.Entry<Long, Integer>> it = scans.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, Integer> turn = it.next();
            if (turn.getKey() < event.getTime() - EVENT_AGE) {
                out.println("MeleeScanCount:" + turn.getKey() + ":" + turn.getValue());
                it.remove();
            }
        }
    }

    @Override
    public void onScannedRobot(ScannedRobotEvent event) {
        scans.merge(event.getTime(), 1, Integer::sum);
    }
}
