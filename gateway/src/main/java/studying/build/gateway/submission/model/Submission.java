package studying.build.gateway.submission.model;

import java.time.Instant;
import java.util.UUID;

public record Submission(UUID id, String assignmentId, String student, String filename, long sizeBytes,
                         Instant submittedAt) {}
