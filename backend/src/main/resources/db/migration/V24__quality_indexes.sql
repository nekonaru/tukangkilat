-- V24: final quality indexes.
CREATE INDEX IF NOT EXISTS idx_ledger_code_created ON ledger_entries (code, created_at);
CREATE INDEX IF NOT EXISTS idx_group_buy_status ON group_buys (status, created_at);
CREATE INDEX IF NOT EXISTS idx_direct_pinned ON direct_messages (pinned, created_at);
