/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.math.matrix;

import java.util.Objects;

/**
 * The options of a {@link StaticPivotLUDecomposition}, given at its creation.
 *
 * @author Gautier Bureau {@literal <gautier.bureau at rte-france.com>}
 */
public class StaticPivotLuParameters {

    /** How the rows are eliminated. Both give the same factors to the bit. */
    public enum Engine {
        /** Row by row (with an AVX-512 variant on the CPUs that have it). */
        ROWS,
        /**
         * Two rows with the same columns (the two variables of a bus) together, and two pivot rows with the same upper
         * columns together: fewer, longer loops.
         */
        ROW_PAIRS
    }

    /** The elimination order, computed once from the pattern. */
    public enum Ordering {
        /** Tinney's greedy minimum fill. */
        MINIMUM_FILL,
        /** Approximate minimum degree. */
        AMD,
        /** The one of the two whose factorisation has fewer operations. */
        FEWEST_OPERATIONS
    }

    public static final Engine DEFAULT_ENGINE = Engine.ROW_PAIRS;
    public static final Ordering DEFAULT_ORDERING = Ordering.FEWEST_OPERATIONS;
    public static final boolean DEFAULT_PIVOT_DELAYS = true;
    public static final int DEFAULT_MAX_DELAY_ORDERS = 64;
    public static final double DEFAULT_PIVOT_EPSILON = 1e-13;
    public static final double DEFAULT_MULTIPLIER_LIMIT = 1e8;

    private Engine engine = DEFAULT_ENGINE;
    private Ordering ordering = DEFAULT_ORDERING;
    private boolean pivotDelays = DEFAULT_PIVOT_DELAYS;
    private int maxDelayOrders = DEFAULT_MAX_DELAY_ORDERS;
    private double pivotEpsilon = DEFAULT_PIVOT_EPSILON;
    private double multiplierLimit = DEFAULT_MULTIPLIER_LIMIT;

    public StaticPivotLuParameters() {
    }

    public StaticPivotLuParameters(StaticPivotLuParameters other) {
        this.engine = other.engine;
        this.ordering = other.ordering;
        this.pivotDelays = other.pivotDelays;
        this.maxDelayOrders = other.maxDelayOrders;
        this.pivotEpsilon = other.pivotEpsilon;
        this.multiplierLimit = other.multiplierLimit;
    }

    public Engine getEngine() {
        return engine;
    }

    public StaticPivotLuParameters setEngine(Engine engine) {
        this.engine = Objects.requireNonNull(engine);
        return this;
    }

    public Ordering getOrdering() {
        return ordering;
    }

    public StaticPivotLuParameters setOrdering(Ordering ordering) {
        this.ordering = Objects.requireNonNull(ordering);
        return this;
    }

    /** Whether the order learns to delay the pivots that cancel in it, and factorises again on the delayed order. */
    public boolean isPivotDelays() {
        return pivotDelays;
    }

    public StaticPivotLuParameters setPivotDelays(boolean pivotDelays) {
        this.pivotDelays = pivotDelays;
        return this;
    }

    /** How many orders the pivot delays build at most. */
    public int getMaxDelayOrders() {
        return maxDelayOrders;
    }

    public StaticPivotLuParameters setMaxDelayOrders(int maxDelayOrders) {
        if (maxDelayOrders < 0) {
            throw new IllegalArgumentException("Invalid maximum number of delay orders: " + maxDelayOrders);
        }
        this.maxDelayOrders = maxDelayOrders;
        return this;
    }

    /** A pivot below this in magnitude is replaced by +-pivotEpsilon, and the factorisation is not trusted. */
    public double getPivotEpsilon() {
        return pivotEpsilon;
    }

    public StaticPivotLuParameters setPivotEpsilon(double pivotEpsilon) {
        if (!(pivotEpsilon > 0)) {
            throw new IllegalArgumentException("Invalid pivot epsilon: " + pivotEpsilon);
        }
        this.pivotEpsilon = pivotEpsilon;
        return this;
    }

    /**
     * A multiplier past this makes the factorisation not trusted, and a pivot below its inverse times the largest
     * |A| of its row and column has cancelled in the order.
     */
    public double getMultiplierLimit() {
        return multiplierLimit;
    }

    public StaticPivotLuParameters setMultiplierLimit(double multiplierLimit) {
        if (!(multiplierLimit > 1)) {
            throw new IllegalArgumentException("Invalid multiplier limit: " + multiplierLimit);
        }
        this.multiplierLimit = multiplierLimit;
        return this;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StaticPivotLuParameters other)) {
            return false;
        }
        return engine == other.engine && ordering == other.ordering && pivotDelays == other.pivotDelays
                && maxDelayOrders == other.maxDelayOrders && pivotEpsilon == other.pivotEpsilon
                && multiplierLimit == other.multiplierLimit;
    }

    @Override
    public int hashCode() {
        return Objects.hash(engine, ordering, pivotDelays, maxDelayOrders, pivotEpsilon, multiplierLimit);
    }

    @Override
    public String toString() {
        return "StaticPivotLuParameters(engine=" + engine + ", ordering=" + ordering + ", pivotDelays=" + pivotDelays
                + ", maxDelayOrders=" + maxDelayOrders + ", pivotEpsilon=" + pivotEpsilon
                + ", multiplierLimit=" + multiplierLimit + ")";
    }
}
