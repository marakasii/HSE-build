--liquibase formatted sql
--changeset vyshebuild:1
CREATE TABLE submissions (
    id UUID PRIMARY KEY,
    assignment_id VARCHAR(80) NOT NULL,
    student VARCHAR(120) NOT NULL,
    filename VARCHAR(180) NOT NULL,
    size_bytes BIGINT NOT NULL CHECK (size_bytes BETWEEN 0 AND 5242880),
    submitted_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX submissions_by_assignment ON submissions (assignment_id, submitted_at DESC, id);
