-- A student's copy of a homework (#3892, design docs/design/web-homework.md §3). The copy is a network like any other;
-- this row ties it to the homework.
CREATE TABLE homework_copy (
	network_id TEXT PRIMARY KEY REFERENCES network (id) ON DELETE CASCADE,
	-- null once the tie has ended: the teacher deleted the list, or the account
	homework_id UUID REFERENCES homework (id) ON DELETE SET NULL,
	-- as the student typed it; goes with the tie
	student_name TEXT,
	started_at TIMESTAMPTZ NOT NULL,
	-- until then a guest's copy isn't deleted for not being edited
	keep_until TIMESTAMPTZ NOT NULL
);
CREATE INDEX homework_copy_homework_id ON homework_copy (homework_id);
