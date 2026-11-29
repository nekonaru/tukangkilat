-- V21: chat encryption, pinned messages, templates and delivery status.
ALTER TABLE direct_messages ADD COLUMN IF NOT EXISTS pinned BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE direct_messages ADD COLUMN IF NOT EXISTS cipher VARCHAR(16) NOT NULL DEFAULT '';
ALTER TABLE direct_messages ADD COLUMN IF NOT EXISTS delivered BOOLEAN NOT NULL DEFAULT TRUE;

CREATE INDEX IF NOT EXISTS idx_direct_messages_peer ON direct_messages (consumer_id, technician_id, created_at);
CREATE INDEX IF NOT EXISTS idx_chat_keys_user ON chat_keys (user_id, active);
