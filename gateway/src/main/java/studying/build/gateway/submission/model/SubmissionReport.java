package studying.build.gateway.submission.model;

import java.time.Instant;
import java.util.List;
import studying.build.contracts.model.BuildResult;

public record SubmissionReport(Submission submission, Status status, Boolean successful, Instant analyzedAt,
                               List<String> log) {
    public enum Status { PENDING, PASSED, FAILED }

    public static SubmissionReport from(Submission submission, BuildResult result) {
        if (result == null) {
            return new SubmissionReport(submission, Status.PENDING, null, null, List.of());
        }
        Status status = result.successful() ? Status.PASSED : Status.FAILED;
        return new SubmissionReport(submission, status, result.successful(), result.analyzedAt(), result.log());
    }
}
