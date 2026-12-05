package studying.build.gateway.submission.client;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClient;
import studying.build.contracts.client.ArtifactClient;
import studying.build.contracts.http.ApiException;
import studying.build.contracts.model.ArtifactLimits;

class ServiceResponsesTest {
    private static final UUID ID = UUID.randomUUID();
    private HttpServer server;
    private BuildClient analyze;
    private ArtifactClient store;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        String url = "http://127.0.0.1:" + server.getAddress().getPort();
        analyze = new BuildClient(RestClient.builder(), url);
        store = new ArtifactClient(RestClient.builder(), url);
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private void respond(int status, String type, byte[] body) {
        server.createContext("/", exchange -> {
            try (exchange) {
                exchange.getResponseHeaders().set("Content-Type", type);
                // Zero selects chunked transfer, so the client must enforce its own byte limit.
                exchange.sendResponseHeaders(status, body.length == 0 ? -1 : 0);
                if (body.length > 0) {
                    exchange.getResponseBody().write(body);
                }
            }
        });
    }

    @Test
    void noContentMeansReportIsPending() {
        respond(204, "application/json", new byte[0]);
        assertNull(analyze.find(ID));
    }

    @Test
    void missingReportInSuccessResponseIsUpstreamError() {
        respond(200, "application/json", new byte[0]);
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(ApiException.class, () -> analyze.find(ID)).status());
    }

    @Test
    void acceptsEmptyArtifact() {
        respond(200, "application/octet-stream", new byte[0]);
        assertArrayEquals(new byte[0], store.load(ID));
    }

    @Test
    void rejectsOversizeChunkedArtifact() {
        respond(200, "application/octet-stream", new byte[ArtifactLimits.MAX_BYTES + 1]);
        assertEquals(HttpStatus.BAD_GATEWAY, assertThrows(ApiException.class, () -> store.load(ID)).status());
    }
}
