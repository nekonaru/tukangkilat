-- V28: composite indexes for the hottest filters.
CREATE INDEX IF NOT EXISTS idx_refresh_session ON refresh_tokens (user_id, revoked, expires_at);
CREATE INDEX IF NOT EXISTS idx_orders_consumer_created ON orders (consumer_id, created_at);
CREATE INDEX IF NOT EXISTS idx_orders_tech_updated ON orders (technician_id, updated_at);
CREATE INDEX IF NOT EXISTS idx_orders_status_updated ON orders (status, updated_at);
CREATE INDEX IF NOT EXISTS idx_messages_order_created ON messages (order_id, created_at);
CREATE INDEX IF NOT EXISTS idx_payments_order_status ON payments (order_id, status);
