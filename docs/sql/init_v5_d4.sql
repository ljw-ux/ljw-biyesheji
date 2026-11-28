-- D4 消费记账：分类 / 记录 / 预算（旧为实验遗留表）
USE life_manager;

DROP TABLE IF EXISTS expense_record;
CREATE TABLE expense_record (
  id          BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id     BIGINT NOT NULL,
  type        TINYINT NOT NULL COMMENT '1收入 2支出',
  amount      DECIMAL(12,2) NOT NULL COMMENT '金额（正数）',
  category_id BIGINT COMMENT '分类（收入可为空）',
  note        VARCHAR(200) COMMENT '备注',
  record_date DATE NOT NULL COMMENT '记账日期',
  created_at  DATETIME DEFAULT CURRENT_TIMESTAMP,
  KEY idx_user_date (user_id, record_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收支记录';

DROP TABLE IF EXISTS expense_category;
CREATE TABLE expense_category (
  id         BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id    BIGINT NOT NULL,
  name       VARCHAR(30) NOT NULL,
  sort       INT DEFAULT 0,
  created_at DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_name (user_id, name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='收支分类';

DROP TABLE IF EXISTS budget;
CREATE TABLE budget (
  id           BIGINT AUTO_INCREMENT PRIMARY KEY,
  user_id      BIGINT NOT NULL,
  month        CHAR(7) NOT NULL COMMENT 'yyyy-MM',
  total_amount DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '月度总预算',
  category_json JSON COMMENT '分类预算 {分类id: 金额}',
  created_at   DATETIME DEFAULT CURRENT_TIMESTAMP,
  UNIQUE KEY uk_user_month (user_id, month)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='月度预算';
