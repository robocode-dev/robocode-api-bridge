package dev.robocode.tankroyale.bridge.cli;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Acceptance evidence for PKG-012: the wrapper's run-loop rewrite makes an endless run loop end
 * when the robot's round ends, and the check it inserts calls only what the robot's own type
 * offers.
 * <p>
 * Each robot is compiled here, rewritten, and run in a class loader that holds only the runtime
 * and the Bot API, so the test watches the rewritten loop end rather than reading its bytecode.
 * The bridge signals a round's end to a rewritten loop with a negative energy.
 */
class RunLoopRewriteTest {

    @TempDir
    Path temp;

    private Class<?> compileAndRewrite(String simpleName, String source, boolean expectRewrite) throws Exception {
        Path sourceFile = temp.resolve("loops/" + simpleName + ".java");
        Files.createDirectories(sourceFile.getParent());
        Files.writeString(sourceFile, "package loops; " + source);
        Path classes = Files.createDirectories(temp.resolve("classes"));
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int result = ToolProvider.getSystemJavaCompiler().run(null, errors, errors, "--release", "11",
                "-cp", CliTestSupport.RUNTIME_JAR.toString(), "-d", classes.toString(), sourceFile.toString());
        assertEquals(0, result, errors.toString(StandardCharsets.UTF_8));
        String className = "loops." + simpleName;
        byte[] original = Files.readAllBytes(classes.resolve("loops/" + simpleName + ".class"));
        byte[] rewritten = RobotMethodReplacer.transformClassBytes(original, className);
        if (!expectRewrite) {
            assertNull(rewritten, "the rewrite changed a run() that has no endless loop");
            return null;
        }
        assertNotNull(rewritten, "the rewrite did not recognise the endless loop in " + simpleName);
        return new RewrittenLoader(rewritten, className).loadClass(className);
    }

    /** Loads the rewritten robot over the runtime and Bot API only, as a generated bot does. */
    private static final class RewrittenLoader extends URLClassLoader {
        private final byte[] bytes;
        private final String name;

        RewrittenLoader(byte[] bytes, String name) throws Exception {
            super(new URL[] { CliTestSupport.RUNTIME_JAR.toUri().toURL(), CliTestSupport.BOT_API_JAR.toUri().toURL() },
                    ClassLoader.getPlatformClassLoader());
            this.bytes = bytes;
            this.name = name;
        }

        @Override
        protected Class<?> findClass(String className) throws ClassNotFoundException {
            if (className.equals(name)) return defineClass(className, bytes, 0, bytes.length);
            return super.findClass(className);
        }
    }

    private static Object peerWithEnergy(ClassLoader loader, AtomicInteger energyReads, int readsBeforeRoundEnds) throws Exception {
        Class<?> peerType = loader.loadClass("robocode.robotinterfaces.peer.IBasicRobotPeer");
        return Proxy.newProxyInstance(loader, new Class<?>[] { peerType }, (proxy, method, args) -> {
            if (method.getName().equals("getEnergy")) {
                return energyReads.incrementAndGet() <= readsBeforeRoundEnds ? 64.5 : -1.0;
            }
            Class<?> returns = method.getReturnType();
            if (returns == double.class) return 0.0;
            if (returns == int.class || returns == long.class) return 0;
            if (returns == boolean.class) return false;
            return null;
        });
    }

    @Test
    @DisplayName("PKG-012 positive: a terminal do-while(true) run loop ends when the round ends")
    void testPKG012_UnitPositive_TerminalDoWhileLoopEndsAtRoundEnd() throws Exception {
        Class<?> robotClass = compileAndRewrite("DoWhileRobot",
                "public class DoWhileRobot extends robocode.Robot { public int laps;"
                        + " public void run() { do { laps++; } while (true); } }", true);
        Object robot = robotClass.getConstructor().newInstance();
        AtomicInteger energyReads = new AtomicInteger();
        robotClass.getMethod("setPeer", robotClass.getClassLoader().loadClass("robocode.robotinterfaces.peer.IBasicRobotPeer"))
                .invoke(robot, peerWithEnergy(robotClass.getClassLoader(), energyReads, 3));

        robotClass.getMethod("run").invoke(robot);

        assertEquals(4, robotClass.getField("laps").getInt(robot), "a do-while runs once before each check, and stops at the first negative energy");
        assertEquals(4, energyReads.get());
    }

    @Test
    @DisplayName("PKG-012 positive: a JuniorRobot's endless run loop ends on its energy field")
    void testPKG012_UnitPositive_JuniorRobotLoopEndsOnItsEnergyField() throws Exception {
        Class<?> robotClass = compileAndRewrite("JuniorLoopRobot",
                "public class JuniorLoopRobot extends robocode.JuniorRobot { public int laps;"
                        + " public void run() { while (true) { laps++; if (laps == 5) energy = -1; } } }", true);
        Object robot = robotClass.getConstructor().newInstance();
        robotClass.getField("energy").setInt(robot, 40);

        robotClass.getMethod("run").invoke(robot);

        assertEquals(5, robotClass.getField("laps").getInt(robot));
    }

    @Test
    @DisplayName("PKG-012 negative: a robot type without getEnergy() is not given a call to it")
    void testPKG012_UnitNegative_InterfaceRobotLoopDoesNotCallMissingGetEnergy() throws Exception {
        Class<?> robotClass = compileAndRewrite("InterfaceRobot",
                "public class InterfaceRobot implements robocode.robotinterfaces.IBasicRobot, Runnable { public int laps;"
                        + " public void run() { while (true) { laps++; } }"
                        + " public Runnable getRobotRunnable() { return this; }"
                        + " public robocode.robotinterfaces.IBasicEvents getBasicEventListener() { return null; }"
                        + " public void setPeer(robocode.robotinterfaces.peer.IBasicRobotPeer peer) { }"
                        + " public void setOut(java.io.PrintStream out) { } }", true);
        Object robot = robotClass.getConstructor().newInstance();

        // Outside a bot thread no peer is bound, so the bridge's energy lookup refuses. A rewrite
        // that called getEnergy() on the robot would fail with NoSuchMethodError instead.
        InvocationTargetException thrown = assertThrows(InvocationTargetException.class,
                () -> robotClass.getMethod("run").invoke(robot));
        assertInstanceOf(IllegalStateException.class, thrown.getCause(), String.valueOf(thrown.getCause()));
        assertTrue(thrown.getCause().getMessage().contains("No robot peer"), thrown.getCause().getMessage());
    }

    @Test
    @DisplayName("PKG-012 positive: an interface robot's endless run loop ends when its peer stops the round")
    @Timeout(value = 30, threadMode = Timeout.ThreadMode.SEPARATE_THREAD)
    @SuppressWarnings("unchecked")
    void testPKG012_UnitPositive_InterfaceRobotLoopEndsWhenPeerStopsTheRound() throws Exception {
        Class<?> robotClass = compileAndRewrite("StoppingInterfaceRobot",
                "public class StoppingInterfaceRobot implements robocode.robotinterfaces.IBasicRobot, Runnable { public int laps;"
                        + " public void run() { while (true) { laps++; } }"
                        + " public Runnable getRobotRunnable() { return this; }"
                        + " public robocode.robotinterfaces.IBasicEvents getBasicEventListener() { return null; }"
                        + " public void setPeer(robocode.robotinterfaces.peer.IBasicRobotPeer peer) { }"
                        + " public void setOut(java.io.PrintStream out) { } }", true);
        ClassLoader loader = robotClass.getClassLoader();
        Object robot = robotClass.getConstructor().newInstance();

        // A real BotPeer over a Bot API stand-in: the bot reports energy for three reads, and on
        // the third the round ends the way the Bot API ends it, by stopping the peer's thread.
        Class<?> peerClass = loader.loadClass("dev.robocode.tankroyale.bridge.BotPeer");
        Class<?> botType = loader.loadClass("dev.robocode.tankroyale.botapi.IBot");
        AtomicInteger energyReads = new AtomicInteger();
        java.util.concurrent.atomic.AtomicReference<Object> peerRef = new java.util.concurrent.atomic.AtomicReference<>();
        Object bot = Proxy.newProxyInstance(loader, new Class<?>[] { botType }, (proxy, method, args) -> {
            if (method.getName().equals("getEnergy")) {
                if (energyReads.incrementAndGet() == 3) peerClass.getMethod("stopThread").invoke(peerRef.get());
                return 71.25;
            }
            Class<?> returns = method.getReturnType();
            if (returns == double.class) return 0.0;
            if (returns == int.class || returns == long.class) return 0;
            if (returns == boolean.class) return false;
            return null;
        });
        var constructor = peerClass.getDeclaredConstructor(
                loader.loadClass("robocode.robotinterfaces.IBasicRobot"), botType);
        constructor.setAccessible(true);
        Object peer = constructor.newInstance(robot, bot);
        peerRef.set(peer);

        // Bind the peer to this thread as the bot thread binds it before calling run().
        var beginRoundThread = peerClass.getDeclaredMethod("beginRoundThread");
        beginRoundThread.setAccessible(true);
        beginRoundThread.invoke(peer);
        var current = peerClass.getDeclaredField("CURRENT_ROBOT_PEER");
        current.setAccessible(true);
        ThreadLocal<Object> binding = (ThreadLocal<Object>) current.get(null);
        binding.set(peer);
        try {
            robotClass.getMethod("run").invoke(robot);
        } finally {
            binding.remove();
        }

        assertEquals(4, robotClass.getField("laps").getInt(robot),
                "the check sits at the loop's backward jump, so the body runs once before each read and the loop ends at the first read after the round ends");
        assertEquals(3, energyReads.get(), "after the round ends the peer answers without asking the bot");
    }

    @Test
    @DisplayName("PKG-012 negative: a run() without an endless loop is left as it was")
    void testPKG012_UnitNegative_RunWithoutEndlessLoopIsNotRewritten() throws Exception {
        compileAndRewrite("FiniteRobot",
                "public class FiniteRobot extends robocode.Robot { public int laps;"
                        + " public void run() { for (int i = 0; i < 3; i++) { laps++; } } }", false);
    }
}
