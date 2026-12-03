/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.openloadflow.ac;

/**
 * The LU decomposition the AC Jacobian matrix is factorised with, on the {@link AcJacobianStructure#FIXED} structure.
 *
 * @author Gautier Bureau {@literal <gautier.bureau at rte-france.com>}
 */
public enum AcJacobianLuDecomposition {
    /**
     * The LU decomposition of the matrix factory (KLU with the sparse matrices), refactorised on the pivots of the
     * previous factorisation.
     */
    KLU,

    /**
     * The static pivot LU of the native math library: an order and a fill computed once for the structure, then a
     * list of operations per factorisation, with the pivots on the diagonal; the order learns to delay the pivots that
     * cancel in it. A factorisation whose pivots are too small or whose multipliers are too large is done again with
     * {@link #KLU}. Its options are those of {@link com.powsybl.math.matrix.StaticPivotLuParameters}. Needs a native
     * math library that has it; without it, {@link #KLU} is used.
     */
    STATIC_PIVOT
}
