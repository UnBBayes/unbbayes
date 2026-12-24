-- Accounts (login ADR docs/design/web-login.md §3, #1347). Used only with unbbayes.web.auth.mode=on.
-- No e-mail, no avatar and no provider token is stored: a name to show, and the provider's id for the person.
CREATE TABLE users (
	id UUID PRIMARY KEY,
	display_name TEXT NOT NULL,
	created_at TIMESTAMPTZ NOT NULL,
	last_seen_at TIMESTAMPTZ NOT NULL,
	deleted_at TIMESTAMPTZ,
	-- granted by the operator only (ADR §5a); nothing in the server sets it yet
	gallery_maintainer BOOLEAN NOT NULL DEFAULT FALSE
);

-- one row per provider account; an account may have several (linking)
CREATE TABLE identities (
	provider TEXT NOT NULL,
	subject TEXT NOT NULL,
	user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
	created_at TIMESTAMPTZ NOT NULL,
	PRIMARY KEY (provider, subject)
);
CREATE INDEX identities_user_id ON identities (user_id);
