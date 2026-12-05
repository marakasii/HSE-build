--liquibase formatted sql
--changeset vyshebuild:1
CREATE TABLE build_reports (
    submission_id UUID PRIMARY KEY,
    assignment_id VARCHAR(80) NOT NULL,
    successful BOOLEAN NOT NULL,
    log TEXT NOT NULL,
    analyzed_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX build_reports_by_assignment ON build_reports (assignment_id);
