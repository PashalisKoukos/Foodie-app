package gr.dit.hua.Foodie.core.port.impl;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import gr.dit.hua.Foodie.config.RestApiClientConfig;
import gr.dit.hua.Foodie.core.port.dto.CourierDeliveryRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Exercises the Courier adapter over real loopback HTTP connections.
 * The local server simulates remote faults without contacting a provider or
 * changing any application data. A latch keeps slow responses deterministic.
 */
class CourierHttpFailureTest {
    private HttpServer server;
    private ExecutorService workers;
    private CourierPortImpl courier;
    private final AtomicInteger requests = new AtomicInteger();
    private final CountDownLatch releaseSlowResponses = new CountDownLatch(1);

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        workers = Executors.newCachedThreadPool();
        server.setExecutor(workers);
        server.start();
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        // Use the application's HTTP factory with a short, controlled read timeout.
        courier = new CourierPortImpl(new RestApiClientConfig().restTemplate(1000, 150),
                baseUrl, "test-user", "test-password");
    }

    @AfterEach
    void stopServer() {
        releaseSlowResponses.countDown();
        if (server != null) server.stop(0);
        if (workers != null) workers.shutdownNow();
    }

    private CourierDeliveryRequest delivery() {
        return new CourierDeliveryRequest("foodie-order-1", 1L, "Pickup", "Dropoff",
                "+306900000001", "http://localhost/callback");
    }

    /**
     * A server that accepts the POST but never sends response headers causes
     * a real read timeout. The client must stop after three attempts even
     * though the remote operation could already have taken effect.
     */
    @Test
    @Timeout(10)
    void slowResponseStopsAfterBoundedRetries() {
        server.createContext("/api/v1/deliveries", exchange -> {
            requests.incrementAndGet();
            try {
                releaseSlowResponses.await(8, TimeUnit.SECONDS);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } finally {
                exchange.close();
            }
        });

        assertThrows(ResourceAccessException.class, () -> courier.requestDelivery(delivery()));
        assertEquals(3, requests.get());
    }

    /**
     * An explicit HTTP 503 is surfaced to the caller. The POST timeout-only
     * retry policy must not silently repeat a request after this response.
     */
    @Test
    void serverErrorDoesNotRepeatPost() {
        server.createContext("/api/v1/deliveries", exchange -> {
            requests.incrementAndGet();
            respond(exchange, 503, "unavailable");
        });

        assertThrows(HttpServerErrorException.class, () -> courier.requestDelivery(delivery()));
        assertEquals(1, requests.get());
    }

    /**
     * A successful status with malformed JSON is a contract failure. The
     * client must surface the decoding error without creating another delivery.
     */
    @Test
    void malformedResponseDoesNotRepeatPost() {
        server.createContext("/api/v1/deliveries", exchange -> {
            requests.incrementAndGet();
            respond(exchange, 200, "{invalid-json");
        });

        assertThrows(RestClientException.class, () -> courier.requestDelivery(delivery()));
        assertEquals(1, requests.get());
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var output = exchange.getResponseBody()) {
            output.write(bytes);
        } finally {
            exchange.close();
        }
    }
}
