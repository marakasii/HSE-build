package studying.build.analyze.report.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import studying.build.analyze.report.model.AnalysisOutcome;
import studying.build.contracts.model.BuildResult;

@Repository
public class ReportRepository {
    private static final RowMapper<BuildResult> ROW = (rs, row) -> new BuildResult(
            rs.getObject("submission_id", UUID.class), rs.getBoolean("successful"),
            rs.getString("log").lines().toList(), rs.getObject("analyzed_at", OffsetDateTime.class).toInstant());

    private final JdbcTemplate jdbc;

    public ReportRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<BuildResult> find(UUID id) {
        return jdbc.query("SELECT * FROM build_reports WHERE submission_id = ?", ROW, id).stream().findFirst();
    }

    public List<BuildResult> findByAssignment(String assignmentId) {
        return jdbc.query("SELECT * FROM build_reports WHERE assignment_id = ?", ROW, assignmentId);
    }

    public BuildResult save(UUID id, String assignmentId, AnalysisOutcome outcome) {
        return jdbc.query("""
                INSERT INTO build_reports (submission_id, assignment_id, successful, log, analyzed_at)
                VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
                ON CONFLICT (submission_id) DO NOTHING
                RETURNING *
                """, ROW, id, assignmentId, outcome.successful(), String.join("\n", outcome.log()))
                .stream().findFirst().orElseGet(() -> find(id).orElseThrow());
    }
}
