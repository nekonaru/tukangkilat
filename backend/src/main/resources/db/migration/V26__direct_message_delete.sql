-- V26: allow a sender to remove a direct message and clear a conversation.
ALTER TABLE direct_messages ADD COLUMN IF NOT EXISTS deleted BOOLEAN DEFAULT FALSE;
