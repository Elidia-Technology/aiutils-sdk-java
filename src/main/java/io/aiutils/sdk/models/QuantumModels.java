package io.aiutils.sdk.models;

import com.google.gson.annotations.SerializedName;
import java.util.List;
import java.util.Map;

public class QuantumModels {

    public static class QuantumCostModel {
        public String billing; // "free" | "paid" | "disabled"
        public String description;
    }

    public static class QuantumBackend {
        public String name;
        public String label;
        public String type;
        @SerializedName("is_available")
        public boolean isAvailable;
        @SerializedName("cost_model")
        public QuantumCostModel costModel;
    }

    public static class QuantumBackendsResponse {
        public List<QuantumBackend> backends;
        public int count;
    }

    /** A single gate in a submitted circuit. {@code angle} is present only on
     *  rx/ry/rz/zz; {@code targets} holds [control, target] for cx/zz and a single
     *  index for the one-qubit gates. */
    public static class QuantumGate {
        public String type; // h | x | rx | ry | rz | cx | zz | measure
        public List<Integer> targets;
        public Double angle;
    }

    public static class QuantumCircuitRequest {
        public String backend;
        @SerializedName("num_qubits")
        public int numQubits;
        public List<QuantumGate> gates;
        public List<Object> measurements;
        public int shots;
        public int seed;
    }

    /** Result payload of a submitted circuit / anneal run; {@code counts} maps a
     *  bitstring to its observation count. */
    public static class QuantumRunResult {
        public Map<String, Integer> counts;
    }

    /** Submission response, shared by {@code POST /v1/quantum/circuits} and
     *  {@code POST /v1/quantum/anneal} (identical wire shape). */
    public static class QuantumCircuitResponse {
        @SerializedName("job_id")
        public String jobId;
        public String status;
        public String backend;
        @SerializedName("dt_reserved")
        public Double dtReserved;
        @SerializedName("dt_consumed")
        public Double dtConsumed;
        public QuantumRunResult result;
    }

    /** {@code POST /v1/quantum/anneal} returns the same wire shape as a circuit
     *  submission. */
    public static class QuantumAnnealResponse extends QuantumCircuitResponse {
    }

    /** Full job record from {@code GET /v1/quantum/circuits/{job_id}}. */
    public static class QuantumCircuitJob {
        public String id;
        @SerializedName("backend_id")
        public String backendId;
        @SerializedName("problem_type")
        public String problemType;
        public String status;
        public int shots;
        @SerializedName("dt_reserved")
        public Double dtReserved;
        @SerializedName("dt_consumed")
        public Double dtConsumed;
        public QuantumRunResult result;
        @SerializedName("error_code")
        public String errorCode;
        @SerializedName("created_at")
        public String createdAt;
        @SerializedName("completed_at")
        public String completedAt;
    }

    public static class QuantumAnnealRequest {
        public String backend;
        public List<List<Integer>> qubo;
        public int p;
        @SerializedName("top_k")
        public int topK;
    }
}
