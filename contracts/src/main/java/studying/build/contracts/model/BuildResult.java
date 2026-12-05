package studying.build.contracts.model;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BuildResult(UUID submissionId, Boolean successful, List<String> log, Instant analyzedAt) {}
