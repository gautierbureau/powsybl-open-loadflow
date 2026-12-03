/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.math.matrix;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * @author Gautier Bureau {@literal <gautier.bureau at rte-france.com>}
 */
class StaticPivotLUDecompositionTest {

    // A = [[4, 1, 0], [2, 5, 1], [0, 3, 6]] in compressed columns
    private static final int[] COLUMN_START = {0, 2, 5, 7};
    private static final int[] ROW_INDICES = {0, 1, 0, 1, 2, 1, 2};
    private static final double[] VALUES = {4, 2, 1, 5, 3, 1, 6};
    private static final double[][] A = {{4, 1, 0}, {2, 5, 1}, {0, 3, 6}};

    @BeforeAll
    static void checkAvailable() {
        assumeTrue(StaticPivotLUDecomposition.isAvailable(), "The native math library has no static pivot LU");
    }

    private static double[] multiply(double[] x, boolean transposed) {
        double[] y = new double[3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                y[i] += (transposed ? A[j][i] : A[i][j]) * x[j];
            }
        }
        return y;
    }

    @Test
    void solves() {
        try (StaticPivotLUDecomposition lu = new StaticPivotLUDecomposition(COLUMN_START, ROW_INDICES)) {
            assertEquals(0, lu.factor(VALUES));
            double[] b = {1, 2, 3};
            double[] x = b.clone();
            lu.solve(x);
            assertArrayEquals(b, multiply(x, false), 1e-12);
            x = b.clone();
            lu.solveTransposed(x);
            assertArrayEquals(b, multiply(x, true), 1e-12);
        }
    }

    @Test
    void solvesColumns() {
        try (StaticPivotLUDecomposition lu = new StaticPivotLUDecomposition(COLUMN_START, ROW_INDICES)) {
            assertEquals(0, lu.factor(VALUES));
            ByteBuffer buffer = ByteBuffer.allocateDirect(3 * 2 * Double.BYTES).order(ByteOrder.nativeOrder());
            DenseMatrix b = new DenseMatrix(3, 2, () -> buffer);
            double[][] columns = {{1, 2, 3}, {-1, 0, 2}};
            for (int j = 0; j < 2; j++) {
                for (int i = 0; i < 3; i++) {
                    b.set(i, j, columns[j][i]);
                }
            }
            lu.solveTransposed(b);
            for (int j = 0; j < 2; j++) {
                double[] x = {b.get(0, j), b.get(1, j), b.get(2, j)};
                assertArrayEquals(columns[j], multiply(x, true), 1e-12);
            }
        }
    }

    // the same pattern with a zero on the diagonal that elimination does not fill: it needs pivoting
    private static final double[] ZERO_PIVOT_VALUES = {0, 2, 1, 5, 3, 1, 6};
    private static final double[][] ZERO_PIVOT_A = {{0, 1, 0}, {2, 5, 1}, {0, 3, 6}};

    @Test
    void tellsBadPivots() {
        try (StaticPivotLUDecomposition lu = new StaticPivotLUDecomposition(COLUMN_START, ROW_INDICES,
                new StaticPivotLuParameters().setPivotDelays(false))) {
            assertTrue(lu.factor(ZERO_PIVOT_VALUES) > 0);
            // the same analysis factorises good values again
            assertEquals(0, lu.factor(VALUES));
        }
    }

    @Test
    void delaysTheZeroPivot() {
        // with the pivot delays, the order learns to take the zero pivot after the row that gives it a value
        try (StaticPivotLUDecomposition lu = new StaticPivotLUDecomposition(COLUMN_START, ROW_INDICES)) {
            assertEquals(0, lu.factor(ZERO_PIVOT_VALUES));
            double[] b = {1, 2, 3};
            double[] x = b.clone();
            lu.solve(x);
            double[] ax = new double[3];
            for (int i = 0; i < 3; i++) {
                for (int j = 0; j < 3; j++) {
                    ax[i] += ZERO_PIVOT_A[i][j] * x[j];
                }
            }
            assertArrayEquals(b, ax, 1e-12);
        }
    }

    @Test
    void everyEngineAndOrdering() {
        double[] b = {1, 2, 3};
        for (StaticPivotLuParameters.Ordering ordering : StaticPivotLuParameters.Ordering.values()) {
            double[] firstEngine = null;
            for (StaticPivotLuParameters.Engine engine : StaticPivotLuParameters.Engine.values()) {
                StaticPivotLuParameters parameters = new StaticPivotLuParameters().setEngine(engine).setOrdering(ordering);
                try (StaticPivotLUDecomposition lu = new StaticPivotLUDecomposition(COLUMN_START, ROW_INDICES, parameters)) {
                    assertEquals(0, lu.factor(VALUES));
                    double[] x = b.clone();
                    lu.solve(x);
                    assertArrayEquals(b, multiply(x, false), 1e-12);
                    if (firstEngine == null) {
                        firstEngine = x;
                    } else {
                        // the engines give the same factors to the bit
                        assertArrayEquals(firstEngine, x, 0);
                    }
                }
            }
        }
    }

    @Test
    void checksParameters() {
        StaticPivotLuParameters parameters = new StaticPivotLuParameters();
        assertThrows(IllegalArgumentException.class, () -> parameters.setPivotEpsilon(0));
        assertThrows(IllegalArgumentException.class, () -> parameters.setMultiplierLimit(1));
        assertThrows(IllegalArgumentException.class, () -> parameters.setMaxDelayOrders(-1));
        assertEquals(new StaticPivotLuParameters(), new StaticPivotLuParameters(parameters));
        assertEquals("StaticPivotLuParameters(engine=ROW_PAIRS, ordering=FEWEST_OPERATIONS, pivotDelays=true, maxDelayOrders=64, pivotEpsilon=1.0E-13, multiplierLimit=1.0E8)",
                parameters.toString());
    }

    @Test
    void checksSizes() {
        try (StaticPivotLUDecomposition lu = new StaticPivotLUDecomposition(COLUMN_START, ROW_INDICES)) {
            assertThrows(MatrixException.class, () -> lu.factor(new double[2]));
            assertEquals(0, lu.factor(VALUES));
            assertThrows(MatrixException.class, () -> lu.solve(new double[2]));
        }
    }
}
