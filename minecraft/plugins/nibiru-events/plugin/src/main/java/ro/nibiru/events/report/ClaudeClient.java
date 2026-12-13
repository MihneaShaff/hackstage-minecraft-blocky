package ro.nibiru.events.report;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;

/**
 * Minimal Claude Messages API client over {@code java.net.http} (no SDK: the plugin ships without extra libraries).
 * One non-streaming request per report, called off the main thread. The API key is sent only in the
 * {@code x-api-key} header; it is never logged and never part of an error message.
 */
final class ClaudeClient {

    static final String ENDPOINT = "https://api.anthropic.com/v1/messages";
    static final String API_VERSION = "2026-10-21";
    /** Server-side refusal fallback (beta): on a policy decline the API re-runs the request on a fallback model. */
    static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";

    private final HttpClient http;
    private final String apiKey;
    private final String model;
    private final String effort;
    private final Duration timeout;

    ClaudeClient(String apiKey, String model, String effort, Duration timeout) {
        this.apiKey = apiKey;
        this.model = model;
        this.effort = effort;
        this.timeout = timeout;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();
    }

    /** The request body (adaptive thinking is the default on this model, so {@code thinking} is left out). */
    static String body(String model, String effort, String system, String user) {
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("max_tokens", 16000);
        body.addProperty("system", system);
        JsonObject output = new JsonObject();
        output.addProperty("effort", effort);
        body.add("output_config", output);
        body.addProperty("fallbacks", "default");
        JsonArray messages = new JsonArray();
        JsonObject message = new JsonObject();
        message.addProperty("role", "user");
        message.addProperty("content", user);
        messages.add(message);
        body.add("messages", messages);
        return body.toString();
    }

    /**
     * The text of the answer, or a short reason why there is none (thrown as {@link IOException}). Retries twice on
     * rate limits, overload and server errors.
     */
    String complete(String system, String user) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(ENDPOINT))
                .timeout(timeout)
                .header("content-type", "application/json")
                .header("x-api-key", apiKey)
                .header("anthropic-version", API_VERSION)
                .header("anthropic-beta", FALLBACK_BETA)
                .POST(HttpRequest.BodyPublishers.ofString(body(model, effort, system, user)))
                .build();
        IOException last = null;
        for (int attempt = 0; attempt < 3; attempt++) {
            HttpResponse<String> response;
            try {
                response = http.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (IOException e) {
                last = new IOException("conexiune esuata: " + e.getClass().getSimpleName());
                Thread.sleep(1000L << attempt);
                continue;
            }
            int status = response.statusCode();
            if (status == 200) {
                return text(response.body());
            }
            last = new IOException("HTTP " + status + error(response.body()));
            if (status != 429 && status != 529 && status < 500) {
                throw last; // 400 / 401 / 403 / 404: retrying won't help
            }
            long wait = response.headers().firstValue("retry-after").map(ClaudeClient::seconds).orElse(1L << attempt);
            Thread.sleep(Math.min(30, Math.max(1, wait)) * 1000L);
        }
        throw last;
    }

    /** Joins the text blocks; thinking and fallback blocks are skipped. A refusal or a cut answer is an error. */
    static String text(String json) throws IOException {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        String stop = root.has("stop_reason") && !root.get("stop_reason").isJsonNull() ? root.get("stop_reason").getAsString() : "";
        if (stop.equals("refusal")) throw new IOException("modelul a refuzat cererea");
        if (stop.equals("max_tokens")) throw new IOException("raspunsul a fost taiat (max_tokens)");
        StringBuilder out = new StringBuilder();
        for (JsonElement block : root.getAsJsonArray("content")) {
            JsonObject b = block.getAsJsonObject();
            if (b.has("type") && b.get("type").getAsString().equals("text")) out.append(b.get("text").getAsString());
        }
        if (out.isEmpty()) throw new IOException("raspuns fara text");
        return out.toString();
    }

    private static String error(String body) {
        try {
            JsonObject e = JsonParser.parseString(body).getAsJsonObject().getAsJsonObject("error");
            return Optional.ofNullable(e).map(o -> " " + o.get("type").getAsString() + ": " + o.get("message").getAsString()).orElse("");
        } catch (RuntimeException ex) {
            return "";
        }
    }

    private static long seconds(String value) {
        try {
            return (long) Math.ceil(Double.parseDouble(value));
        } catch (NumberFormatException e) {
            return 1;
        }
    }
}
