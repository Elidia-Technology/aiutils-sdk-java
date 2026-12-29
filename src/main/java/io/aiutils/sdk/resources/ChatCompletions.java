package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.internal.SseParser;
import io.aiutils.sdk.models.ChatModels.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.NoSuchElementException;

public class ChatCompletions {
    private final HttpTransport transport;

    public ChatCompletions(HttpTransport transport) {
        this.transport = transport;
    }

    /**
     * Create a single non-streaming chat completion.
     *
     * <p>{@code request.stream} must stay {@code null} or {@code false}: the gateway answers
     * POST /v1/chat/completions with SSE when {@code stream} is {@code true}, and this method
     * parses a single JSON reply, so a truthy flag is rejected up front. Call
     * {@link #stream(ChatRequest)} instead.
     */
    public ChatResponse create(ChatRequest request) {
        if (Boolean.TRUE.equals(request.stream)) {
            throw new IllegalArgumentException(
                    "create(stream=true) is not supported: the gateway answers POST /v1/chat/completions "
                            + "with SSE when stream is true, and create() parses a single JSON reply. "
                            + "Use client.chat.stream(...) instead.");
        }
        return transport.request("POST", "/v1/chat/completions", request, ChatResponse.class);
    }

    public ChatStream stream(ChatRequest request) {
        request.stream = true;
        InputStream stream = transport.requestStream("POST", "/v1/chat/completions/stream", request);
        return new ChatStream(new SseParser(stream));
    }

    public static class ChatStream implements AutoCloseable, Iterable<ChatStreamChunk> {
        private final SseParser parser;

        ChatStream(SseParser parser) {
            this.parser = parser;
        }

        public ChatStreamChunk next() throws IOException {
            SseParser.SseEvent event = parser.next();
            if (event == null || event.isDone()) {
                return null;
            }
            return new com.google.gson.Gson().fromJson(event.getData(), ChatStreamChunk.class);
        }

        @Override
        public void close() throws IOException {
            parser.close();
        }

        @Override
        public Iterator<ChatStreamChunk> iterator() {
            return new Iterator<ChatStreamChunk>() {
                private ChatStreamChunk next;
                private boolean done = false;

                @Override
                public boolean hasNext() {
                    if (done) return false;
                    try {
                        next = ChatStream.this.next();
                        if (next == null) {
                            done = true;
                            return false;
                        }
                        return true;
                    } catch (IOException e) {
                        done = true;
                        return false;
                    }
                }

                @Override
                public ChatStreamChunk next() {
                    if (next == null && !hasNext()) {
                        throw new NoSuchElementException();
                    }
                    ChatStreamChunk result = next;
                    next = null;
                    return result;
                }
            };
        }
    }
}
