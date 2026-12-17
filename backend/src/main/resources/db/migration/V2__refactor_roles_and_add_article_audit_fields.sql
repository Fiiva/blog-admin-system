-- V2: 角色重構（EDITOR -> USER）並新增文章最後編輯時間（last_edited_at）與下架審核（TAKEDOWN / takedown_at）

ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
UPDATE users SET role = 'USER' WHERE role = 'EDITOR';
ALTER TABLE users ADD CONSTRAINT users_role_check CHECK (role IN ('ADMIN', 'USER'));

ALTER TABLE articles DROP CONSTRAINT IF EXISTS articles_status_check;
ALTER TABLE articles ADD CONSTRAINT articles_status_check CHECK (status IN ('DRAFT', 'PUBLISHED', 'TAKEDOWN'));

ALTER TABLE articles ADD COLUMN IF NOT EXISTS last_edited_at TIMESTAMP;
ALTER TABLE articles ADD COLUMN IF NOT EXISTS takedown_at TIMESTAMP;
