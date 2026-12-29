package io.aiutils.sdk.internal;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

public class SseParser implements Closeable {
    private final BufferedReader reader;

    public SseParser(InputStream stream) {
        this.reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
    }

    public SseEvent next() throws IOException {
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isEmpty() || line.startsWith(":")) {
                continue;
            }
            if (line.startsWith("data: ")) {
                String data = line.substring(6);
                if ("[DONE]".equals(data)) {
                    return new SseEvent(null, true);
                }
                return new SseEvent(data, false);
            }
        }
        return null;
    }

    @Override
    public void close() throws IOException {
        reader.close();
    }

    public static class SseEvent {
        private final String data;
        private final boolean done;

        public SseEvent(String data, boolean done) {
            this.data = data;
            this.done = done;
        }

        public String getData() {
            return data;
        }

        public boolean isDone() {
            return done;
        }
    }
}
