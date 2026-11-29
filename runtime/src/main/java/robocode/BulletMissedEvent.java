/*
 * Copyright (c) 2001-2026 Mathew A. Nelson and Robocode contributors
 * All rights reserved. This program and the accompanying materials
 * are made available under the terms of the Eclipse Public License v1.0
 * which accompanies this distribution, and is available at
 * https://robocode.sourceforge.io/license/epl-v10.html
 */
package robocode;

/**
 * This event is sent to {@link Robot#onBulletMissed(BulletMissedEvent)
 * onBulletMissed} when one of your bullets has missed, i.e. when the bullet has
 * reached the border of the battlefield.
 *
 * @author Mathew A. Nelson (original)
 * @author Flemming N. Larsen (contributor)
 */
@SuppressWarnings("unused") // API
public final class BulletMissedEvent extends Event {

    private final static int DEFAULT_PRIORITY = 60;

    private final Bullet bullet;

    /**
     * Called by the game to create a new {@code BulletMissedEvent}.
     *
     * @param bullet the bullet that missed
     */
    public BulletMissedEvent(Bullet bullet) {
        this.bullet = bullet;
    }

    /**
     * Returns the bullet that missed.
     *
     * @return the bullet that missed
     */
    public Bullet getBullet() {
        return bullet;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    int getDefaultPriority() {
        return DEFAULT_PRIORITY;
    }
}