-- When a deleted network was last restored (#1348). A guest's network is deleted some days after its last edit; restoring
-- it starts those days again, or the next clean-up would delete it at once. Null: never restored.
ALTER TABLE network ADD COLUMN restored_at TIMESTAMPTZ;
