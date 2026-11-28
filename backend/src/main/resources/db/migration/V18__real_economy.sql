-- V18: real economy and field operations wiring for existing features.
ALTER TABLE checkins ADD COLUMN IF NOT EXISTS photo_url VARCHAR(512) NOT NULL DEFAULT '';
ALTER TABLE tips ADD COLUMN IF NOT EXISTS ledger_id BIGINT;
ALTER TABLE referrals ADD COLUMN IF NOT EXISTS level INT NOT NULL DEFAULT 1;
ALTER TABLE job_materials ADD COLUMN IF NOT EXISTS included_in_payout BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX IF NOT EXISTS idx_wallet_tx_type ON wallet_transactions (user_id, type, created_at);
CREATE INDEX IF NOT EXISTS idx_referrals_level ON referrals (level, status);
CREATE INDEX IF NOT EXISTS idx_work_permit_order ON work_permits (order_id);
