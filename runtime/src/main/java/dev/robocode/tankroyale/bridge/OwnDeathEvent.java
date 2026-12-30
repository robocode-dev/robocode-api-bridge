package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.botapi.events.BotEvent;
import dev.robocode.tankroyale.botapi.events.DeathEvent;

/**
 * The robot's death, put back at the end of the Bot API's event queue. The Bot API puts its own {@link DeathEvent} ahead
 * of the other events of the turn, while Classic handles a death after them.
 */
final class OwnDeathEvent extends BotEvent {

    OwnDeathEvent(int turnNumber) {
        super(turnNumber);
    }

    /** As the event it stands for, so that it never becomes too old to be handled. */
    @Override
    public boolean isCritical() {
        return true;
    }
}
