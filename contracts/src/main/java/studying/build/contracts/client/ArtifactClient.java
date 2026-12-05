package studying.build.contracts.client;

import java.time.Duration;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import studying.build.contracts.model.ArtifactLimits;

public class ArtifactClient {
    private static final String ARTIFACT_PATH = "/internal/artifacts/{id}";
    private final ServiceClient store;

    public ArtifactClient(RestClient.Builder builder, String storeUrl) {
        this.store = new ServiceClient(builder, "store", storeUrl, Duration.ofSeconds(5));
    }

    public void save(UUID id, byte[] bytes) {
        var response = store.call(() -> store.rest().put().uri(ARTIFACT_PATH, id)
                .contentType(MediaType.APPLICATION_OCTET_STREAM).body(bytes)
                .retrieve().toBodilessEntity());
        if (response.getStatusCode() != HttpStatus.CREATED) {
            throw store.badResponse();
        }
    }

    public byte[] load(UUID id) {
        return store.call(() -> store.rest().get().uri(ARTIFACT_PATH, id).exchange((request, response) -> {
            if (response.getStatusCode().isError()) {
                throw response.createException();
            }
            long length = response.getHeaders().getContentLength();
            if (response.getStatusCode() != HttpStatus.OK || length > ArtifactLimits.MAX_BYTES
                    || !MediaType.APPLICATION_OCTET_STREAM.equalsTypeAndSubtype(response.getHeaders().getContentType())) {
                throw store.badResponse();
            }
            byte[] bytes = response.getBody().readNBytes(ArtifactLimits.MAX_BYTES + 1);
            if (bytes.length > ArtifactLimits.MAX_BYTES || (length >= 0 && length != bytes.length)) {
                throw store.badResponse();
            }
            return bytes;
        }));
    }
}
