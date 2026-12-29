package io.aiutils.sdk.resources;

import io.aiutils.sdk.internal.HttpTransport;
import io.aiutils.sdk.internal.SseParser;
import io.aiutils.sdk.models.MessageModels.*;

import java.io.IOException;
import java.io.InputStream;
import java.util.Iterator;
import java.util.NoSuchElementException;

/**
 * Anthropic Messages surface: non-stream {@code create} (POST /v1/messages) and
 * {@code stream} (POST /v1/messages/stream, server-sent events).
 */
public class Messages {
    private final HttpTransport transport;

    public Messages(HttpTransport transport) {
        this.transport = transport;
    }

    /**
     * Create a non-streaming assistant message (POST /v1/messages).
     */
    public MessageResponse create(MessageRequest request) {
        return transport.request("POST", "/v1/messages", request, MessageResponse.class);
    }

    /**
     * Stream an assistant message (POST /v1/messages/stream). The request's
     * {@code stream} flag is set to {@code true} automatically, mirroring the
     * chat stream behaviour.
     */
    public MessageStream stream(MessageRequest request) {
        request.stream = true;
        InputStream stream = transport.requestStream("POST", "/v1/messages/stream", request);
        return new MessageStream(new SseParser(stream));
    }

    /**
     * Iterable of Anthropic SSE events from POST /v1/messages/stream. Each event
     * is parsed into a {@link MessageStreamEvent}; the stream ends when the server
     * sends the {@code [DONE]} marker or closes the connection.
     */
    public static class MessageStream implements AutoCloseable, Iterable<MessageStreamEvent> {
        private final SseParser parser;

        MessageStream(SseParser parser) {
            this.parser = parser;
        }

        public MessageStreamEvent next() throws IOException {
            SseParser.SseEvent event = parser.next();
            if (event == null || event.isDone()) {
                return null;
            }
            return new com.google.gson.Gson().fromJson(event.getData(), MessageStreamEvent.class);
        }

        @Override
        public void close() throws IOException {
            parser.close();
        }

        @Override
        public Iterator<MessageStreamEvent> iterator() {
            return new Iterator<MessageStreamEvent>() {
                private MessageStreamEvent next;
                private boolean done = false;

                @Override
                public boolean hasNext() {
                    if (done) return false;
                    try {
                        next = MessageStream.this.next();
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
                public MessageStreamEvent next() {
                    if (next == null && !hasNext()) {
                        throw new NoSuchElementException();
                    }
                    MessageStreamEvent result = next;
                    next = null;
                    return result;
                }
            };
        }
    }
}
