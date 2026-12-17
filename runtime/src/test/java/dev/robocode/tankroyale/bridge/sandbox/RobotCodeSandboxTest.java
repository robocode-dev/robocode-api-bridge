package dev.robocode.tankroyale.bridge.sandbox;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Acceptance evidence for SBX-001, SBX-002, SBX-003 and SBX-005: robot classes are rewritten and verified as Classic
 * 1.12.0 does when they load, the rewritten calls are checked as Classic checks them, and threads a robot starts while
 * it is created count as its own.
 * <p>
 * Each test compiles small robot classes, loads them through the bridge's {@link RobotClassLoader}, and observes
 * what loads, what is refused, what a rewritten call does when it runs, and what the sandbox reports.
 */
class RobotCodeSandboxTest {

    @TempDir
    Path temp;

    private final ByteArrayOutputStream console = new ByteArrayOutputStream();
    private PrintStream originalOut;
    private final List<String> violations = new ArrayList<>();
    private Path dataDir;
    private Path classes;

    @BeforeEach
    void setUp() throws Exception {
        SandboxTestAccess.reset();
        RobotSandbox.get().setViolationHandler(violations::add);
        originalOut = System.out;
        System.setOut(new PrintStream(console, true, StandardCharsets.UTF_8));
        dataDir = Files.createDirectories(temp.resolve("Bot.data"));
        classes = temp.resolve("classes");
    }

    @AfterEach
    void tearDown() {
        System.setOut(originalOut);
        SandboxTestAccess.reset();
    }

    // SBX-001

    @Test
    @DisplayName("SBX-001 positive: a robot class that opens a socket is refused when it loads, with Classic's message")
    void testSBX001_UnitPositive_RefusesAClassThatOpensASocket() throws Exception {
        RobotClassLoader loader = load(Map.of("test/SocketBot.java",
                "package test; public class SocketBot extends robocode.Robot {\n"
                        + "  public void run() { try { new java.net.Socket(\"localhost\", 1).close(); } catch (Exception e) { } }\n"
                        + "}"), "test.SocketBot");

        ClassNotFoundException refused = assertThrows(ClassNotFoundException.class,
                () -> Class.forName("test.SocketBot", false, loader));

        assertTrue(refused.getMessage().startsWith("Preventing test.SocketBot from being loaded: "
                + "test.SocketBot is not allowed to use java.net.Socket"), refused.getMessage());
        assertTrue(console.toString(StandardCharsets.UTF_8).contains("SYSTEM: " + refused.getMessage()), console.toString());
        assertEquals(List.of(refused.getMessage()), violations, "the refusal is a security violation that disables the robot");
    }

    @Test
    @DisplayName("SBX-001 positive: the launcher keeps a robot whose main class is refused in the battle as a disabled robot")
    void testSBX001_UnitPositive_TheLauncherReplacesARefusedRobotWithADisabledOne() throws Exception {
        compile(Map.of("test/SocketBot.java",
                "package test; public class SocketBot extends robocode.Robot {\n"
                        + "  public void run() { try { new java.net.Socket(\"localhost\", 1).close(); } catch (Exception e) { } }\n"
                        + "}"));

        Object robot = RobotLauncher.load("test.SocketBot", "test.SocketBot 1.0", classes.toString());

        assertInstanceOf(DisabledRobot.class, robot);
        String output = console.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("SYSTEM: Preventing test.SocketBot from being loaded: "), output);
        assertTrue(output.contains("SYSTEM: Could not load test.SocketBot 1.0 : "), output);
    }

    @Test
    @DisplayName("SBX-001 negative: the launcher creates a robot whose classes use only what Classic allows")
    void testSBX001_UnitNegative_TheLauncherCreatesAnAllowedRobot() throws Exception {
        compile(Map.of("test/QuietBot.java",
                "package test; public class QuietBot extends robocode.Robot {\n"
                        + "  public void run() { ahead(100); }\n"
                        + "}"));

        Object robot = RobotLauncher.load("test.QuietBot", "test.QuietBot 1.0", classes.toString());

        assertEquals("test.QuietBot", robot.getClass().getName());
        assertTrue(robot.getClass().getClassLoader() instanceof RobotClassLoader, "the robot is loaded through the sandbox");
        assertFalse(console.toString(StandardCharsets.UTF_8).contains("SYSTEM:"), console.toString());
    }

    @Test
    @DisplayName("SBX-005 positive: threads a robot starts while the launcher creates it count as the robot's in its first round")
    void testSBX005_UnitPositive_ThreadsStartedWhileTheRobotIsCreatedAreCounted() throws Exception {
        compile(Map.of("test/ThreadyBot.java",
                "package test; public class ThreadyBot extends robocode.Robot {\n"
                        + "  public ThreadyBot() {\n"
                        + "    for (int i = 0; i < 6; i++) {\n"
                        + "      Thread t = new Thread(new Runnable() { public void run() {\n"
                        + "        try { Thread.sleep(Long.MAX_VALUE); } catch (InterruptedException e) { }\n"
                        + "      } });\n"
                        + "      t.setDaemon(true);\n"
                        + "      t.start();\n"
                        + "    }\n"
                        + "  }\n"
                        + "}"));
        ClassLoader testLoader = new java.net.URLClassLoader(new URL[0]);
        java.util.concurrent.atomic.AtomicReference<Object> loaderAfterLoad = new java.util.concurrent.atomic.AtomicReference<>();
        java.util.concurrent.atomic.AtomicReference<Throwable> failure = new java.util.concurrent.atomic.AtomicReference<>();

        // The wrapper creates the robot on its main thread, and the Bot API's thread, in the same group, runs round 1
        Thread main = new Thread(new ThreadGroup("robot-main"), () -> {
            try {
                Thread.currentThread().setContextClassLoader(testLoader);
                RobotLauncher.load("test.ThreadyBot", "test.ThreadyBot 1.0", classes.toString());
                loaderAfterLoad.set(Thread.currentThread().getContextClassLoader());
                Thread runThread = new Thread(() -> {
                    RobotSandbox.get().beginRobotRound();
                    RobotSandbox.get().checkThreadCount();
                }, "run");
                runThread.start();
                runThread.join();
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "main");
        main.start();
        main.join(10000);

        assertNull(failure.get(), () -> String.valueOf(failure.get()));
        assertSame(testLoader, loaderAfterLoad.get(), "the launcher gives the creating thread its own class loader back");
        assertEquals(List.of("Robots are only allowed to create up to 5 threads!"), violations);
    }

    @Test
    @DisplayName("SBX-001 positive: a robot class that starts a process or reaches the bridge is refused")
    void testSBX001_UnitPositive_RefusesAProcessAndTheBridgesOwnClasses() throws Exception {
        RobotClassLoader loader = load(Map.of(
                "test/ProcessBot.java",
                "package test; public class ProcessBot extends robocode.Robot {\n"
                        + "  public void run() { try { new ProcessBuilder(\"x\").start(); } catch (Exception e) { } }\n"
                        + "}",
                "test/BridgeBot.java",
                "package test; public class BridgeBot extends robocode.Robot {\n"
                        + "  public void run() { dev.robocode.tankroyale.bridge.sandbox.RobotSandbox.get().setViolationHandler(null); }\n"
                        + "}"), "test.ProcessBot");

        ClassNotFoundException process = assertThrows(ClassNotFoundException.class,
                () -> Class.forName("test.ProcessBot", false, loader));
        ClassNotFoundException bridge = assertThrows(ClassNotFoundException.class,
                () -> Class.forName("test.BridgeBot", false, loader));

        assertTrue(process.getMessage().contains("is not allowed to use java.lang.ProcessBuilder"), process.getMessage());
        assertTrue(bridge.getMessage().contains("is not allowed to use dev.robocode.tankroyale.bridge.sandbox.RobotSandbox"),
                bridge.getMessage());
    }

    @Test
    @DisplayName("SBX-001 negative: a robot class that uses only what Classic allows loads, and nothing is reported")
    void testSBX001_UnitNegative_LoadsAClassThatUsesOnlyWhatClassicAllows() throws Exception {
        RobotClassLoader loader = load(Map.of("test/PlainBot.java",
                "package test; public class PlainBot extends robocode.AdvancedRobot {\n"
                        + "  private final java.util.List<Double> bearings = new java.util.ArrayList<>();\n"
                        + "  public void onScannedRobot(robocode.ScannedRobotEvent e) {\n"
                        + "    bearings.add(robocode.util.Utils.normalRelativeAngle(e.getBearingRadians() + Math.PI));\n"
                        + "    setTurnRightRadians(Math.atan2(1, 2)); out.println(bearings.size());\n"
                        + "  }\n"
                        + "}"), "test.PlainBot");

        Class<?> robot = Class.forName("test.PlainBot", false, loader);

        assertSame(loader, robot.getClassLoader());
        assertEquals("", console.toString(StandardCharsets.UTF_8));
        assertTrue(violations.isEmpty());
    }

    // SBX-002

    @Test
    @DisplayName("SBX-002 positive: a robot with a raw file write in code it never runs loads, and the write is rewritten")
    void testSBX002_UnitPositive_LoadsARobotWithARawWriteItNeverRuns() throws Exception {
        RobotClassLoader loader = load(Map.of("test/DeadWriteBot.java",
                "package test; public class DeadWriteBot extends robocode.Robot {\n"
                        + "  public static void neverCalled(String name) throws Exception { new java.io.FileOutputStream(name).close(); }\n"
                        + "  public static double roll() { return Math.random(); }\n"
                        + "}"), "test.DeadWriteBot");

        Class<?> robot = Class.forName("test.DeadWriteBot", false, loader);

        assertTrue(violations.isEmpty(), "loading the class is not a violation");
        String rewritten = constantPoolText(rewrite(classes.resolve("test/DeadWriteBot.class")));
        assertTrue(rewritten.contains("robocode/util/RobotFileOutputStream"), "the raw write is rewritten");
        assertTrue(rewritten.contains("robocode/util/RobotMath"), "Math.random() is rewritten");
        double roll = (double) robot.getMethod("roll").invoke(null);
        assertTrue(roll >= 0 && roll < 1, "the rewritten Math.random() still answers a random number");
    }

    @Test
    @DisplayName("SBX-002 negative: a robot class without any call Classic rewrites loads unchanged")
    void testSBX002_UnitNegative_LeavesAClassWithoutSuchCallsUnchanged() throws Exception {
        compile(Map.of("test/QuietBot.java",
                "package test; public class QuietBot extends robocode.Robot {\n"
                        + "  public void run() { ahead(100); turnRight(90); }\n"
                        + "}"));
        Path classFile = classes.resolve("test/QuietBot.class");

        ByteBuffer rewritten = rewrite(classFile);

        byte[] bytes = new byte[rewritten.remaining()];
        rewritten.get(bytes);
        assertArrayEquals(Files.readAllBytes(classFile), bytes);
    }

    @Test
    @DisplayName("SBX-002 positive: the robot's own classes are prepared before the battle, and a parent directory's as they load")
    void testSBX002_UnitPositive_PreparesOwnClassesAheadAndParentDirectoryClassesAsTheyLoad() throws Exception {
        compile(Map.of(
                "test/OwnBot.java", "package test; public class OwnBot extends robocode.Robot {}",
                "test/Unrelated.java", "package test; public class Unrelated {\n"
                        + "  public static void open() throws Exception { new java.net.Socket(\"localhost\", 80).close(); }\n"
                        + "}"));
        // A parent directory on the class path, such as a robot's package root, holding a class the robot did not ship
        Path parent = Files.createDirectories(temp.resolve("parent/test"));
        Files.move(classes.resolve("test/Unrelated.class"), parent.resolve("Unrelated.class"));
        RobotClassLoader loader = new RobotClassLoader(
                new URL[] {classes.toUri().toURL(), temp.resolve("parent").toUri().toURL()},
                getClass().getClassLoader(), "test.OwnBot");

        loader.prepareClasses();

        assertTrue(loader.isPrepared("test.OwnBot"), "the bot directory's classes are prepared before the battle");
        assertFalse(loader.isPrepared("test.Unrelated"), "a parent directory is not walked before the battle");
        assertTrue(violations.isEmpty(), "preparing is not a violation");
        assertThrows(ClassNotFoundException.class, () -> Class.forName("test.Unrelated", false, loader),
                "a parent directory's class is still rewritten and verified when it loads");
        assertEquals(1, violations.size(), violations::toString);
    }

    // SBX-003

    @Test
    @DisplayName("SBX-003 negative: a robot's resource lookups cannot reach above its class path or into another robot's data")
    void testSBX003_UnitNegative_ResourcesStayInsideTheRobotsOwnFiles() throws Exception {
        // A robot kept as class files: its bot directory, then its package root, which also holds another robot's
        // bot directory with its data, and a file in the package root's parent
        Path root = Files.createDirectories(temp.resolve("robots"));
        Path botDir = Files.createDirectories(root.resolve("test/test.OwnBot_1.0"));
        Files.writeString(Files.createDirectories(botDir.resolve("OwnBot.data")).resolve("own.txt"), "own");
        Files.writeString(Files.createDirectories(root.resolve("test/test.Other_1.0/Other.data")).resolve("secret.txt"), "secret");
        Files.writeString(Files.createDirectories(root.resolve("test/OwnBot.data")).resolve("packaged.txt"), "packaged");
        Files.writeString(temp.resolve("victim.txt"), "victim");
        Files.writeString(root.resolve("test/readme.txt"), "readme");
        RobotClassLoader loader = new RobotClassLoader(new URL[] {botDir.toUri().toURL(), root.toUri().toURL()},
                getClass().getClassLoader(), "test.OwnBot");

        assertNull(loader.getResource("test/test.Other_1.0/Other.data/secret.txt"), "another robot's data");
        assertFalse(loader.getResources("test/test.Other_1.0/Other.data/secret.txt").hasMoreElements());
        assertNull(loader.getResource("test/test.Other_1.0/Other.data/"), "another robot's data directory, which lists its files");
        assertNull(loader.getResource("test/test.Other_1.0/Other.data"));
        // Windows and macOS find a file whatever the case of its name, and Windows drops a trailing dot, so the check
        // goes by where the file is, not by the name the robot asked for. A file system that tells the spellings apart
        // finds nothing under them anyway, so these lookups prove the check only where a plain loader finds the file.
        try (java.net.URLClassLoader plain = new java.net.URLClassLoader(new URL[] {root.toUri().toURL()}, null)) {
            for (String variant : List.of("test/test.Other_1.0/Other.DATA/secret.txt",
                    "test/test.Other_1.0/Other.data./secret.txt", "test/TEST.OTHER_1.0/OTHER.DATA/secret.txt",
                    "test/test.Other_1.0/OTHER.DATA/")) {
                if (plain.findResource(variant) != null) {
                    assertNull(loader.getResource(variant), variant);
                    assertFalse(loader.getResources(variant).hasMoreElements(), variant);
                }
            }
        }
        // Classic's ResourceTraversalAttack asks for "/../": nothing above a class path entry is found
        assertNull(loader.getResource("../victim.txt"), "above the class path");
        assertNull(loader.getResource("test/../../victim.txt"));
        assertNotNull(loader.getResource("OwnBot.data/own.txt"), "the robot's own data directory");
        assertNotNull(loader.getResource("OwnBot.data/"), "the robot's own data directory itself");
        assertNotNull(loader.getResource("test/OwnBot.data/"), "the robot's own packaged data directory itself");
        assertNotNull(loader.getResource("test/OwnBot.data/packaged.txt"), "the data packaged with the robot's class");
        assertNotNull(loader.getResource("test/readme.txt"), "the robot's own class path");
    }

    @Test
    @DisplayName("SBX-003 positive: every entry of the robot's own jar stays readable, data-named ones included")
    void testSBX003_UnitPositive_EveryEntryOfTheRobotsJarIsReadable() throws Exception {
        Path jar = temp.resolve("team.jar");
        try (java.util.zip.ZipOutputStream out = new java.util.zip.ZipOutputStream(Files.newOutputStream(jar))) {
            for (String entry : List.of("weights.data", "test/Other.data/x.txt", "test/OwnBot.data/y.txt")) {
                out.putNextEntry(new java.util.zip.ZipEntry(entry));
                out.write(entry.getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        // Closing the loader releases the jar, which Windows would otherwise keep from being deleted
        try (RobotClassLoader loader = new RobotClassLoader(new URL[] {jar.toUri().toURL()},
                getClass().getClassLoader(), "test.OwnBot")) {
            assertNotNull(loader.findResource("weights.data"), "a jar entry named like a data directory");
            assertNotNull(loader.findResource("test/Other.data/x.txt"), "a team mate's packaged data in the shared jar");
            assertNotNull(loader.findResource("test/OwnBot.data/y.txt"));
        }
    }

    @Test
    @DisplayName("SBX-003 positive: file changes and reads inside the robot's own directories are allowed")
    void testSBX003_UnitPositive_AllowsFileAccessInsideTheRobotsOwnDirectories() throws Exception {
        Files.writeString(dataDir.resolve("old.txt"), "x");
        Path ownDir = Files.createDirectories(temp.resolve("own"));
        Files.writeString(ownDir.resolve("table.txt"), "abc");
        RobotClassLoader loader = load(Map.of("test/FileBot.java",
                "package test; public class FileBot extends robocode.Robot {\n"
                        + "  public static boolean delete(String name) { return new java.io.File(name).delete(); }\n"
                        + "  public static int read(String name) throws Exception {\n"
                        + "    try (java.io.FileInputStream in = new java.io.FileInputStream(name)) { return in.read(); }\n"
                        + "  }\n"
                        + "}"), "test.FileBot");
        RobotSandbox.get().install("test.FileBot 1.0", loader, dataDir.toFile(), ownDir.toFile());
        Class<?> robot = Class.forName("test.FileBot", true, loader);

        assertEquals(true, call(robot, "delete", dataDir.resolve("old.txt").toString()));
        assertEquals((int) 'a', call(robot, "read", ownDir.resolve("table.txt").toString()));
        assertFalse(Files.exists(dataDir.resolve("old.txt")));
        assertTrue(violations.isEmpty(), violations.toString());
    }

    @Test
    @DisplayName("SBX-003 negative: a change outside the data directory and a raw write are denied with Classic's messages, and disable the robot once")
    void testSBX003_UnitNegative_DeniesAccessOutsideAndRawWritesAndDisablesOnce() throws Exception {
        Path elsewhere = Files.writeString(temp.resolve("elsewhere.txt"), "keep");
        RobotClassLoader loader = load(Map.of("test/FileBot.java",
                "package test; public class FileBot extends robocode.Robot {\n"
                        + "  public static boolean delete(String name) { return new java.io.File(name).delete(); }\n"
                        + "  public static void write(String name) throws Exception { new java.io.FileOutputStream(name).close(); }\n"
                        + "}"), "test.FileBot");
        RobotSandbox.get().install("test.FileBot 1.0", loader, dataDir.toFile(), null);
        Class<?> robot = Class.forName("test.FileBot", true, loader);

        SecurityException delete = assertThrows(SecurityException.class, () -> call(robot, "delete", elsewhere.toString()));
        String inside = dataDir.resolve("new.txt").toString();
        SecurityException write = assertThrows(SecurityException.class, () -> call(robot, "write", inside));

        assertEquals("Preventing test.FileBot 1.0 from access: " + elsewhere
                + ". You may only modify files in your own data directory: " + dataDir.toFile().getCanonicalFile(), delete.getMessage());
        assertTrue(write.getMessage().contains("You must use a RobocodeFileOutputStream or RobocodeFileWriter"), write.getMessage());
        assertTrue(Files.exists(elsewhere), "the file outside was not deleted");
        assertFalse(Files.exists(dataDir.resolve("new.txt")), "the raw write did not open the file, even inside the data directory");
        assertEquals(1, violations.size(), "only the first violation disables the robot: " + violations);
        String output = console.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("SYSTEM: " + delete.getMessage()), output);
        assertTrue(output.contains("SYSTEM: Preventing test.FileBot 1.0 from access: " + inside), output);
    }

    @Test
    @DisplayName("SBX-003 negative: reflection may reach the robot's own members, but not a denied Java member, nor make one accessible")
    void testSBX003_UnitNegative_DeniesADeniedJavaMemberAndMakingOneAccessibleByReflection() throws Exception {
        RobotClassLoader loader = load(Map.of("test/ReflectBot.java",
                "package test; public class ReflectBot extends robocode.Robot {\n"
                        + "  private int secret = 7;\n"
                        + "  public static int own() throws Exception {\n"
                        + "    java.lang.reflect.Field f = ReflectBot.class.getDeclaredField(\"secret\"); return f.getInt(new ReflectBot());\n"
                        + "  }\n"
                        + "  public static Object foreign() throws Exception {\n"
                        + "    return System.class.getMethod(\"getProperties\").invoke(null);\n"
                        + "  }\n"
                        + "  public static void accessible() throws Exception {\n"
                        + "    String.class.getDeclaredField(\"value\").setAccessible(true);\n"
                        + "  }\n"
                        + "}"), "test.ReflectBot");
        RobotSandbox.get().install("test.ReflectBot 1.0", loader, dataDir.toFile(), null);
        Class<?> robot = Class.forName("test.ReflectBot", true, loader);

        assertEquals(7, call(robot, "own"));
        SecurityException foreign = assertThrows(SecurityException.class, () -> call(robot, "foreign"));
        SecurityException accessible = assertThrows(SecurityException.class, () -> call(robot, "accessible"));

        assertEquals("Preventing test.ReflectBot 1.0 from access: java.lang.System.getProperties (reflection)",
                foreign.getMessage());
        assertEquals("Preventing test.ReflectBot 1.0 from access: java.lang.String.value cannot be made accessible (reflection)",
                accessible.getMessage());
        assertEquals(1, violations.size(), "only the first violation disables the robot");
    }

    // Helpers

    private RobotClassLoader load(Map<String, String> sources, String robotClassName) throws Exception {
        compile(sources);
        return new RobotClassLoader(new URL[] {classes.toUri().toURL()}, getClass().getClassLoader(), robotClassName);
    }

    private void compile(Map<String, String> sources) throws Exception {
        Path sourceDir = Files.createDirectories(temp.resolve("src"));
        Files.createDirectories(classes);
        List<String> arguments = new ArrayList<>(List.of("--release", "11", "-nowarn",
                "-cp", System.getProperty("java.class.path"), "-d", classes.toString()));
        for (Map.Entry<String, String> source : sources.entrySet()) {
            Path file = sourceDir.resolve(source.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, source.getValue());
            arguments.add(file.toString());
        }
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int result = ToolProvider.getSystemJavaCompiler().run(null, errors, errors, arguments.toArray(new String[0]));
        assertEquals(0, result, errors.toString(StandardCharsets.UTF_8));
    }

    private static ByteBuffer rewrite(Path classFile) throws Exception {
        return RobotClassRewriter.rewrite(ByteBuffer.wrap(Files.readAllBytes(classFile)), name -> false);
    }

    private static String constantPoolText(ByteBuffer classFile) {
        byte[] bytes = new byte[classFile.remaining()];
        classFile.duplicate().get(bytes);
        return new String(bytes, StandardCharsets.ISO_8859_1);
    }

    private static Object call(Class<?> robot, String name, Object... args) throws Exception {
        Class<?>[] types = new Class<?>[args.length];
        for (int i = 0; i < args.length; i++) {
            types[i] = args[i].getClass();
        }
        Method method = robot.getMethod(name, types);
        try {
            return method.invoke(null, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception) {
                throw (Exception) e.getCause();
            }
            throw e;
        }
    }
}
