package studying.build.analyze.report.services;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import studying.build.analyze.report.repository.ReportRepository;
import studying.build.contracts.client.ArtifactClient;
import studying.build.contracts.model.BuildRequest;
import studying.build.contracts.model.BuildResult;

@Service
public class BuildService {
    private final ReportRepository reports;
    private final BuildHeuristic heuristic;
    private final ArtifactClient artifacts;

    public BuildService(ReportRepository reports, BuildHeuristic heuristic,
                        RestClient.Builder builder, @Value("${app.store-url}") String storeUrl) {
        this.reports = reports;
        this.heuristic = heuristic;
        this.artifacts = new ArtifactClient(builder, storeUrl);
    }

    public BuildResult run(UUID id, BuildRequest request) throws IOException {
        Optional<BuildResult> existing = reports.find(id);
        if (existing.isPresent()) {
            return existing.get();
        }
        byte[] bytes = artifacts.load(id);
        return reports.save(id, request.assignmentId(), heuristic.inspect(request.filename(), bytes));
    }

    public Optional<BuildResult> find(UUID id) {
        return reports.find(id);
    }

    public List<BuildResult> findByAssignment(String assignmentId) {
        return reports.findByAssignment(assignmentId);
    }
}
