-- Personal access tokens (login ADR docs/design/web-login.md §6, #1352): a script acts as an account with one.
-- A token is ubb_pat_<id>_<secret>. The id is not a secret; of the secret only its SHA-256 in hex is kept.
CREATE TABLE api_tokens (
	id TEXT PRIMARY KEY,
	user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
	name TEXT NOT NULL,
	secret_hash TEXT NOT NULL,
	scopes TEXT[] NOT NULL CHECK (cardinality(scopes) > 0 AND scopes <@ ARRAY['read', 'write', 'mcp']),
	created_at TIMESTAMPTZ NOT NULL,
	-- written at most once an hour
	last_used_at TIMESTAMPTZ,
	expires_at TIMESTAMPTZ NOT NULL,
	revoked_at TIMESTAMPTZ
);
CREATE INDEX api_tokens_user_id ON api_tokens (user_id);
