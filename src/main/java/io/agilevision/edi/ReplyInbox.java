package io.agilevision.edi;

import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * Receives the interchanges a trading partner posts back: acknowledgements and business replies.
 * Each partner in the Vendredi workspace sends to a path of its own, such as {@code /edifact}.
 */
public final class ReplyInbox implements AutoCloseable {

    /** An interchange that arrived, and the path it was posted to. */
    public record Reply(String path, String body) {
    }

    private final HttpServer server;
    private final BlockingQueue<Reply> replies = new LinkedBlockingQueue<>();

    private ReplyInbox(HttpServer server) {
        this.server = server;
    }

    /** Listens on every interface, so that a partner in another container can reach it. */
    public static ReplyInbox listen(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        ReplyInbox inbox = new ReplyInbox(server);
        server.createContext("/", exchange -> {
            try (exchange; InputStream body = exchange.getRequestBody()) {
                String edi = new String(body.readAllBytes(), StandardCharsets.UTF_8);
                inbox.replies.add(new Reply(exchange.getRequestURI().getPath(), edi));
                exchange.sendResponseHeaders(200, -1);
            }
        });
        server.start();
        return inbox;
    }

    /** Waits for the given number of replies, in the order they arrive. */
    public List<Reply> take(int count, Duration timeout) throws InterruptedException {
        long deadline = System.nanoTime() + timeout.toNanos();
        List<Reply> taken = new ArrayList<>();
        while (taken.size() < count) {
            Reply reply = replies.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);
            if (reply == null) {
                throw new IllegalStateException("Expected " + count + " replies within " + timeout
                        + ", got " + taken.size());
            }
            taken.add(reply);
        }
        return taken;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
