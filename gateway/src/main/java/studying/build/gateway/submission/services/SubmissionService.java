package studying.build.gateway.submission.services;

import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import studying.build.contracts.client.ArtifactClient;
import studying.build.contracts.http.ApiException;
import studying.build.contracts.model.ArtifactLimits;
import studying.build.contracts.model.BuildResult;
import studying.build.contracts.model.BuildRequest;
import studying.build.gateway.submission.client.BuildClient;
import studying.build.gateway.submission.model.AssignmentReports;
import studying.build.gateway.submission.model.Submission;
import studying.build.gateway.submission.model.SubmissionReport;
import studying.build.gateway.submission.repository.SubmissionRepository;

@Service
public class SubmissionService {
    private final SubmissionRepository submissions;
    private final ArtifactClient artifacts;
    private final BuildClient builds;

    public SubmissionService(SubmissionRepository submissions, BuildClient builds,
                             RestClient.Builder builder, @Value("${app.store-url}") String storeUrl) {
        this.submissions = submissions;
        this.builds = builds;
        this.artifacts = new ArtifactClient(builder, storeUrl);
    }

    public SubmissionReport submit(String assignmentId, String student, String filename, byte[] bytes) {
        validateAssignment(assignmentId);
        student = student.strip();
        validateText(student, 120, "Укажите имя или идентификатор студента длиной до 120 символов.");

        // A multipart sender may include its own path. Store only the basename as metadata.
        filename = filename == null ? "" : filename.replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1).strip();
        if (!BuildRequest.isValidFilename(filename)) {
            throw badInput("Укажите допустимое имя файла.");
        }
        if (bytes.length > ArtifactLimits.MAX_BYTES) {
            throw new ApiException(HttpStatus.CONTENT_TOO_LARGE, "FILE_TOO_LARGE", "Максимальный размер файла — 5 МиБ.", "gateway");
        }

        UUID id = UUID.randomUUID();
        artifacts.save(id, bytes);
        Submission submission = submissions.save(id, assignmentId, student, filename, bytes.length);
        return runBuild(submission);
    }

    public SubmissionReport runAnalysis(UUID id) {
        return runBuild(getSubmission(id));
    }

    public SubmissionReport report(UUID id) {
        Submission submission = getSubmission(id);
        try {
            return SubmissionReport.from(submission, builds.find(id));
        } catch (ApiException exception) {
            throw exception.forSubmission(id);
        }
    }

    public AssignmentReports assignmentReports(String assignmentId) {
        validateAssignment(assignmentId);
        var entries = submissions.findByAssignment(assignmentId);
        Map<UUID, BuildResult> results = entries.isEmpty() ? Map.of() : builds.findByAssignment(assignmentId)
                .stream().collect(Collectors.toMap(BuildResult::submissionId, Function.identity()));
        var reports = entries.stream().map(entry -> SubmissionReport.from(entry, results.get(entry.id()))).toList();
        long passed = reports.stream().filter(report -> report.status() == SubmissionReport.Status.PASSED).count();
        long failed = reports.stream().filter(report -> report.status() == SubmissionReport.Status.FAILED).count();
        return new AssignmentReports(assignmentId,
                new AssignmentReports.Summary(reports.size(), passed, failed, reports.size() - passed - failed), reports);
    }

    public ArtifactDownload download(UUID id) {
        Submission submission = getSubmission(id);
        try {
            return new ArtifactDownload(submission.filename(), artifacts.load(id));
        } catch (ApiException exception) {
            throw exception.forSubmission(id);
        }
    }

    private SubmissionReport runBuild(Submission submission) {
        try {
            return SubmissionReport.from(submission, builds.run(submission));
        } catch (ApiException exception) {
            throw exception.forSubmission(submission.id());
        }
    }

    private Submission getSubmission(UUID id) {
        return submissions.find(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "SUBMISSION_NOT_FOUND",
                "Сдача с таким идентификатором не найдена.", "gateway"));
    }

    private void validateAssignment(String assignmentId) {
        if (!BuildRequest.isValidAssignmentId(assignmentId)) {
            throw badInput("ID задания должен начинаться с буквы или цифры и содержать до 80 символов. "
                    + "Допустимы буквы, цифры, точка, дефис и подчёркивание.");
        }
    }

    private void validateText(String value, int maxLength, String message) {
        if (value.isBlank() || value.length() > maxLength || value.codePoints().anyMatch(Character::isISOControl)) {
            throw badInput(message);
        }
    }

    private ApiException badInput(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message, "gateway");
    }

    public record ArtifactDownload(String filename, byte[] bytes) {}
}
