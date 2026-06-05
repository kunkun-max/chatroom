-- Iteration 1: dual room mode + room theme
-- Apply on existing chat database.

ALTER TABLE t_room
    ADD COLUMN IF NOT EXISTS room_mode TINYINT NOT NULL DEFAULT 1 COMMENT '1=PLAZA,2=TREEHOLE' AFTER is_public,
    ADD COLUMN IF NOT EXISTS theme_color VARCHAR(20) NOT NULL DEFAULT '#d85b6f' COMMENT 'Theme color HEX',
    ADD COLUMN IF NOT EXISTS bg_type TINYINT NOT NULL DEFAULT 0 COMMENT '0=none,1=preset,2=custom',
    ADD COLUMN IF NOT EXISTS bg_url VARCHAR(512) NULL COMMENT 'Room background image URL',
    ADD COLUMN IF NOT EXISTS tags_json JSON NULL COMMENT 'Room tags JSON array',
    ADD COLUMN IF NOT EXISTS mode_config_json JSON NULL COMMENT 'Mode config JSON';

CREATE INDEX idx_room_mode_create_time ON t_room(room_mode, create_time DESC);
CREATE INDEX idx_room_name ON t_room(room_name);

