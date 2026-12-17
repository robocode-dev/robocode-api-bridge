package dev.robocode.tankroyale.bridge.sandbox;

import robocode.robotinterfaces.IBasicRobot;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.MalformedURLException;
import java.net.URL;
import java.nio.file.Paths;

/**
 * Loads a robot through the sandbox: its classes come from its own class path through a {@link RobotClassLoader},
 * which rewrites and verifies them as Classic 1.12.0 does, and its file and reflection calls are checked by the
 * {@link RobotSandbox}. The generated wrapper of every bot calls this.
 */
public final class RobotLauncher {

    private RobotLauncher() {
    }

    /**
     * Loads and creates the robot.
     *
     * @param robotClassName the robot's main class, e.g. "sample.Corners".
     * @param robotName      the robot's name as Classic shows it, e.g. "sample.Corners 1.0".
     * @param classPath      the robot's class path entries, relative to the bot directory: class directories and jars.
     * @return the robot, or a {@link DisabledRobot} when the sandbox refused the robot's classes, as Classic keeps such
     * a robot in the battle with its energy drained.
     * @throws Exception when the robot cannot be created for another reason.
     */
    public static IBasicRobot load(String robotClassName, String robotName, String... classPath) throws Exception {
        URL[] urls = new URL[classPath.length];
        for (int i = 0; i < classPath.length; i++) {
            urls[i] = toUrl(classPath[i]);
        }
        RobotClassLoader loader = new RobotClassLoader(urls, RobotLauncher.class.getClassLoader(), robotClassName);
        String simpleName = robotClassName.substring(robotClassName.lastIndexOf('.') + 1);

        // The data directory is the one RobotData uses: the robot's simple class name with ".data", in the bot directory
        RobotSandbox sandbox = RobotSandbox.get();
        sandbox.install(robotName, loader, new File(simpleName + ".data").getAbsoluteFile(),
                readableDirectory(robotClassName, classPath));

        loader.prepareClasses();

        int violationsBefore = sandbox.getViolationCount();
        // Classic creates the robot on its run thread, so a thread its static initializer or constructor starts is
        // counted as the robot's: it carries the robot's class loader here too
        Thread thread = Thread.currentThread();
        ClassLoader contextClassLoader = thread.getContextClassLoader();
        thread.setContextClassLoader(loader);
        try {
            Class<?> robotClass = Class.forName(robotClassName, true, loader);
            return (IBasicRobot) robotClass.getDeclaredConstructor().newInstance();
        } catch (Exception | LinkageError e) {
            if (sandbox.getViolationCount() == violationsBefore) {
                throw e;
            }
            System.out.println("SYSTEM: Could not load " + robotName + " : ");
            StringWriter trace = new StringWriter();
            e.printStackTrace(new PrintWriter(trace));
            System.out.print(trace);
            return new DisabledRobot(simpleName);
        } finally {
            thread.setContextClassLoader(contextClassLoader);
        }
    }

    private static URL toUrl(String path) throws MalformedURLException {
        // Path.toUri() ends an existing directory's URL with the slash URLClassLoader needs to read classes from it
        return Paths.get(path).toAbsolutePath().normalize().toUri().toURL();
    }

    /**
     * Classic lets a robot read files under its root package directory: the directory of the first package of its main
     * class, in the class directory it was loaded from. A robot loaded from a jar has no such directory on disk under
     * the bridge, as the bridge does not unpack jars, so it may read only its data directory. The bot directory, which
     * holds the wrapper's rewritten copy of the main class, is not the robot's own directory.
     */
    static File readableDirectory(String robotClassName, String... classPath) {
        String classFile = robotClassName.replace('.', '/') + ".class";
        int dot = robotClassName.indexOf('.');
        String rootPackage = dot < 0 ? null : robotClassName.substring(0, dot);
        File botDirectory = canonical(new File("."));

        for (String entry : classPath) {
            File directory = new File(entry);
            if (!directory.isDirectory() || canonical(directory).equals(botDirectory)) {
                continue;
            }
            if (new File(directory, classFile).isFile()) {
                return rootPackage == null ? canonical(directory) : canonical(new File(directory, rootPackage));
            }
        }
        return null;
    }

    private static File canonical(File file) {
        try {
            return file.getCanonicalFile();
        } catch (IOException e) {
            return file.getAbsoluteFile();
        }
    }
}
