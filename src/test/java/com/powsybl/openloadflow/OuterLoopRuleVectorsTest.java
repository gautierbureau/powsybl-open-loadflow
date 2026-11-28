/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.openloadflow;

import com.powsybl.openloadflow.ac.outerloop.AcDcConverterPowerLimitsDecisions;
import com.powsybl.openloadflow.ac.outerloop.AutomationSystemDecisions;
import com.powsybl.openloadflow.ac.outerloop.MonitoringVoltageDecisions;
import com.powsybl.openloadflow.ac.outerloop.SecondaryVoltageControlDecisions;
import com.powsybl.openloadflow.ac.outerloop.tap.TransformerRatioDecisions;
import com.powsybl.openloadflow.lf.outerloop.AreaInterchangeControlDecisions;
import com.powsybl.openloadflow.lf.outerloop.HvdcAcEmulationDecisions;
import com.powsybl.openloadflow.lf.outerloop.IncrementalControlDecisions;
import com.powsybl.openloadflow.lf.outerloop.PhaseControlDecisions;
import com.powsybl.openloadflow.network.DiscretePositionDecisions;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Reference vectors of the outer loops' rules: every public static function of numbers of each {@code ...Decisions}
 * class, called on boundary values (equal, one bit apart, zero of both signs, NaN) and on seeded random ones, with the
 * Java's result. Another implementation of the same rules (the device's, generated from this Java) is checked against
 * the files, call by call and bit for bit.
 *
 * <p>A line is {@code <function> <arguments> = <result>}, as {@code ReactiveLimitsDecisionsVectorsTest}'s: a double is
 * the 16 hexadecimal digits of its bits, a boolean is 0 or 1, an int is decimal. The functions are those whose
 * parameters and result are all {@code double}, {@code boolean} or {@code int}, in the order of their name then of
 * their number of parameters. The test fails when a file is not what the Java gives now; run it with
 * {@code -Dolf.updateTestVectors=true} to write the files again after a deliberate change of a rule.
 *
 * @author Gautier Bureau {@literal <gautier.bureau at rte-france.com>}
 */
class OuterLoopRuleVectorsTest {

    private static final String DIRECTORY = "outerLoopRuleVectors";

    private static final int CALLS_PER_FUNCTION = 400;

    private static final Map<String, Class<?>> CLASSES = List.of(
            MonitoringVoltageDecisions.class, PhaseControlDecisions.class, IncrementalControlDecisions.class,
            HvdcAcEmulationDecisions.class, AutomationSystemDecisions.class, AcDcConverterPowerLimitsDecisions.class,
            TransformerRatioDecisions.class, SecondaryVoltageControlDecisions.class, DiscretePositionDecisions.class,
            AreaInterchangeControlDecisions.class)
            .stream().collect(Collectors.toMap(Class::getSimpleName, Function.identity()));

    /** Values that make the rules' comparisons meet: equal values, one bit apart, both zeros, NaN, the usual scales. */
    private static final double[] DOUBLES = {0.0, -0.0, 1.0, -1.0, 0.5, -0.5, 2.0, -2.0, Math.nextUp(1.0), Math.nextDown(1.0),
        1e-4, -1e-4, 1e-5, 1.01e-5, 1e-6, 0.05, -0.05, 0.95, 1.05, 400.0, 0.005, 100.0, 0.25, 1e-3, Double.NaN};

    private static final int[] INTS = {-1, 0, 1, 2, 3, 4, 5, 6};

    private static boolean isNumber(Class<?> type) {
        return type == double.class || type == boolean.class || type == int.class;
    }

    private static List<Method> functions(Class<?> rules) {
        return Arrays.stream(rules.getDeclaredMethods())
                .filter(m -> Modifier.isPublic(m.getModifiers()) && Modifier.isStatic(m.getModifiers()))
                .filter(m -> isNumber(m.getReturnType()) && Arrays.stream(m.getParameterTypes()).allMatch(OuterLoopRuleVectorsTest::isNumber))
                .sorted(Comparator.comparing(Method::getName).thenComparingInt(Method::getParameterCount))
                .toList();
    }

    private static String format(Object value) {
        if (value instanceof Double d) {
            return String.format("%016x", Double.doubleToRawLongBits(d));
        }
        if (value instanceof Boolean b) {
            return b ? "1" : "0";
        }
        return value.toString();
    }

    private static Object argument(Class<?> type, Random random) {
        if (type == boolean.class) {
            return random.nextBoolean();
        }
        if (type == int.class) {
            return random.nextInt(4) == 0 ? random.nextInt(14) - 3 : INTS[random.nextInt(INTS.length)];
        }
        return random.nextInt(4) == 0 ? 4 * random.nextDouble() - 2 : DOUBLES[random.nextInt(DOUBLES.length)];
    }

    static String vectors(Class<?> rules) throws IllegalAccessException, InvocationTargetException {
        StringBuilder out = new StringBuilder();
        for (Method function : functions(rules)) {
            // the same seed gives the same arguments on every Java, whatever the other functions of the class
            Random random = new Random(function.getName().hashCode() * 31L + function.getParameterCount());
            Class<?>[] types = function.getParameterTypes();
            for (int k = 0; k < CALLS_PER_FUNCTION; k++) {
                Object[] arguments = new Object[types.length];
                for (int a = 0; a < types.length; a++) {
                    arguments[a] = argument(types[a], random);
                }
                out.append(function.getName());
                for (Object argument : arguments) {
                    out.append(' ').append(format(argument));
                }
                out.append(" = ").append(format(function.invoke(null, arguments))).append('\n');
            }
        }
        return out.toString();
    }

    @ParameterizedTest
    @ValueSource(strings = {"MonitoringVoltageDecisions", "PhaseControlDecisions", "IncrementalControlDecisions",
        "HvdcAcEmulationDecisions", "AutomationSystemDecisions", "AcDcConverterPowerLimitsDecisions", "TransformerRatioDecisions",
        "SecondaryVoltageControlDecisions", "DiscretePositionDecisions", "AreaInterchangeControlDecisions"})
    void vectorsAreWhatTheJavaGives(String className) throws IOException, ReflectiveOperationException {
        Class<?> rules = CLASSES.get(className);
        assertFalse(functions(rules).isEmpty(), className + " has no function of numbers");
        String vectors = vectors(rules);
        String resource = "/" + DIRECTORY + "/" + className + ".txt";
        if (Boolean.getBoolean("olf.updateTestVectors")) {
            Path path = Path.of("src", "test", "resources", DIRECTORY, className + ".txt");
            Files.createDirectories(path.getParent());
            Files.writeString(path, vectors, StandardCharsets.UTF_8);
            return;
        }
        String committed;
        try (InputStream is = getClass().getResourceAsStream(resource)) {
            assertNotNull(is, "missing " + resource + ": run this test with -Dolf.updateTestVectors=true");
            committed = new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
        String[] expected = committed.split("\n");
        String[] actual = vectors.split("\n");
        for (int i = 0; i < Math.min(expected.length, actual.length); i++) {
            assertEquals(expected[i], actual[i], "line " + (i + 1) + " of " + resource);
        }
        assertEquals(expected.length, actual.length, "number of lines of " + resource);
    }
}
