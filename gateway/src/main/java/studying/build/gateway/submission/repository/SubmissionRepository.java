package studying.build.gateway.submission.repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import studying.build.gateway.submission.model.Submission;

@Repository
public class SubmissionRepository {
    private static final RowMapper<Submission> ROW = (rs, row) -> new Submission(
            rs.getObject("id", UUID.class), rs.getString("assignment_id"), rs.getString("student"),
            rs.getString("filename"), rs.getLong("size_bytes"),
            rs.getObject("submitted_at", OffsetDateTime.class).toInstant());

    private final JdbcTemplate jdbc;

    public SubmissionRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Submission save(UUID id, String assignmentId, String student, String filename, long size) {
        return jdbc.queryForObject("""
                INSERT INTO submissions (id, assignment_id, student, filename, size_bytes, submitted_at)
                VALUES (?, ?, ?, ?, ?, CURRENT_TIMESTAMP)
                RETURNING *
                """, ROW, id, assignmentId, student, filename, size);
    }

    public Optional<Submission> find(UUID id) {
        return jdbc.query("SELECT * FROM submissions WHERE id = ?", ROW, id).stream().findFirst();
    }

    public List<Submission> findByAssignment(String assignmentId) {
        return jdbc.query("""
                SELECT * FROM submissions WHERE assignment_id = ? ORDER BY submitted_at DESC, id
                """, ROW, assignmentId);
    }
}
