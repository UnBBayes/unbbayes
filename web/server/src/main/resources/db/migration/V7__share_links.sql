-- Links that open a private network for whoever has them (login ADR docs/design/web-login.md §3 and §5, #1349).
-- The link's token is never stored, only its SHA-256 in hex, like network.owner_hash.
CREATE TABLE share_links (
	id UUID PRIMARY KEY,
	-- purging a network purges its links; deleting it keeps them, since it can be restored
	network_id TEXT NOT NULL REFERENCES network (id) ON DELETE CASCADE,
	token_hash TEXT NOT NULL UNIQUE,
	role TEXT NOT NULL CHECK (role IN ('viewer', 'editor')),
	created_by UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
	created_at TIMESTAMPTZ NOT NULL,
	expires_at TIMESTAMPTZ,
	revoked_at TIMESTAMPTZ
);
CREATE INDEX share_links_network_id ON share_links (network_id);

-- Who has opened a link: a browser by its grant cookie, or a sign-in by its session. Again only a SHA-256 in hex.
CREATE TABLE link_grants (
	id UUID PRIMARY KEY,
	share_link_id UUID NOT NULL REFERENCES share_links (id) ON DELETE CASCADE,
	holder_hash TEXT NOT NULL,
	created_at TIMESTAMPTZ NOT NULL,
	-- never after the link's own end; a link without one still has to be opened again now and then
	expires_at TIMESTAMPTZ NOT NULL,
	UNIQUE (share_link_id, holder_hash)
);
CREATE INDEX link_grants_holder_hash ON link_grants (holder_hash);
