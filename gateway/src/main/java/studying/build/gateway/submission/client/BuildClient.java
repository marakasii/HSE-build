package studying.build.gateway.submission.client;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import studying.build.contracts.client.ServiceClient;
import studying.build.contracts.model.BuildRequest;
import studying.build.contracts.model.BuildResult;
import studying.build.gateway.submission.model.Submission;

@Component
public class BuildClient {
    private static final String REPORT_PATH = "/internal/reports/{id}";
    private final ServiceClient analyze;

    public BuildClient(RestClient.Builder builder, @Value("${app.analyze-url}") String url) {
        analyze = new ServiceClient(builder, "analyze", url, Duration.ofSeconds(15));
    }

    public BuildResult run(Submission submission) {
        var response = analyze.call(() -> analyze.rest().put().uri(REPORT_PATH, submission.id())
                .contentType(MediaType.APPLICATION_JSON)
                .body(new BuildRequest(submission.assignmentId(), submission.filename()))
                .retrieve().toEntity(BuildResult.class));
        return checkedReport(response, submission.id());
    }

    private BuildResult checkedReport(ResponseEntity<BuildResult> response, UUID id) {
        BuildResult result = response.getBody();
        if (response.getStatusCode() != HttpStatus.OK || !isComplete(result) || !id.equals(result.submissionId())) {
            throw analyze.badResponse();
        }
        return result;
    }

    public BuildResult find(UUID id) {
        var response = analyze.call(() -> analyze.rest().get().uri(REPORT_PATH, id).retrieve().toEntity(BuildResult.class));
        if (response.getStatusCode() == HttpStatus.NO_CONTENT) {
            return null;
        }
        return checkedReport(response, id);
    }

    public List<BuildResult> findByAssignment(String assignmentId) {
        var response = analyze.call(() -> analyze.rest().get()
                .uri("/internal/assignments/{assignmentId}/reports", assignmentId).retrieve()
                .toEntity(new ParameterizedTypeReference<List<BuildResult>>() {}));
        List<BuildResult> results = response.getBody();
        if (response.getStatusCode() != HttpStatus.OK || results == null) {
            throw analyze.badResponse();
        }
        var ids = new HashSet<UUID>();
        for (BuildResult result : results) {
            if (!isComplete(result) || !ids.add(result.submissionId())) {
                throw analyze.badResponse();
            }
        }
        return results;
    }

    private boolean isComplete(BuildResult result) {
        return result != null && result.submissionId() != null && result.successful() != null
                && result.log() != null && result.analyzedAt() != null;
    }
}
