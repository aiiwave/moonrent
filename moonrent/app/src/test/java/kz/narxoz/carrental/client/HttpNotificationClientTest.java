package kz.narxoz.carrental.client;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import kz.narxoz.carrental.domain.DownstreamRejected;
import kz.narxoz.carrental.domain.DownstreamUnavailable;
import kz.narxoz.carrental.domain.RentalStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.web.client.RestClient;

class HttpNotificationClientTest {

    private final AtomicInteger hits = new AtomicInteger();
    private final AtomicReference<String> seenCorrelation = new AtomicReference<>();
    private final UUID id = UUID.randomUUID();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        MDC.clear();
        if (server != null) {
            server.stop(0);
        }
    }

    private HttpServer start(int status, long sleepMillis) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(HttpNotificationClient.NOTIFICATIONS_PATH, exchange -> {
            hits.incrementAndGet();
            seenCorrelation.set(exchange.getRequestHeaders().getFirst("X-Correlation-Id"));
            exchange.getRequestBody().readAllBytes();
            try {
                if (sleepMillis > 0) {
                    Thread.sleep(sleepMillis);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            try {
                exchange.sendResponseHeaders(status, -1);
            } catch (IOException clientGaveUp) {

            }
            exchange.close();
        });
        server.start();
        return server;
    }

    private HttpNotificationClient clientFor(int port, Duration timeout) {
        var props = new DownstreamProperties("http://127.0.0.1:" + port, timeout);
        return new HttpNotificationClient(HttpNotificationClient.restClient(RestClient.builder(), props));
    }

    @Test
    void slowAnswerGivesUpAtTheTimeoutAndIsUnavailable() throws Exception {
        start(204, 1000);
        HttpNotificationClient client = clientFor(server.getAddress().getPort(), Duration.ofMillis(200));
        long started = System.nanoTime();
        assertThrows(DownstreamUnavailable.class, () -> client.statusChanged(id, RentalStatus.APPROVED));
        long tookMillis = Duration.ofNanos(System.nanoTime() - started).toMillis();
        assertTrue(tookMillis < 900, "gave up after " + tookMillis + " ms, the server sleeps 1000 ms");
        assertEquals(1, hits.get(), "the POST is attempted once");
    }

    @Test
    void answer503IsUnavailableAndTheRequestCountIsOne() throws Exception {
        start(503, 0);
        HttpNotificationClient client = clientFor(server.getAddress().getPort(), Duration.ofSeconds(2));
        assertThrows(DownstreamUnavailable.class, () -> client.statusChanged(id, RentalStatus.APPROVED));
        assertEquals(1, hits.get());
    }

    @Test
    void answer429IsUnavailable() throws Exception {
        start(429, 0);
        HttpNotificationClient client = clientFor(server.getAddress().getPort(), Duration.ofSeconds(2));
        assertThrows(DownstreamUnavailable.class, () -> client.statusChanged(id, RentalStatus.APPROVED));
        assertEquals(1, hits.get());
    }

    @Test
    void answer400IsRejectedAndTheRequestCountIsOne() throws Exception {
        start(400, 0);
        HttpNotificationClient client = clientFor(server.getAddress().getPort(), Duration.ofSeconds(2));
        assertThrows(DownstreamRejected.class, () -> client.statusChanged(id, RentalStatus.APPROVED));
        assertEquals(1, hits.get());
    }

    @Test
    void answer2xxInTimeThrowsNothing() throws Exception {
        start(204, 0);
        HttpNotificationClient client = clientFor(server.getAddress().getPort(), Duration.ofSeconds(2));
        assertDoesNotThrow(() -> client.statusChanged(id, RentalStatus.APPROVED));
        assertEquals(1, hits.get());
    }

    @Test
    void connectionRefusedIsUnavailable() throws Exception {
        int closedPort;
        try (ServerSocket socket = new ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))) {
            closedPort = socket.getLocalPort();
        }
        HttpNotificationClient client = clientFor(closedPort, Duration.ofSeconds(2));
        assertThrows(DownstreamUnavailable.class, () -> client.statusChanged(id, RentalStatus.APPROVED));
    }

    @Test
    void theCorrelationIdFromMdcIsSentOnThePost() throws Exception {
        start(204, 0);
        HttpNotificationClient client = clientFor(server.getAddress().getPort(), Duration.ofSeconds(2));
        MDC.put("correlationId", "car-4421");
        client.statusChanged(id, RentalStatus.APPROVED);
        assertEquals("car-4421", seenCorrelation.get());
    }

    @Test
    void statusMappingMatchesTheReadmeTable() {
        assertTrue(HttpNotificationClient.map(429) instanceof DownstreamUnavailable);
        assertTrue(HttpNotificationClient.map(500) instanceof DownstreamUnavailable);
        assertTrue(HttpNotificationClient.map(503) instanceof DownstreamUnavailable);
        assertTrue(HttpNotificationClient.map(504) instanceof DownstreamUnavailable);
        assertTrue(HttpNotificationClient.map(400) instanceof DownstreamRejected);
        assertTrue(HttpNotificationClient.map(401) instanceof DownstreamRejected);
        assertTrue(HttpNotificationClient.map(404) instanceof DownstreamRejected);
        assertTrue(HttpNotificationClient.map(409) instanceof DownstreamRejected);
    }
}
