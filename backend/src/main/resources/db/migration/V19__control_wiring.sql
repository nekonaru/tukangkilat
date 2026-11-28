-- V19: control wiring indexes.
CREATE INDEX IF NOT EXISTS idx_flags_role ON feature_flags (target_role, enabled);
CREATE INDEX IF NOT EXISTS idx_ratelimit_code ON rate_limits (code, enabled);
CREATE INDEX IF NOT EXISTS idx_sos_status ON sos_alerts (status, created_at);
