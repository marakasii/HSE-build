package studying.build.analyze.report.controller;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import studying.build.analyze.report.services.BuildService;
import studying.build.contracts.model.BuildRequest;
import studying.build.contracts.model.BuildResult;

@RestController
@RequestMapping("/internal")
public class BuildController {
    private final BuildService builds;

    public BuildController(BuildService builds) {
        this.builds = builds;
    }

    @PutMapping("/reports/{id}")
    public BuildResult run(@PathVariable UUID id, @RequestBody BuildRequest request) throws IOException {
        return builds.run(id, request);
    }

    @GetMapping("/reports/{id}")
    public ResponseEntity<BuildResult> report(@PathVariable UUID id) {
        return builds.find(id).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.noContent().build());
    }

    @GetMapping("/assignments/{assignmentId}/reports")
    public List<BuildResult> assignmentReports(@PathVariable String assignmentId) {
        return builds.findByAssignment(assignmentId);
    }
}
