package dev.robocode.tankroyale.bridge;

import dev.robocode.tankroyale.bridge.sandbox.RobotSandbox;
import dev.robocode.tankroyale.botapi.BotException;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectInputStream;
import java.io.ObjectStreamClass;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.util.Base64;

/**
 * Carries a classic Serializable team message through Tank Royale's JSON-only message payload.
 *
 * <p>Tank Royale's Gson instance cannot reflect into some JDK-owned message classes, such as
 * {@code java.awt.Color}, on a strongly encapsulated JDK. Classic team messages are Java
 * serialized values, so preserving that representation here keeps the frozen API's message
 * type and object value semantics without asking the Bot API's Gson to inspect the object.
 */
public final class BridgeTeamMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    private String payload;

    /** Required by Gson when a teammate receives the bridge envelope. */
    public BridgeTeamMessage() {
    }

    private BridgeTeamMessage(String payload) {
        this.payload = payload;
    }

    /** Returns a Gson-safe transport value while keeping simple messages unchanged. */
    public static Serializable forTransport(Serializable message) throws IOException {
        if (message instanceof String || message instanceof Number || message instanceof Boolean
                || message instanceof Character || message instanceof Enum) {
            return message;
        }
        return encode(message);
    }

    /** Encodes one classic team message in a Gson-safe field. */
    public static BridgeTeamMessage encode(Serializable message) throws IOException {
        var bytes = new ByteArrayOutputStream();
        try (var output = new ObjectOutputStream(bytes)) {
            output.writeObject(message);
        }
        return new BridgeTeamMessage(Base64.getEncoder().encodeToString(bytes.toByteArray()));
    }

    /** Encodes a directed classic message with its recipient for a shared batch packet. */
    static BridgeTeamMessage forRecipient(int recipientId, Serializable message) throws IOException {
        return encode(new RoutedMessage(recipientId, message));
    }

    /** Restores the original classic message object. */
    public Serializable decode() {
        if (payload == null) {
            throw new BotException("Could not deserialize empty team message");
        }
        try {
            var bytes = Base64.getDecoder().decode(payload);
            try (var input = new RobotClassObjectInputStream(new ByteArrayInputStream(bytes))) {
                return (Serializable) input.readObject();
            }
        } catch (IOException | ClassNotFoundException | ClassCastException exception) {
            throw new BotException("Could not deserialize team message: " + exception.getMessage());
        }
    }

    /**
     * Resolves a message's classes through the robot's class loader, as the robot's own message classes are loaded
     * only there, and through the bridge's only for the bridge's own envelope classes, such as {@link RoutedMessage},
     * and primitive types. A message cannot name any other class of the bridge or the libraries it uses, as the robot
     * class loader keeps them out of the robot's reach.
     */
    private static final class RobotClassObjectInputStream extends ObjectInputStream {

        RobotClassObjectInputStream(InputStream in) throws IOException {
            super(in);
        }

        @Override
        protected Class<?> resolveClass(ObjectStreamClass desc) throws IOException, ClassNotFoundException {
            ClassLoader robotClassLoader = RobotSandbox.get().findRobotClassLoader();
            if (robotClassLoader != null) {
                try {
                    return Class.forName(desc.getName(), false, robotClassLoader);
                } catch (ClassNotFoundException e) {
                    if (!isBridgeEnvelopeOrPrimitive(desc.getName())) {
                        throw e;
                    }
                }
            }
            return super.resolveClass(desc);
        }

        private static boolean isBridgeEnvelopeOrPrimitive(String name) {
            return name.indexOf('.') < 0 || name.startsWith(BridgeTeamMessage.class.getName());
        }
    }

    static final class RoutedMessage implements Serializable {

        private static final long serialVersionUID = 1L;

        private final int recipientId;
        private final Serializable message;

        RoutedMessage(int recipientId, Serializable message) {
            this.recipientId = recipientId;
            this.message = message;
        }

        int getRecipientId() {
            return recipientId;
        }

        Serializable getMessage() {
            return message;
        }
    }
}
