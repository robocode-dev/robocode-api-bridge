package conformance.probes;

import robocode.AdvancedRobot;
import robocode.Condition;
import robocode.CustomEvent;

/** Shows whether an event that comes while a handler makes a blocking call is handled before run() goes on. */
public class EventDuringHandlerProbe extends AdvancedRobot {

    private final StringBuilder order = new StringBuilder();

    @Override
    public void run() {
        at("first", 5);
        at("second", 5);
        at("late", 7);
        while (getTime() < 5) {
            execute();
        }
        out.println("ZZ EventOrder:" + order + "run");
        while (true) {
            execute();
        }
    }

    private void at(String name, long time) {
        addCustomEvent(new Condition(name) {
            @Override
            public boolean test() {
                return getTime() == time;
            }
        });
    }

    @Override
    public void onCustomEvent(CustomEvent event) {
        String name = event.getCondition().getName();
        order.append(name).append('@').append(getTime()).append(' ');
        if (!name.equals("late")) {
            execute();
        }
    }
}
