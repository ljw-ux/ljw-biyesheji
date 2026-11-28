-- D2 日程与待办：按需求定稿重建 schedule/todo（旧为实验遗留表）
USE life_manager;

DROP TABLE IF EXISTS schedule;
CREATE TABLE schedule (
  id             BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id        BIGINT NOT NULL,
  title          VARCHAR(100) NOT NULL,
  description    VARCHAR(500),
  start_time     DATETIME NOT NULL,
  end_time       DATETIME,
  remind_minutes INT DEFAULT 15 COMMENT '提前提醒分钟数',
  status         TINYINT DEFAULT 0 COMMENT '0待开始 1进行中 2完成 3取消',
  created_at     DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_schedule_user (user_id, start_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='日程';

DROP TABLE IF EXISTS todo;
CREATE TABLE todo (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  title      VARCHAR(100) NOT NULL,
  priority   TINYINT DEFAULT 1 COMMENT '0低 1中 2高',
  due_date   DATE,
  status     TINYINT DEFAULT 0 COMMENT '0未完成 1完成',
  sort_order INT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_todo_user (user_id, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='待办';
