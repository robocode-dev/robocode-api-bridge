package dev.robocode.tankroyale.bridge;

import javax.tools.ToolProvider;
import java.io.ByteArrayOutputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Which members of Classic's published robot API a robot can reference. API-009 checks that the runtime offers each
 * of them, and API-010 that the observable-surface map has a row for each, so both use this one definition.
 */
final class ClassicApiReference {

    /** Classic's battle-control API, used by programs that host battles; a robot never references it. */
    static final String EXCLUDED_PACKAGE = "robocode.control.";

    /**
     * Classic's own launcher and the classes Classic substitutes for Java's file, reflection, threading and random
     * calls when it loads a robot. Classic rewrites the robot's bytecode at load time and documents that robots must
     * not use these classes, so no compiled robot jar references them.
     */
    static final Set<String> EXCLUDED_CLASSES = Set.of(
            "robocode.Robocode",
            "robocode.util.RobotCompat",
            "robocode.util.RobotFileAccess",
            "robocode.util.RobotFileInputStream",
            "robocode.util.RobotFileOutputStream",
            "robocode.util.RobotFileReader",
            "robocode.util.RobotFileWriter",
            "robocode.util.RobotMath",
            "robocode.util.RobotObjectInputStream",
            "robocode.util.RobotReflection",
            "robocode.util.RobotZipFile");

    private ClassicApiReference() {
    }

    /** The jar of Classic's robot API at the version pinned in the version catalog. */
    static Path pinnedJar() {
        return Path.of(System.getProperty("classic.api.jar"));
    }

    /** The public robot-facing classes of a reference jar, in name order, loaded without initialization. */
    static List<Class<?>> robotFacingClasses(Path referenceJar, ClassLoader reference) throws Exception {
        List<String> names = new ArrayList<>();
        try (JarFile jar = new JarFile(referenceJar.toFile())) {
            for (JarEntry entry : Collections.list(jar.entries())) {
                String path = entry.getName();
                if (!path.startsWith("robocode/") || !path.endsWith(".class")) continue;
                String name = path.substring(0, path.length() - ".class".length()).replace('/', '.');
                if (name.startsWith(EXCLUDED_PACKAGE) || EXCLUDED_CLASSES.contains(name.replaceAll("\\$.*", ""))) continue;
                names.add(name);
            }
        }
        Collections.sort(names);
        List<Class<?>> classes = new ArrayList<>();
        for (String name : names) {
            Class<?> type = Class.forName(name, false, reference);
            if (Modifier.isPublic(type.getModifiers())) classes.add(type);
        }
        return classes;
    }

    /** The public and protected constructors, methods and fields a class declares, without synthetic ones. */
    static List<Member> robotFacingMembers(Class<?> type) {
        List<Member> members = new ArrayList<>();
        members.addAll(Arrays.asList(type.getDeclaredMethods()));
        members.addAll(Arrays.asList(type.getDeclaredConstructors()));
        members.addAll(Arrays.asList(type.getDeclaredFields()));
        List<Member> facing = new ArrayList<>();
        for (Member member : members) {
            int modifiers = member.getModifiers();
            if (member.isSynthetic() || !(Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers))) continue;
            facing.add(member);
        }
        return facing;
    }

    /** The short name a member has in the map: a field's name, or a method or constructor with its parameter types. */
    static String mapKey(Member member) {
        if (member instanceof Field) return member.getName();
        Class<?>[] parameters = member instanceof Method
                ? ((Method) member).getParameterTypes()
                : ((Constructor<?>) member).getParameterTypes();
        StringJoiner joined = new StringJoiner(", ");
        for (Class<?> parameter : parameters) joined.add(parameter.getSimpleName());
        String name = member instanceof Constructor ? member.getDeclaringClass().getSimpleName() : member.getName();
        return name + "(" + joined + ")";
    }

    /** Opens a reference jar in a class loader that sees nothing else, so it cannot pick up the runtime's classes. */
    static URLClassLoader isolatedLoader(Path referenceJar) throws Exception {
        return new URLClassLoader(new URL[]{referenceJar.toUri().toURL()}, null);
    }

    /** Compiles the given sources into a jar under {@code temp}, standing in for a Classic API jar in a test. */
    static Path compileReference(Path temp, Map<String, String> sources) throws Exception {
        Path sourceDir = Files.createDirectories(temp.resolve("src"));
        Path classes = Files.createDirectories(temp.resolve("classes"));
        List<String> arguments = new ArrayList<>(List.of("-d", classes.toString()));
        for (Map.Entry<String, String> source : sources.entrySet()) {
            Path file = sourceDir.resolve(source.getKey());
            Files.createDirectories(file.getParent());
            Files.writeString(file, source.getValue());
            arguments.add(file.toString());
        }
        ByteArrayOutputStream errors = new ByteArrayOutputStream();
        int result = ToolProvider.getSystemJavaCompiler().run(null, errors, errors, arguments.toArray(new String[0]));
        assertEquals(0, result, errors.toString(StandardCharsets.UTF_8));
        Path jar = temp.resolve("reference.jar");
        try (JarOutputStream output = new JarOutputStream(Files.newOutputStream(jar));
             var files = Files.walk(classes)) {
            for (Path file : (Iterable<Path>) files.filter(Files::isRegularFile)::iterator) {
                output.putNextEntry(new JarEntry(classes.relativize(file).toString().replace('\\', '/')));
                output.write(Files.readAllBytes(file));
                output.closeEntry();
            }
        }
        return jar;
    }
}
