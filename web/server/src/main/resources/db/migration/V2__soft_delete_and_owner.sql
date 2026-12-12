-- Guarded delete (#1283): a deleted network is kept until the purge, and only the holder of its
-- owner token may delete or restore it. Only the token's SHA-256 is stored.
ALTER TABLE network ADD COLUMN deleted_at TIMESTAMPTZ;
ALTER TABLE network ADD COLUMN owner_hash TEXT;
-- the purge looks for networks deleted before a time
CREATE INDEX network_deleted_at ON network (deleted_at) WHERE deleted_at IS NOT NULL;
