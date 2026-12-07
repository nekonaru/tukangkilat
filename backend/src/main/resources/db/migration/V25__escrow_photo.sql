-- V25: hold order funds until the consumer validates the finished job.
ALTER TABLE orders ADD COLUMN IF NOT EXISTS payout_status VARCHAR(24) DEFAULT 'DITAHAN';
ALTER TABLE direct_messages ADD COLUMN IF NOT EXISTS photo_url VARCHAR(512);
UPDATE orders SET payout_status = 'DILEPAS' WHERE status = 'SELESAI';
