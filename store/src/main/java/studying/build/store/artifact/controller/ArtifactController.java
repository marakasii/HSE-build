package studying.build.store.artifact.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import studying.build.contracts.http.ApiException;
import studying.build.contracts.model.ArtifactLimits;
import studying.build.store.artifact.services.ArtifactStorage;

@RestController
@RequestMapping("/internal/artifacts/{id}")
public class ArtifactController {
    private final ArtifactStorage storage;

    public ArtifactController(ArtifactStorage storage) {
        this.storage = storage;
    }

    @PutMapping(consumes = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public void save(@PathVariable UUID id, HttpServletRequest request) throws IOException {
        byte[] bytes = request.getInputStream().readNBytes(ArtifactLimits.MAX_BYTES + 1);
        if (bytes.length > ArtifactLimits.MAX_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", "Максимальный размер файла — 5 МиБ.", "store");
        }
        storage.save(id, bytes);
    }

    @GetMapping(produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public Resource load(@PathVariable UUID id) {
        return storage.load(id);
    }
}
