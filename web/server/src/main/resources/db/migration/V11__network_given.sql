-- A network that its owner handed over when they deleted their account (#3825): when, until the new owner has seen it.
ALTER TABLE network ADD COLUMN given_at TIMESTAMPTZ;
