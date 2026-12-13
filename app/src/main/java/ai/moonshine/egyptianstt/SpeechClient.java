package ai.moonshine.egyptianstt;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.ConnectException;
import java.net.HttpURLConnection;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Talks to the egtts server over its OpenAI-compatible speech endpoint.
 *
 * <p>egtts runs on the same phone (Termux), so the default address is loopback. Nothing else is
 * assumed: the request is the standard {@code POST /v1/audio/speech} shape, so pointing this at any
 * other compatible server works too.
 */
final class SpeechClient {

    static final String DEFAULT_BASE = "http://127.0.0.1:8880";

    /** The server could not be reached at all - almost always "egtts is not running". */
    static final class NotRunning extends IOException {
        NotRunning(String message) {
            super(message);
        }
    }

    private SpeechClient() {
    }

    static byte[] speak(String baseUrl, String text, String voice, String model) throws IOException {
        String base = baseUrl == null ? DEFAULT_BASE : baseUrl.trim();
        if (base.isEmpty()) {
            base = DEFAULT_BASE;
        }
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        URL url = new URL(base + "/v1/audio/speech");

        JSONObject body = new JSONObject();
        try {
            body.put("model", model);
            body.put("input", text);
            body.put("voice", voice);
            body.put("response_format", "wav");
        } catch (Exception e) {
            throw new IOException("could not build the request");
        }

        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(60000);
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "audio/wav, audio/*");
            try (OutputStream out = connection.getOutputStream()) {
                out.write(body.toString().getBytes(StandardCharsets.UTF_8));
            }

            int code = connection.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new IOException("HTTP " + code);
            }
            try (InputStream in = connection.getInputStream()) {
                ByteArrayOutputStream buffer = new ByteArrayOutputStream();
                byte[] chunk = new byte[16 * 1024];
                int read;
                while ((read = in.read(chunk)) > 0) {
                    buffer.write(chunk, 0, read);
                }
                if (buffer.size() == 0) {
                    throw new IOException("empty audio");
                }
                return buffer.toByteArray();
            }
        } catch (ConnectException | NoRouteToHostException | SocketTimeoutException e) {
            throw new NotRunning(e.getClass().getSimpleName());
        } finally {
            connection.disconnect();
        }
    }
}
