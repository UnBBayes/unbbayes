-- Accounts that keep access to somebody else's private network: they opened one of its share links and chose Join (login
-- ADR docs/design/web-login.md §3 and §5, #1349). Revoking the link does not end this; only the owner removing them does.
CREATE TABLE network_members (
	-- purging a network purges its members; deleting it keeps them, since it can be restored
	network_id TEXT NOT NULL REFERENCES network (id) ON DELETE CASCADE,
	user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
	role TEXT NOT NULL CHECK (role IN ('viewer', 'editor')),
	-- who made the link they joined by
	added_by UUID REFERENCES users (id) ON DELETE SET NULL,
	added_at TIMESTAMPTZ NOT NULL,
	PRIMARY KEY (network_id, user_id)
);
-- "Shared with me"
CREATE INDEX network_members_user_id ON network_members (user_id);
