package dev.robocode.tankroyale.bridge.cli;

/** No robot source was supplied or remembered, and the command would have to ask the person for one. */
final class SourceRequiredException extends IllegalArgumentException {
    SourceRequiredException(String message) {
        super(message);
    }
}
