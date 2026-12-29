package io.aiutils.sdk;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.resources.*;

public class AiUtils implements AutoCloseable {
    private final HttpTransport transport;

    public final ChatCompletions chat;
    public final Images images;
    public final Embeddings embeddings;
    public final Generations generations;
    public final Models models;
    public final Wallet wallet;
    public final Billing billing;
    public final Webhooks webhooks;
    public final Files files;
    public final Tools tools;
    public final Batch batch;
    public final Teams teams;
    public final Usage usage;
    public final Referrals referrals;
    public final Account account;
    public final Vault vault;
    public final Rag rag;
    public final Audio audio;
    public final Messages messages;
    public final Quantum quantum;

    public AiUtils(String apiKey) {
        this(apiKey, new AiUtilsOptions());
    }

    public AiUtils(String apiKey, AiUtilsOptions options) {
        this.transport = new HttpTransport(
                options.getBaseUrl(), apiKey, options.getTimeout(), options.getMaxRetries());

        this.chat = new ChatCompletions(transport);
        this.images = new Images(transport);
        this.embeddings = new Embeddings(transport);
        this.generations = new Generations(transport);
        this.models = new Models(transport);
        this.wallet = new Wallet(transport);
        this.billing = new Billing(transport);
        this.webhooks = new Webhooks(transport);
        this.files = new Files(transport);
        this.tools = new Tools(transport);
        this.batch = new Batch(transport);
        this.teams = new Teams(transport);
        this.usage = new Usage(transport);
        this.referrals = new Referrals(transport);
        this.account = new Account(transport);
        this.vault = new Vault(transport);
        this.rag = new Rag(transport);
        this.audio = new Audio(transport);
        this.messages = new Messages(transport);
        this.quantum = new Quantum(transport);
    }

    public Account account() {
        return account;
    }

    public Vault vault() {
        return vault;
    }

    public Rag rag() {
        return rag;
    }

    public static AiUtils of(String apiKey) {
        return new AiUtils(apiKey);
    }

    public static AiUtils of(String apiKey, AiUtilsOptions options) {
        return new AiUtils(apiKey, options);
    }

    @Override
    public void close() {
    }
}
