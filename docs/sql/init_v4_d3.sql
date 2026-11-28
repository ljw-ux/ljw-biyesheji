-- D3 日记随笔：按需求定稿重建 diary（旧为实验遗留表）
USE life_manager;

DROP TABLE IF EXISTS diary;
CREATE TABLE diary (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT NOT NULL,
  title        VARCHAR(100) NOT NULL,
  content_html MEDIUMTEXT NOT NULL COMMENT '富文本HTML',
  content_text TEXT COMMENT '纯文本（关键词检索用）',
  created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at   DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_diary_user (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='日记随笔';
