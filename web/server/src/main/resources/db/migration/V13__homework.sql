-- Networks given as homework (#3892, design docs/design/web-homework.md §2). The network is kept here as it was when it
-- was given, so that later changes to it, or deleting it, change nothing for the students.
CREATE TABLE homework (
	id UUID PRIMARY KEY,
	-- an account is soft-deleted, so AccountDeletion deletes these rows itself
	owner_user_id UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
	-- what follows # in the link. Kept readable, unlike a share link's: the teacher can copy the link again, and it only
	-- lets somebody start a copy
	code TEXT NOT NULL UNIQUE,
	title TEXT NOT NULL,
	task TEXT NOT NULL,
	-- what students read, also without an account
	teacher_name TEXT NOT NULL,
	-- the last day, and the teacher's time zone: it ends at the end of that day there
	due DATE NOT NULL,
	time_zone TEXT NOT NULL,
	ends_at TIMESTAMPTZ NOT NULL,
	given_at TIMESTAMPTZ NOT NULL,
	network_name TEXT NOT NULL,
	-- the gallery model it came from, as id@version; null for any other
	from_gallery TEXT,
	-- the network without its evidence: a snapshot, with the sources of its table numbers (NetworkService.given)
	content BYTEA NOT NULL
);
-- the teacher's list
CREATE INDEX homework_owner_user_id ON homework (owner_user_id);
