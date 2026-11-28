-- V17: connect existing commerce features into the real order and payout flow.
ALTER TABLE orders ADD COLUMN IF NOT EXISTS commission_rate INT NOT NULL DEFAULT 15;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS flash_sale_id BIGINT REFERENCES flash_sales (id);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS pricing_snapshot TEXT NOT NULL DEFAULT '';
ALTER TABLE wallet_transactions ADD COLUMN IF NOT EXISTS ledger_id BIGINT;

CREATE INDEX IF NOT EXISTS idx_flash_sales_active ON flash_sales (is_active, ends_at);
CREATE INDEX IF NOT EXISTS idx_ledger_created ON ledger_entries (created_at);
CREATE UNIQUE INDEX IF NOT EXISTS idx_ledger_code ON ledger_entries (code);
CREATE INDEX IF NOT EXISTS idx_wallet_tx_ledger ON wallet_transactions (ledger_id);
CREATE INDEX IF NOT EXISTS idx_price_alerts_target ON price_alerts (consumer_id, triggered);
CREATE INDEX IF NOT EXISTS idx_commission_active ON commission_rules (is_active, priority);
