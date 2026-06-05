ALTER TABLE t_room
  ADD COLUMN join_password_hash VARCHAR(120) NULL COMMENT 'Private room join password hash (BCrypt)';
