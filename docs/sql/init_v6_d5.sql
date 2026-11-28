-- D5 健康打卡：每日一条（旧为实验遗留表）
USE life_manager;

DROP TABLE IF EXISTS health_record;
CREATE TABLE health_record (
  id               BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id          BIGINT NOT NULL,
  record_date      DATE NOT NULL COMMENT '打卡日期',
  exercise_minutes INT COMMENT '运动分钟数（0=未运动）',
  sleep_hours      DECIMAL(3,1) COMMENT '睡眠小时数',
  mood_level       TINYINT COMMENT '心情 1-5（5 最好）',
  diet_note        VARCHAR(100) COMMENT '饮食记录一句话',
  created_at       DATETIME DEFAULT CURRENT_TIMESTAMP,
  updated_at       DATETIME DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_date (user_id, record_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='健康打卡';
