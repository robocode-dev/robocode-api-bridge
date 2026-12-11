package dev.robocode.tankroyale.bridge.conformance;

import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Runs a conformance case the number of times {@code conformance.repeats} states, and reports
 * each difference as deterministic or intermittent (HARN-010).
 *
 * The whole test method is repeated rather than each battle, so every case is covered by one
 * mechanism, including those that read outcomes directly or run a recorded measurement. Each
 * run starts from nothing: the case forgets the outcomes of the previous run, and a
 * {@code @TempDir} directory is replaced by a fresh subdirectory of it, so a run never measures
 * what an earlier run left behind.
 *
 * With the default count of one the case runs exactly as it always has, and a failure keeps its
 * own message.
 */
final class RepeatedRuns implements InvocationInterceptor {

    static final String REPEATS = "conformance.repeats";

    /** A case that caches battle outcomes, and must drop them before the next run. */
    interface FreshRun {
        void forgetOutcomes();
    }

    @Override
    public void interceptTestMethod(Invocation<Void> invocation,
                                    ReflectiveInvocationContext<Method> invocationContext,
                                    ExtensionContext extensionContext) throws Throwable {
        int repeats = repeats(extensionContext);
        if (repeats <= 1) {
            invocation.proceed();
            return;
        }
        invocation.skip();
        Object target = invocationContext.getTarget().orElseThrow();
        Method method = invocationContext.getExecutable();
        method.setAccessible(true);

        List<String> failures = new ArrayList<>();
        Throwable first = null;
        for (int run = 1; run <= repeats; run++) {
            if (target instanceof FreshRun fresh) {
                fresh.forgetOutcomes();
            }
            try {
                method.invoke(target, argumentsFor(run, method, invocationContext.getArguments()));
                failures.add(null);
            } catch (InvocationTargetException wrapped) {
                Throwable cause = wrapped.getCause();
                if (cause instanceof TestAbortedException && run == 1) {
                    // An absent environment skips the case; a skip is not a run that passed.
                    throw cause;
                }
                // A skip after the first run would discard what earlier runs showed, so it is
                // counted as a difference of its own. An error that is not an assertion is
                // described by its class and message, with no marker between them, so two
                // different errors of one class stay two differences.
                failures.add(cause instanceof TestAbortedException
                        ? "run skipped after earlier runs: " + cause.getMessage()
                        : cause instanceof AssertionError
                        ? cause.getMessage()
                        : cause.getClass().getName() + " - " + cause.getMessage());
                if (first == null) {
                    first = cause;
                }
            }
        }

        List<RepeatVerdict.Difference> differences = RepeatVerdict.classify(failures);
        extensionContext.publishReportEntry("conformance.verdict", RepeatVerdict.summary(differences, repeats));
        if (!differences.isEmpty()) {
            throw new AssertionError(RepeatVerdict.report(differences, repeats), first);
        }
    }

    private static int repeats(ExtensionContext context) {
        String value = context.getConfigurationParameter(REPEATS).orElse("1").strip();
        int repeats;
        try {
            repeats = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(REPEATS + " must be a whole number, not '" + value + "'", e);
        }
        if (repeats < 1) {
            throw new IllegalArgumentException(REPEATS + " must be at least 1, not " + repeats);
        }
        return repeats;
    }

    private static Object[] argumentsFor(int run, Method method, List<Object> arguments) throws Exception {
        Object[] values = arguments.toArray();
        Parameter[] parameters = method.getParameters();
        for (int i = 0; i < values.length && i < parameters.length; i++) {
            if (parameters[i].isAnnotationPresent(TempDir.class) && values[i] instanceof Path directory) {
                values[i] = Files.createDirectories(directory.resolve("run-" + run));
            }
        }
        return values;
    }
}
