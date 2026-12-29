-- Class mode (#3888): while this is on, nobody but the network's owner can change it, whatever their link or role says. Links
-- and roles stay as they are, so switching it off gives back exactly what everybody had. An older server doesn't know the column:
-- it leaves it alone, and lets editors edit as before.
ALTER TABLE network ADD COLUMN only_owner_edits BOOLEAN NOT NULL DEFAULT false;
