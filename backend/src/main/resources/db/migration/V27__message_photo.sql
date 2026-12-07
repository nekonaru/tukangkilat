-- V27: photo attachment for order chat messages.
ALTER TABLE messages ADD COLUMN IF NOT EXISTS photo_url VARCHAR(512);
