package io.agilevision.edi;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Posts interchanges to Vendredi (https://vendredi.app), a trading-partner simulator. Each
 * partner in its workspace listens on a path, validates what it receives and answers through
 * its send channel: here, by posting to a {@link ReplyInbox}.
 */
public final class Vendredi {

    private final URI base;
    // HTTP/1.1: the default HTTP/2 upgrade request is left unanswered by some EDI endpoints, Vendredi's included.
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    public Vendredi(URI base) {
        this.base = base;
    }

    /** The address in {@code VENDREDI_URL}, or Vendredi's default on this machine. */
    public static Vendredi fromEnvironment() {
        String url = System.getenv().getOrDefault("VENDREDI_URL", "http://127.0.0.1:8180");
        return new Vendredi(URI.create(url));
    }

    public URI base() {
        return base;
    }

    /** Sends an EDIFACT interchange to the partner listening on {@code path}. */
    public void sendEdifact(String path, String interchange) throws IOException, InterruptedException {
        send(path, interchange, "application/edifact");
    }

    /** Sends an X12 interchange to the partner listening on {@code path}. */
    public void sendX12(String path, String interchange) throws IOException, InterruptedException {
        send(path, interchange, "application/edi-x12");
    }

    private void send(String path, String interchange, String contentType) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(base.resolve(path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", contentType)
                .POST(HttpRequest.BodyPublishers.ofString(interchange))
                .build();
        HttpResponse<String> response = sendWhenReady(request);
        // Vendredi answers 202 Accepted once it has recorded the bytes; replies follow asynchronously.
        if (response.statusCode() != 202) {
            throw new IOException("Vendredi answered " + response.statusCode() + ": " + response.body());
        }
    }

    /** Retries for a few seconds while the simulator starts up, as it may in a fresh container. */
    private HttpResponse<String> sendWhenReady(HttpRequest request) throws IOException, InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (true) {
            try {
                return http.send(request, HttpResponse.BodyHandlers.ofString());
            } catch (ConnectException e) {
                if (System.nanoTime() > deadline) {
                    throw e;
                }
                Thread.sleep(500);
            }
        }
    }
}
