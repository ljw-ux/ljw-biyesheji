-- D1 基础设施增量：通知中心 / 文件 / 周报 / 提醒规则
USE life_manager;

CREATE TABLE IF NOT EXISTS notification (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  type       VARCHAR(30) NOT NULL COMMENT 'schedule_due/budget_over/health_rule/butler_patrol/weekly_report',
  title      VARCHAR(100) NOT NULL,
  content    VARCHAR(500),
  source     VARCHAR(10) DEFAULT 'system' COMMENT 'system规则触发/butler管家生成',
  is_read    TINYINT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_read (user_id, is_read)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内通知';

CREATE TABLE IF NOT EXISTS `file` (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT NOT NULL,
  filename     VARCHAR(255) NOT NULL COMMENT '原始文件名',
  path         VARCHAR(255) NOT NULL COMMENT '磁盘相对路径',
  content_type VARCHAR(100),
  size         BIGINT,
  biz_type     VARCHAR(20) NOT NULL COMMENT 'avatar/diary/kb',
  created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_biz (user_id, biz_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件元信息（磁盘存储）';

CREATE TABLE IF NOT EXISTS weekly_report (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  week_start DATE NOT NULL COMMENT '周一日期',
  content    TEXT NOT NULL,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_week (user_id, week_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI健康周报';

CREATE TABLE IF NOT EXISTS reminder_rule (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  type       VARCHAR(20) NOT NULL COMMENT 'budget/health/custom',
  config     JSON COMMENT '阈值/时间/文案配置',
  enabled    TINYINT DEFAULT 1,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_type (user_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='提醒规则（设置页/管家创建）';
