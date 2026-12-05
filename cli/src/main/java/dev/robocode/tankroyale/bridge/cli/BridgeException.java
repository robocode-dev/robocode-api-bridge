package dev.robocode.tankroyale.bridge.cli;

import java.io.IOException;

/** A failure with a stable code that the machine interface reports to programs. */
final class BridgeException extends IOException {
    final String code;

    BridgeException(String code, String message) {
        super(message);
        this.code = code;
    }

    BridgeException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }
}
