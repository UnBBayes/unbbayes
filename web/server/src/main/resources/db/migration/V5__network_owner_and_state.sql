-- Who a network belongs to (login ADR docs/design/web-login.md §3, #1349). Every network that exists when this
-- runs is 'legacy': whoever has its id may open and edit it, as before accounts. The default stays 'legacy', so an
-- older server still running during a deploy can go on inserting rows.
ALTER TABLE network ADD COLUMN state TEXT NOT NULL DEFAULT 'legacy'
	CHECK (state IN ('legacy', 'guest', 'private'));
-- no ON DELETE: an account cannot be purged while it still owns networks
ALTER TABLE network ADD COLUMN owner_user_id UUID REFERENCES users (id);
-- the SHA-256 of the guest's cookie, in hex like owner_hash; never the cookie
ALTER TABLE network ADD COLUMN owner_guest TEXT;
-- a guest network may have no principal at all: only its owner token opens it then
ALTER TABLE network ADD CONSTRAINT network_owner_fits_state CHECK (
	(state = 'legacy' AND owner_user_id IS NULL AND owner_guest IS NULL)
	OR (state = 'guest' AND owner_user_id IS NULL)
	OR (state = 'private' AND owner_user_id IS NOT NULL AND owner_guest IS NULL));
CREATE INDEX network_owner_user_id ON network (owner_user_id) WHERE owner_user_id IS NOT NULL;
CREATE INDEX network_owner_guest ON network (owner_guest) WHERE owner_guest IS NOT NULL;
