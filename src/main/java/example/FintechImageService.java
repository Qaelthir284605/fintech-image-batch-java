package example;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public final class FintechImageService {
    // Canonical Infrai calls: infrai.image.batch.submit, infrai.queue.publish, infrai.queue.consume.
    private final HttpClient http;
    private final String key;
    private final String baseUrl;

    public FintechImageService(String key, String baseUrl) {
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        this.key = key;
        this.baseUrl = baseUrl;
    }

    public static RiskDecision decideRisk(PaymentEvent event) {
        if (event.amountCents() >= 100_000 || !event.customerVerified()) {
            return RiskDecision.MANUAL_REVIEW;
        }
        return RiskDecision.BATCH_PROCESS;
    }

    public BatchReceipt submit(PaymentEvent event) throws IOException, InterruptedException {
        RiskDecision decision = decideRisk(event);
        if (decision == RiskDecision.MANUAL_REVIEW) {
            return new BatchReceipt(event.reference(), decision, "held-for-review");
        }

        String payload = "{\"queue\":\"fintech-image-jobs\",\"payload\":{\"reference\":\""
                + escape(event.reference()) + "\"}}";
        request("/v1/queue/publish", "POST", payload, event.reference());
        String batch = "{\"items\":[{}],\"idempotency_key\":\""
                + escape(event.reference()) + "\"}";
        request("/v1/image/batch/submit", "POST", batch, event.reference());
        return new BatchReceipt(event.reference(), decision, "submitted");
    }

    public List<String> consume(int maxMessages) throws IOException, InterruptedException {
        String body = "{\"queue\":\"fintech-image-jobs\",\"max_messages\":" + maxMessages
                + ",\"visibility_timeout\":30}";
        request("/v1/queue/consume", "POST", body, "consume");
        return new ArrayList<>();
    }

    private String request(String path, String method, String body, String requestId)
            throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + key)
                .header("Content-Type", "application/json")
                .header("Idempotency-Key", requestId)
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        long delay = 250;
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            String envelope = response.body();
            if (!envelope.contains("\"ok\":false") && !envelope.contains("\"ok\": false")) {
                if (response.statusCode() == 429) {
                    long retryAfter = response.headers().firstValue("Retry-After")
                            .map(FintechImageService::retryAfterMillis).orElse(delay);
                    Thread.sleep(retryAfter);
                    delay *= 2;
                    continue;
                }
                if (response.statusCode() >= 500) {
                    throw new IOException("Infrai transport response: " + response.statusCode());
                }
                return envelope;
            }
            throw new InfraiException(envelope, response.statusCode());
        }
        throw new IOException("request retry budget exhausted");
    }

    private static long retryAfterMillis(String value) {
        try {
            return Math.max(100, Long.parseLong(value.trim()) * 1000);
        } catch (NumberFormatException ignored) {
            return 250;
        }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    public record PaymentEvent(String reference, long amountCents, boolean customerVerified) {}
    public record BatchReceipt(String reference, RiskDecision decision, String status) {}
    public enum RiskDecision { BATCH_PROCESS, MANUAL_REVIEW }
    public static final class InfraiException extends IOException {
        public InfraiException(String envelope, int status) { super("Infrai rejected request (" + status + "): " + envelope); }
    }
}
