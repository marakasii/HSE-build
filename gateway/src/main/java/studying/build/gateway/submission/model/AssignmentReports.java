package studying.build.gateway.submission.model;

import java.util.List;

public record AssignmentReports(String assignmentId, Summary summary, List<SubmissionReport> reports) {
    public record Summary(int total, long passed, long failed, long pending) {}
}
