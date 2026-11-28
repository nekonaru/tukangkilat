-- V20: quality indexes.
CREATE INDEX IF NOT EXISTS idx_quality_tech ON quality_scores (technician_id, created_at);
CREATE INDEX IF NOT EXISTS idx_weekly_start ON weekly_reports (week_start);
