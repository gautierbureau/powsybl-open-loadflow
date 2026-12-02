/**
 * Copyright (c) 2026, RTE (http://www.rte-france.com)
 * This Source Code Form is subject to the terms of the Mozilla Public
 * License, v. 2.0. If a copy of the MPL was not distributed with this
 * file, You can obtain one at http://mozilla.org/MPL/2.0/.
 * SPDX-License-Identifier: MPL-2.0
 */
package com.powsybl.openloadflow.sa;

import com.powsybl.contingency.BranchContingency;
import com.powsybl.contingency.Contingency;
import com.powsybl.ieeecdf.converter.IeeeCdfNetworkFactory;
import com.powsybl.iidm.network.Network;
import com.powsybl.loadflow.LoadFlowParameters;
import com.powsybl.openloadflow.test.CommonTestConfig;
import com.powsybl.openloadflow.OpenLoadFlowParameters;
import com.powsybl.openloadflow.ac.AcJacobianStructure;
import com.powsybl.openloadflow.test.networks.NodeBreakerNetworkFactory;
import com.powsybl.security.PostContingencyComputationStatus;
import com.powsybl.security.SecurityAnalysisResult;
import com.powsybl.security.results.BusResult;
import com.powsybl.security.results.PostContingencyResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A contingency that isolates the slack bus moves it, and the base state restored after it leaves the slack bus to be
 * chosen again: the contingencies planned or simulated after it must be solved as if they were alone.
 *
 * @author Gautier Bureau {@literal <gautier.bureau at rte-france.com>}
 */
class ContingencySlackRestoreTest extends AbstractOpenSecurityAnalysisTest {

    private static final double TOLERANCE = 1e-6;

    ContingencySlackRestoreTest(CommonTestConfig commonTestConfig) {
        super(commonTestConfig);
    }

    private Map<String, PostContingencyResult> run(Supplier<Network> networkSupplier, AcJacobianStructure structure,
                                                   List<Contingency> contingencies) {
        Network network = networkSupplier.get();
        LoadFlowParameters parameters = new LoadFlowParameters();
        OpenLoadFlowParameters.create(parameters).setAcJacobianStructure(structure);
        SecurityAnalysisResult result = runSecurityAnalysis(network, contingencies, createNetworkMonitors(network), parameters);
        return result.getPostContingencyResults().stream()
                .collect(Collectors.toMap(r -> r.getContingency().getId(), Function.identity()));
    }

    private static void assertSame(PostContingencyResult expected, PostContingencyResult actual) {
        assertEquals(PostContingencyComputationStatus.CONVERGED, expected.getStatus());
        assertEquals(expected.getStatus(), actual.getStatus());
        Map<String, BusResult> buses = actual.getNetworkResult().getBusResults().stream()
                .collect(Collectors.toMap(BusResult::getBusId, Function.identity()));
        assertEquals(expected.getNetworkResult().getBusResults().size(), buses.size());
        for (BusResult bus : expected.getNetworkResult().getBusResults()) {
            assertEquals(bus.getV(), buses.get(bus.getBusId()).getV(), TOLERANCE, bus.getBusId());
            assertEquals(bus.getAngle(), buses.get(bus.getBusId()).getAngle(), TOLERANCE, bus.getBusId());
        }
    }

    @Test
    void sameResultAloneAndWithAContingencyIsolatingTheSlackBus() {
        Contingency isolating = new Contingency("isolating", new BranchContingency("L1-2-1"), new BranchContingency("L1-5-1"));
        Contingency plain = new Contingency("plain", new BranchContingency("L1-2-1"));
        for (AcJacobianStructure structure : AcJacobianStructure.values()) {
            PostContingencyResult alone = run(IeeeCdfNetworkFactory::create14, structure, List.of(plain)).get("plain");
            // before it, the slack bus is to be chosen again after its simulation; after it, after its planning
            assertSame(alone, run(IeeeCdfNetworkFactory::create14, structure, List.of(isolating, plain)).get("plain"));
            assertSame(alone, run(IeeeCdfNetworkFactory::create14, structure, List.of(plain, isolating)).get("plain"));
        }
    }

    @Test
    void sameResultOnBothStructuresAfterABusbarSectionIsolatingTheSlackBus() {
        Contingency busbarSection = Contingency.busbarSection("BBS1");
        Contingency line = new Contingency("L2", new BranchContingency("L2"));
        for (List<Contingency> contingencies : List.of(List.of(busbarSection, line), List.of(line, busbarSection))) {
            Map<String, PostContingencyResult> indexed = run(NodeBreakerNetworkFactory::create, AcJacobianStructure.INDEXED, contingencies);
            Map<String, PostContingencyResult> fixed = run(NodeBreakerNetworkFactory::create, AcJacobianStructure.FIXED, contingencies);
            assertEquals(indexed.keySet(), fixed.keySet());
            indexed.forEach((id, result) -> assertSame(result, fixed.get(id)));
        }
    }
}
