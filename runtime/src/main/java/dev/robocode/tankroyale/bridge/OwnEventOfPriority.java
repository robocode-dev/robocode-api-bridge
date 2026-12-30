package dev.robocode.tankroyale.bridge;

/**
 * The class of the robot's custom events of one priority. {@link OwnEvents} loads it once for each priority, so that
 * the Bot API sees a class of its own for each. Nothing else may use it.
 */
@SuppressWarnings("unused") // loaded by name
public final class OwnEventOfPriority extends OwnEvent {

    public OwnEventOfPriority(int turnNumber, robocode.Condition condition) {
        super(turnNumber, condition);
    }
}
