package studying.build.store.artifact.services;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import studying.build.contracts.http.ApiException;

@Service
public class ArtifactStorage {
    private static final Logger log = LoggerFactory.getLogger(ArtifactStorage.class);
    private final Path directory;

    public ArtifactStorage(@Value("${app.artifact-directory}") Path directory) throws IOException {
        this.directory = Files.createDirectories(directory);
    }

    public void save(UUID id, byte[] bytes) {
        Path staged = null;
        try {
            staged = Files.createTempFile(directory, ".upload-", ".tmp");
            Files.write(staged, bytes);
            Files.createLink(file(id), staged);
        } catch (FileAlreadyExistsException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "ARTIFACT_EXISTS", "Артефакт с этим ID уже сохранён.", "store");
        } catch (IOException exception) {
            throw storageError(id, exception);
        } finally {
            if (staged != null) {
                removeStagingFile(staged);
            }
        }
    }

    public Resource load(UUID id) {
        Path path = file(id);
        try {
            Files.size(path);
            return new FileSystemResource(path);
        } catch (NoSuchFileException exception) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ARTIFACT_NOT_FOUND", "Артефакт не найден.", "store");
        } catch (IOException exception) {
            throw storageError(id, exception);
        }
    }

    private Path file(UUID id) {
        return directory.resolve(id.toString());
    }

    private void removeStagingFile(Path staged) {
        try {
            Files.deleteIfExists(staged);
        } catch (IOException exception) {
            log.warn("Could not remove staging file {}", staged, exception);
        }
    }

    private ApiException storageError(UUID id, IOException exception) {
        log.error("Filesystem operation failed for {}", id, exception);
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "STORAGE_UNAVAILABLE",
                "Хранилище артефактов недоступно.", "store");
    }
}
