-- V29: signature data URLs are base64 PNGs far longer than 512 chars; store as TEXT.
ALTER TABLE signatures ALTER COLUMN data_url TYPE TEXT;
