-- 健康打卡模块升级：JSON 运动明细 + 三餐饮食 + 心情标签备注 + 睡眠起止时间
-- 可重复执行：已存在的列会跳过
USE life_manager;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema='life_manager' AND table_name='health_record' AND column_name='exercises');
SET @sql := IF(@exists = 0,
  'ALTER TABLE health_record ADD COLUMN exercises JSON NULL COMMENT ''运动明细：[{"name":"跑步","minutes":30}]''',
  'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema='life_manager' AND table_name='health_record' AND column_name='diet');
SET @sql := IF(@exists = 0,
  'ALTER TABLE health_record ADD COLUMN diet JSON NULL COMMENT ''饮食：{"breakfast":["包子"],"lunch":[],"dinner":[],"snack":[]}''',
  'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema='life_manager' AND table_name='health_record' AND column_name='mood_tag');
SET @sql := IF(@exists = 0,
  'ALTER TABLE health_record ADD COLUMN mood_tag VARCHAR(20) NULL COMMENT ''心情标签''',
  'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema='life_manager' AND table_name='health_record' AND column_name='mood_note');
SET @sql := IF(@exists = 0,
  'ALTER TABLE health_record ADD COLUMN mood_note VARCHAR(200) NULL COMMENT ''心情备注''',
  'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema='life_manager' AND table_name='health_record' AND column_name='bed_time');
SET @sql := IF(@exists = 0,
  'ALTER TABLE health_record ADD COLUMN bed_time TIME NULL COMMENT ''就寝时间''',
  'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

SET @exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema='life_manager' AND table_name='health_record' AND column_name='wake_time');
SET @sql := IF(@exists = 0,
  'ALTER TABLE health_record ADD COLUMN wake_time TIME NULL COMMENT ''起床时间''',
  'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;

-- sleep_hours 精度升级 1 位 → 2 位小数（分钟级精度，前端可还原为 X小时Y分钟）
SET @exists := (SELECT COUNT(*) FROM information_schema.columns
  WHERE table_schema='life_manager' AND table_name='health_record' AND column_name='sleep_hours' AND column_type='decimal(3,1)');
SET @sql := IF(@exists > 0,
  'ALTER TABLE health_record MODIFY sleep_hours DECIMAL(4,2) NULL COMMENT ''睡眠小时数''',
  'SELECT 1');
PREPARE s FROM @sql; EXECUTE s; DEALLOCATE PREPARE s;
