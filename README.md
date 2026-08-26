# AiUtils Java SDK

> **Build v1.0.0** — download `aiutils-sdk-1.0.0.jar` from the [GitHub Release](https://github.com/Elidia-Technology/aiutils-sdk-java/releases/tag/v1.0.0). Registry publishing (Maven Central) is planned for a later stage.


Java client for the [AiUtils Developer API](https://developer.aiutils.io). Uses JDK 11+ `HttpClient` with Gson for JSON.

## Install

### Maven
```xml
<dependency>
    <groupId>io.aiutils</groupId>
    <artifactId>aiutils-sdk</artifactId>
    <version>1.0.0</version>
</dependency>
```

### Gradle
```groovy
implementation 'io.aiutils:aiutils-sdk:1.0.0'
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

## License

MIT
