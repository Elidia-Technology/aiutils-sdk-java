# AiUtils Java SDK

Java client for the [AiUtils Developer API](https://developer.aiutils.io). Uses JDK 11+ `HttpClient` with Gson for JSON.

## Install

> The package is not published to Maven Central yet — install from the GitHub source.

```bash
git clone https://github.com/Elidia-Technology/aiutils-sdk-java
cd aiutils-sdk-java && mvn -q -DskipTests install
```

Then add the dependency to your project:
```xml
<dependency>
    <groupId>io.aiutils</groupId>
    <artifactId>aiutils-sdk</artifactId>
    <version>1.2.0</version>
</dependency>
```

Requires Java 11+.

## Quick Start

```java
import io.aiutils.sdk.AiUtils;
import io.aiutils.sdk.models.ChatModels.*;

import java.util.List;

public class Example {
    public static void main(String[] args) {
        try (AiUtils client = AiUtils.of("ak-dev-YOUR_KEY")) {
            ChatRequest req = new ChatRequest();
            req.model = "gpt-4o";
            req.messages = List.of(new ChatMessage("user", "Hello!"));

            ChatResponse resp = client.chat.create(req);
            System.out.println(resp.choices.get(0).message.content);
        }
    }
}
```

## Configuration

```java
AiUtils client = AiUtils.of("ak-dev-YOUR_KEY",
    new AiUtilsOptions()
        .baseUrl("https://custom-gateway.example.com")
        .timeout(Duration.ofSeconds(120))
        .maxRetries(3)
);
```

## Namespaces

| Namespace       | Methods |
|-----------------|---------|
| `chat`          | `create`, `stream` |
| `images`        | `generate` |
| `embeddings`    | `create` |
| `generations`   | `create`, `get`, `stream` |
| `models`        | `list`, `get`, `pricing` |
| `wallet`        | `balance`, `transactions`, `transactionsAutoPaginate`, `setAlertThreshold`, `estimateCost` |
| `billing`       | `listPacks`, `checkout`, `getInvoice` |
| `webhooks`      | `getConfig`, `setConfig`, `deleteConfig`, `listDeliveries`, `listDeliveriesAutoPaginate` |
| `files`         | `list`, `upload`, `artifacts` |
| `tools`         | `genres`, `execute` |
| `batch`         | `create`, `status` |
| `teams`         | `create`, `list`, `get`, `addMember`, `removeMember`, `assignKey`, `listKeys` |
| `usage`         | `requests`, `byKey`, `analyticsDaily`, `analyticsByModel`, `analyticsByProvider`, `analyticsTopEndpoints` |
| `referrals`     | `status`, `enroll`, `claim` |
| `account`       | `me`, `profile`, `audit`, `notifications`, `markNotificationsRead`, `displayLabel` |
| `vault`         | `tiers`, `get`, `subscribe`, `changeTier`, `cancel`, `resume`, `charges` |
| `rag`           | `createCollection`, `listCollections`, `deleteCollection`, `ingest`, `search`, `corpora`, `searchCorpora`, `listDocuments`, `deleteDocument` |
| `quantum`       | `backends`, `submitCircuit`, `getCircuit`, `anneal` |

## Streaming

### Chat

```java
try (ChatCompletions.ChatStream stream = client.chat.stream(req)) {
    for (ChatStreamChunk chunk : stream) {
        System.out.print(chunk.choices.get(0).delta.content);
    }
}
```

### Generations

```java
try (Generations.GenerationStream stream = client.generations.stream("gen-abc123")) {
    Map<String, Object> event;
    while ((event = stream.next()) != null) {
        System.out.println("Status: " + event.get("status"));
    }
}
```

## Error Handling

All API errors are typed exceptions extending `AiUtilsException`:

```java
try {
    client.chat.create(req);
} catch (AuthenticationException e) {
    // 401 — invalid or expired API key
} catch (InsufficientDTException e) {
    // 402 — not enough DT balance
} catch (ForbiddenException e) {
    // 403 — missing required scope
} catch (RateLimitException e) {
    // 429 — rate limited; e.getRetryAfter() has the wait time
} catch (ProviderException e) {
    // 502/503 — upstream provider issue
} catch (ApiException e) {
    // other 4xx/5xx; e.getStatusCode(), e.getMessage()
}
```

Auto-retry on 429 and 5xx with exponential backoff (default 2 retries).

## Auto-Pagination

```java
TransactionList all = client.wallet.transactionsAutoPaginate(50);
// all.transactions contains every page accumulated
```

## Quantum

Run quantum circuits and QUBO annealing on the DC API quantum surface.

```java
import io.aiutils.sdk.models.QuantumModels.*;

// List backends with real availability + billing model
QuantumBackendsResponse backends = client.quantum.backends();
for (QuantumBackend b : backends.backends)
    System.out.printf("%s: available=%b, billing=%s%n", b.name, b.isAvailable, b.costModel.billing);

// Submit a circuit on a backend (default "local")
QuantumGate h = new QuantumGate();
h.type = "h";
h.targets = List.of(0);

QuantumGate cx = new QuantumGate();
cx.type = "cx";
cx.targets = List.of(0, 1);

QuantumCircuitRequest req = new QuantumCircuitRequest();
req.backend = "local";
req.numQubits = 2;
req.gates = List.of(h, cx);
req.shots = 1024;

QuantumCircuitResponse job = client.quantum.submitCircuit(req);
System.out.println(job.jobId); // "job_abc123"

// Fetch the result (status, counts, dt_consumed)
QuantumCircuitJob result = client.quantum.getCircuit(job.jobId);
System.out.println(result.status);   // "completed"
System.out.println(result.result.counts);

// Solve a QUBO on the local QAOA engine
QuantumAnnealRequest annealReq = new QuantumAnnealRequest();
annealReq.backend = "local";
annealReq.qubo = List.of(List.of(-1, 2), List.of(2, -1));
annealReq.p = 1;
annealReq.topK = 1;
QuantumAnnealResponse solution = client.quantum.anneal(annealReq);
```

Gate shape is `{ "type": "<gate>", "targets": [<qubit>, ...] }`. Allowed types: `h`, `x`, `rx`,
`ry`, `rz`, `cx`, `zz` — `rx`/`ry`/`rz`/`zz` also carry an `angle`; `cx`/`zz` take two targets
`[control, target]`. Qubit 0 is the rightmost bit of a counts key.

### Endpoints

| Method | Path | Description |
|--------|------|-------------|
| GET | `/v1/quantum/backends` | List backends with availability + billing model |
| POST | `/v1/quantum/circuits` | Submit a circuit |
| GET | `/v1/quantum/circuits/{job_id}` | Fetch a circuit job (status, counts, `dt_consumed`) |
| POST | `/v1/quantum/anneal` | Solve a QUBO on the local QAOA engine |

`local` is free; `pennylane` and `braket` are paid per shot. `braket` is unavailable until AWS
credentials are configured. A malformed gate returns HTTP 422; an unavailable backend returns 503.

## License

MIT
