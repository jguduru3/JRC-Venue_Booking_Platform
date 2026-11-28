-- Who created a date block, by stable identity (JWT subject), so a manager can remove only their own blocks.
-- created_by stays as the display name. Existing rows have no subject: only an owner can remove them.
ALTER TABLE date_blocks ADD COLUMN created_by_sub varchar(200);
