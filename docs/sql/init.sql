-- 个人生活管理系统 初始化脚本 MySQL 8.x
CREATE DATABASE IF NOT EXISTS life_manager DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE life_manager;

CREATE TABLE IF NOT EXISTS `user` (
  id            BIGINT AUTO_INCREMENT PRIMARY KEY,
  username      VARCHAR(50)  NOT NULL UNIQUE COMMENT '登录名',
  password_hash VARCHAR(100) NOT NULL COMMENT 'BCrypt 密码摘要',
  nickname      VARCHAR(50)  COMMENT '昵称',
  email         VARCHAR(100) COMMENT '邮箱',
  avatar        VARCHAR(255) COMMENT '头像URL',
  privacy_settings JSON     COMMENT '隐私设置',
  created_at    DATETIME DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户';

CREATE TABLE IF NOT EXISTS schedule (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id        BIGINT NOT NULL,
  title          VARCHAR(100) NOT NULL,
  description    VARCHAR(500),
  start_time     DATETIME NOT NULL,
  end_time       DATETIME,
  remind_minutes INT DEFAULT 15 COMMENT '提前提醒分钟数',
  status         TINYINT DEFAULT 0 COMMENT '0待开始 1进行中 2完成 3取消',
  created_at     DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_time (user_id, start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='日程';

CREATE TABLE IF NOT EXISTS todo (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  title      VARCHAR(200) NOT NULL,
  priority   TINYINT DEFAULT 1 COMMENT '0低 1中 2高',
  due_date   DATE,
  status     TINYINT DEFAULT 0 COMMENT '0未完成 1完成',
  sort_order INT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_status (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='待办';

CREATE TABLE IF NOT EXISTS diary (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  title      VARCHAR(100),
  content    TEXT NOT NULL,
  mood       VARCHAR(20),
  images     JSON COMMENT '图片URL列表',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  KEY idx_user_created (user_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='日记随笔';

CREATE TABLE IF NOT EXISTS expense_category (
  id      BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id BIGINT NOT NULL,
  name    VARCHAR(50) NOT NULL,
  type    TINYINT NOT NULL COMMENT '0支出 1收入',
  icon    VARCHAR(50)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='记账分类';

CREATE TABLE IF NOT EXISTS expense (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL,
  category_id BIGINT,
  amount      DECIMAL(10,2) NOT NULL,
  type        TINYINT NOT NULL COMMENT '0支出 1收入',
  note        VARCHAR(200),
  expense_date DATE NOT NULL,
  created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_date (user_id, expense_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收支记录';

CREATE TABLE IF NOT EXISTS budget (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL,
  category_id BIGINT COMMENT 'NULL 表示月度总预算',
  amount      DECIMAL(10,2) NOT NULL,
  month       CHAR(7) NOT NULL COMMENT 'YYYY-MM',
  UNIQUE KEY uk_user_month_cat (user_id, month, category_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='预算';

CREATE TABLE IF NOT EXISTS health_checkin (
  id              BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id         BIGINT NOT NULL,
  record_date     DATE NOT NULL,
  exercise_minutes INT DEFAULT 0 COMMENT '运动分钟',
  sleep_hours     DECIMAL(4,2) COMMENT '睡眠小时数',
  mood_score      TINYINT COMMENT '心情1-5',
  diet_note       VARCHAR(200) COMMENT '饮食备注',
  created_at      DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_date (user_id, record_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='健康打卡';

CREATE TABLE IF NOT EXISTS chat_session (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  type       VARCHAR(10) NOT NULL COMMENT 'study 学习助手 / butler 生活管家',
  title      VARCHAR(100),
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_type (user_id, type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI会话';

CREATE TABLE IF NOT EXISTS chat_message (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT NOT NULL,
  role       VARCHAR(10) NOT NULL COMMENT 'user / assistant',
  content    TEXT NOT NULL,
  citations  JSON COMMENT '引用来源',
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_session (session_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI消息';

CREATE TABLE IF NOT EXISTS knowledge_document (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL,
  filename    VARCHAR(255) NOT NULL,
  chunk_count INT DEFAULT 0,
  status      VARCHAR(10) DEFAULT 'processing' COMMENT 'processing可用 failed',
  created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user (user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='知识库文档（向量存 Chroma）';
