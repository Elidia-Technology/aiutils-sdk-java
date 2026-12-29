package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.models.QuantumModels.*;

public class Quantum {
    private final HttpTransport transport;

    public Quantum(HttpTransport transport) {
        this.transport = transport;
    }

    public QuantumBackendsResponse backends() {
        return transport.request("GET", "/v1/quantum/backends", null, QuantumBackendsResponse.class);
    }

    public QuantumCircuitResponse submitCircuit(QuantumCircuitRequest request) {
        return transport.request("POST", "/v1/quantum/circuits", request, QuantumCircuitResponse.class);
    }

    public QuantumCircuitJob getCircuit(String jobId) {
        return transport.request("GET", "/v1/quantum/circuits/" + jobId, null, QuantumCircuitJob.class);
    }

    public QuantumAnnealResponse anneal(QuantumAnnealRequest request) {
        return transport.request("POST", "/v1/quantum/anneal", request, QuantumAnnealResponse.class);
    }
}
