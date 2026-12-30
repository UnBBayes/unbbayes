-- Copies of gallery models (#1339): which version a network was copied from, such as asia@1, and when such a copy was
-- last handed back to its owner, which starts a guest's days again. Both go with the network. Only columns are added,
-- so the version before this one runs on the new schema.
ALTER TABLE network ADD COLUMN from_gallery TEXT;
ALTER TABLE network ADD COLUMN kept_from TIMESTAMPTZ;
CREATE INDEX network_from_gallery ON network (from_gallery) WHERE from_gallery IS NOT NULL;
