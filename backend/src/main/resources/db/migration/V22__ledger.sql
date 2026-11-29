-- V22: complete ledger coverage and reconciliation.
ALTER TABLE ledger_entries ADD COLUMN IF NOT EXISTS wallet_tx_id BIGINT;
CREATE INDEX IF NOT EXISTS idx_ledger_account ON ledger_entries (account, created_at);
CREATE INDEX IF NOT EXISTS idx_ledger_reference ON ledger_entries (reference);
CREATE INDEX IF NOT EXISTS idx_withdrawal_tech ON withdrawals (technician_id, created_at);
