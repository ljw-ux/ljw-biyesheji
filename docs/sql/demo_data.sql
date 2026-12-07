-- =====================================================================
-- 个人生活管理系统 · 演示数据初始化脚本（答辩/截图用）
-- 适用账号：user_id = 1（ljw）
-- 特性：全部日期相对当前日期生成，任何时候执行数据都落在"最近 6 个月"
-- 幂等：执行前清空该账号业务数据，可重复执行
-- 用法：mysql -uroot -p life_manager < demo_data.sql
-- =====================================================================

-- ---------- 0. 清空旧数据（仅 user_id=1） ----------
DELETE FROM chat_message   WHERE session_id IN (SELECT id FROM (SELECT id FROM chat_session WHERE user_id=1) t);
DELETE FROM chat_session   WHERE user_id=1;
DELETE FROM weekly_report  WHERE user_id=1;
DELETE FROM notification   WHERE user_id=1;
DELETE FROM reminder_rule  WHERE user_id=1;
DELETE FROM expense_record    WHERE user_id=1;
DELETE FROM expense_category  WHERE user_id=1;
DELETE FROM budget            WHERE user_id=1;
DELETE FROM health_record     WHERE user_id=1;
DELETE FROM schedule          WHERE user_id=1;
DELETE FROM todo              WHERE user_id=1;
DELETE FROM diary             WHERE user_id=1;

-- ---------- 1. 消费分类 ----------
INSERT INTO expense_category(user_id, name, sort, created_at) VALUES
 (1,'餐饮',1,NOW()),(1,'购物',2,NOW()),(1,'交通',3,NOW()),
 (1,'娱乐',4,NOW()),(1,'学习',5,NOW()),(1,'医疗',6,NOW());
SELECT id INTO @c1 FROM expense_category WHERE user_id=1 AND name='餐饮';
SELECT id INTO @c2 FROM expense_category WHERE user_id=1 AND name='购物';
SELECT id INTO @c3 FROM expense_category WHERE user_id=1 AND name='交通';
SELECT id INTO @c4 FROM expense_category WHERE user_id=1 AND name='娱乐';
SELECT id INTO @c5 FROM expense_category WHERE user_id=1 AND name='学习';
SELECT id INTO @c6 FROM expense_category WHERE user_id=1 AND name='医疗';

-- ---------- 2. 本月预算 ----------
INSERT INTO budget(user_id, month, total_amount, category_json, created_at)
VALUES (1, DATE_FORMAT(CURDATE(),'%Y-%m'), 3000,
        CONCAT('{"',@c1,'":900,"',@c2,'":600,"',@c3,'":200,"',@c4,'":300,"',@c5,'":400}'), NOW());

-- ---------- 3. 近 180 天消费 + 近 45 天健康（存储过程随机生成） ----------
DROP PROCEDURE IF EXISTS demo_seed;
DELIMITER $$
CREATE PROCEDURE demo_seed()
BEGIN
  DECLARE i INT DEFAULT 179;
  DECLARE d DATE;
  DECLARE r DOUBLE;
  WHILE i >= 0 DO
    SET d = DATE_SUB(CURDATE(), INTERVAL i DAY);
    -- 每月 10 号工资
    IF DAY(d) = 10 THEN
      INSERT INTO expense_record(user_id,type,amount,category_id,note,record_date,created_at)
      VALUES (1,1,3500,NULL,'生活费到账',d,CONCAT(d,' 09:00:00'));
    END IF;
    -- 80% 概率一笔餐饮
    SET r = RAND();
    IF r < 0.80 THEN
      INSERT INTO expense_record(user_id,type,amount,category_id,note,record_date,created_at)
      VALUES (1,2, ROUND(12 + RAND()*30, 2), @c1,
        ELT(1+FLOOR(RAND()*4),'食堂午餐','外卖奶茶饭','水果零食','和朋友吃面'),
        d, CONCAT(d,' 12:30:00'));
    END IF;
    -- 55% 概率第二笔：购物/交通/娱乐/学习/医疗
    SET r = RAND();
    IF r < 0.55 THEN
      CASE FLOOR(RAND()*5)
        WHEN 0 THEN INSERT INTO expense_record(user_id,type,amount,category_id,note,record_date,created_at)
                    VALUES (1,2, ROUND(30 + RAND()*160, 2), @c2,
                      ELT(1+FLOOR(RAND()*4),'日用品','衣服','文具','快递'),
                      d, CONCAT(d,' 16:00:00'));
        WHEN 1 THEN INSERT INTO expense_record(user_id,type,amount,category_id,note,record_date,created_at)
                    VALUES (1,2, ROUND(5 + RAND()*20, 2), @c3,
                      ELT(1+FLOOR(RAND()*3),'地铁公交','打车','共享单车'),
                      d, CONCAT(d,' 08:30:00'));
        WHEN 2 THEN INSERT INTO expense_record(user_id,type,amount,category_id,note,record_date,created_at)
                    VALUES (1,2, ROUND(25 + RAND()*80, 2), @c4,
                      ELT(1+FLOOR(RAND()*3),'电影','游戏充值','桌游'),
                      d, CONCAT(d,' 20:00:00'));
        WHEN 3 THEN INSERT INTO expense_record(user_id,type,amount,category_id,note,record_date,created_at)
                    VALUES (1,2, ROUND(20 + RAND()*120, 2), @c5,
                      ELT(1+FLOOR(RAND()*3),'参考书','在线课程','打印资料'),
                      d, CONCAT(d,' 19:00:00'));
        ELSE     INSERT INTO expense_record(user_id,type,amount,category_id,note,record_date,created_at)
                    VALUES (1,2, ROUND(15 + RAND()*90, 2), @c6,
                      ELT(1+FLOOR(RAND()*2),'感冒药','体检'),
                      d, CONCAT(d,' 15:00:00'));
      END CASE;
    END IF;
    -- 健康：近 45 天 75% 打卡（含运动明细/三餐饮食/心情标签/睡眠起止时间）
    IF i < 45 AND RAND() < 0.75 THEN
      SET @ex_min := ELT(1+FLOOR(RAND()*4), 0, 20, 30, 45);
      SET @exercises := NULL;
      SET @ex_add := 0;
      -- 运动明细 JSON：70% 概率带 1-2 项（exercise_minutes = 明细合计）
      IF @ex_min > 0 THEN
        SET @ex_min := CAST(@ex_min AS UNSIGNED);
        SET @pick := RAND();
        IF @pick < 0.4 THEN
          SET @exercises := JSON_ARRAY(JSON_OBJECT('name','慢跑','minutes',@ex_min));
        ELSEIF @pick < 0.7 THEN
          SET @exercises := JSON_ARRAY(JSON_OBJECT('name','力量训练','minutes',@ex_min),
                                       JSON_OBJECT('name','跳绳','minutes',15));
          SET @ex_add := 15;
        ELSE
          SET @exercises := JSON_ARRAY(JSON_OBJECT('name','羽毛球','minutes',@ex_min));
        END IF;
      END IF;
      SET @mood := ELT(1+FLOOR(RAND()*4), 3, 4, 4, 5);
      SET @diet := JSON_OBJECT('breakfast', JSON_ARRAY(ELT(1+FLOOR(RAND()*4),'包子豆浆','鸡蛋牛奶','肠粉','燕麦粥')),
                               'lunch', JSON_ARRAY(ELT(1+FLOOR(RAND()*4),'米饭青菜','红烧肉米饭','牛肉面','食堂套餐')),
                               'dinner', JSON_ARRAY(ELT(1+FLOOR(RAND()*3),'面条','轻食沙拉','米饭小炒')),
                               'snack', IF(RAND() < 0.35, JSON_ARRAY('苹果'), JSON_ARRAY()));
      SET @mood_tag := IF(@mood >= 4, '开心', '平静');
      SET @bed := ELT(1+FLOOR(RAND()*4), '23:00:00', '23:30:00', '00:00:00', NULL);
      SET @wake := ELT(1+FLOOR(RAND()*4), '07:00:00', '07:30:00', '08:00:00', NULL);
      INSERT INTO health_record(user_id,record_date,exercise_minutes,sleep_hours,mood_level,diet_note,
        exercises,diet,mood_tag,mood_note,bed_time,wake_time,created_at)
      VALUES (1, d,
        @ex_min + @ex_add,
        ROUND(6.2 + RAND()*1.6, 1),
        @mood,
        ELT(1+FLOOR(RAND()*5),'三餐规律','早餐没吃','外卖偏多','清淡饮食','晚上加餐了'),
        @exercises,
        @diet,
        @mood_tag,
        IF(@mood <= 3, '最近有点忙，需要好好休息', NULL),
        @bed,
        @wake,
        CONCAT(d,' 22:00:00'));
    END IF;
    SET i = i - 1;
  END WHILE;
END$$
DELIMITER ;
CALL demo_seed();
DROP PROCEDURE demo_seed;

-- ---------- 4. 日程：过去已完成 + 今日进行中 + 未来待开始 ----------
INSERT INTO schedule(user_id,title,description,start_time,end_time,remind_minutes,status,created_at) VALUES
 (1,'数据库原理课','第三章 SQL 事务',DATE_SUB(NOW(),INTERVAL 7 DAY),DATE_ADD(DATE_SUB(NOW(),INTERVAL 7 DAY),INTERVAL 2 HOUR),15,2,NOW()),
 (1,'实验报告提交','交到教务系统',DATE_SUB(NOW(),INTERVAL 5 DAY),NULL,15,2,NOW()),
 (1,'小组会议','讨论课程设计分工',DATE_SUB(NOW(),INTERVAL 3 DAY),DATE_ADD(DATE_SUB(NOW(),INTERVAL 3 DAY),INTERVAL 1 HOUR),15,2,NOW()),
 (1,'跑步 3 公里','操场',DATE_SUB(NOW(),INTERVAL 2 DAY),NULL,15,2,NOW()),
 (1,'毕业设计中期演示准备','整理 PPT 与演示数据',(SELECT NOW() WHERE 1=1),DATE_ADD(NOW(),INTERVAL 2 HOUR),15,1,NOW()),
 (1,'和导师沟通论文修改','带修改稿',DATE_ADD(NOW(),INTERVAL 1 DAY),DATE_ADD(DATE_ADD(NOW(),INTERVAL 1 DAY),INTERVAL 1 HOUR),30,0,NOW()),
 (1,'图书馆还书','三本书',DATE_ADD(NOW(),INTERVAL 2 DAY),NULL,60,0,NOW()),
 (1,'体检预约','校医院',DATE_ADD(NOW(),INTERVAL 3 DAY),NULL,15,0,NOW());

-- ---------- 5. 待办 ----------
INSERT INTO todo(user_id,title,priority,due_date,status,sort_order,created_at) VALUES
 (1,'完成中期检查 PPT',2,DATE_ADD(CURDATE(),INTERVAL 1 DAY),0,0,NOW()),
 (1,'重看 RAG 论文第二节',1,CURDATE(),0,1,NOW()),
 (1,'给妈妈打电话',0,DATE_ADD(CURDATE(),INTERVAL 2 DAY),0,2,NOW()),
 (1,'整理实验数据表格',1,DATE_ADD(CURDATE(),INTERVAL 4 DAY),0,3,NOW()),
 (1,'下载课程实验模板',1,DATE_SUB(CURDATE(),INTERVAL 2 DAY),1,0,NOW()),
 (1,'预约打印店装订材料',0,DATE_SUB(CURDATE(),INTERVAL 1 DAY),1,1,NOW());

-- ---------- 6. 日记 ----------
INSERT INTO diary(user_id,title,content_html,content_text,created_at,updated_at) VALUES
 (1,'开始做毕业设计了','<p>今天正式开始毕设的系统开发。选了 Spring Boot + Vue3 的技术栈，还接入了 DeepSeek 做 AI 模块。</p><p>万事开头难，但是把数据库表设计完的那一刻，感觉整个系统的骨架都清晰了。接下来按模块一点点推进。</p>','今天正式开始毕设的系统开发。选了 Spring Boot + Vue3 的技术栈，还接入了 DeepSeek 做 AI 模块。万事开头难，但是把数据库表设计完的那一刻，感觉整个系统的骨架都清晰了。接下来按模块一点点推进。',DATE_SUB(NOW(),INTERVAL 25 DAY),DATE_SUB(NOW(),INTERVAL 25 DAY)),
 (1,'跑步破 5 公里','<p>晚上和同学去操场跑步，第一次跑满 5 公里没有停！</p><p>最后两圈很累，但是坚持下来的感觉太好了。以后每周至少三次，打卡记录要坚持。</p>','晚上和同学去操场跑步，第一次跑满 5 公里没有停！最后两圈很累，但是坚持下来的感觉太好了。以后每周至少三次，打卡记录要坚持。',DATE_SUB(NOW(),INTERVAL 15 DAY),DATE_SUB(NOW(),INTERVAL 15 DAY)),
 (1,'图书馆的一下午','<p>在图书馆看了一下午论文，RAG 的检索增强思路很有意思：先把问题向量化，再去知识库里召回相关片段，拼进 prompt 让模型回答。</p><p>我的学习助手模块就是这么实现的，今天终于把原理吃透了。</p>','在图书馆看了一下午论文，RAG 的检索增强思路很有意思：先把问题向量化，再去知识库里召回相关片段，拼进 prompt 让模型回答。我的学习助手模块就是这么实现的，今天终于把原理吃透了。',DATE_SUB(NOW(),INTERVAL 9 DAY),DATE_SUB(NOW(),INTERVAL 9 DAY)),
 (1,'预算超标的一天','<p>月底看了眼消费统计，购物花超了。记了一笔之后系统立刻弹了超支提醒，管家的文案还挺贴心的。</p><p>下个月要控制一下，把购物预算从 600 降到 450。</p>','月底看了眼消费统计，购物花超了。记了一笔之后系统立刻弹了超支提醒，管家的文案还挺贴心的。下个月要控制一下，把购物预算从 600 降到 450。',DATE_SUB(NOW(),INTERVAL 6 DAY),DATE_SUB(NOW(),INTERVAL 6 DAY)),
 (1,'和导师的 meeting','<p>导师看了中期演示的框架，说数据可视化的部分可以再补充一些维度。</p><p>记了三条修改意见：加时间范围筛选、导出 Excel、补充打卡完成率图表。今天回去改。</p>','导师看了中期演示的框架，说数据可视化的部分可以再补充一些维度。记了三条修改意见：加时间范围筛选、导出 Excel、补充打卡完成率图表。今天回去改。',DATE_SUB(NOW(),INTERVAL 3 DAY),DATE_SUB(NOW(),INTERVAL 3 DAY)),
 (1,'降温了','<p>一夜入冬。早八的路上风特别大，中午喝了碗热汤面才缓过来。</p><p>晚上打卡的时候心情给了 4 分，毕竟喝了热汤，还提前把明天的日程安排好了。</p>','一夜入冬。早八的路上风特别大，中午喝了碗热汤面才缓过来。晚上打卡的时候心情给了 4 分，毕竟喝了热汤，还提前把明天的日程安排好了。',DATE_SUB(NOW(),INTERVAL 2 DAY),DATE_SUB(NOW(),INTERVAL 2 DAY)),
 (1,'中期检查倒计时','<p>还有二十几天就是中期检查了，今天把演示流程过了一遍。</p><p>从登录到管家巡检，八个模块一路演示下来居然都很顺。接下来准备演示数据，再把 PPT 排版改改。</p>','还有二十几天就是中期检查了，今天把演示流程过了一遍。从登录到管家巡检，八个模块一路演示下来居然都很顺。接下来准备演示数据，再把 PPT 排版改改。',DATE_SUB(NOW(),INTERVAL 1 DAY),DATE_SUB(NOW(),INTERVAL 1 DAY));

-- ---------- 7. 管家动态（巡检留存） ----------
INSERT INTO chat_session(user_id,type,title,created_at) VALUES
 (1,'butler','管家动态',DATE_SUB(NOW(),INTERVAL 3 DAY));
SELECT id INTO @dyn FROM chat_session WHERE user_id=1 AND title='管家动态';
INSERT INTO chat_message(session_id,role,content,citations,created_at) VALUES
 (@dyn,'assistant','今天已近深夜，明天有 1 条日程安排：和导师沟通论文修改。健康打卡显示最近 3 天睡眠 7 小时左右，但运动 0 分钟。建议明天安排 20 分钟散步或拉伸，睡前少看手机。',NULL,DATE_SUB(NOW(),INTERVAL 3 DAY)),
 (@dyn,'assistant','本月支出已接近预算的 70%，其中餐饮占比最高。建议接下来几天控制外卖频次，月末前保持预算内。',NULL,DATE_SUB(NOW(),INTERVAL 2 DAY)),
 (@dyn,'assistant','今日待办还有 3 项未完成，其中「完成中期检查 PPT」优先级高且明天截止。建议优先处理，完成后记得勾选。',NULL,DATE_SUB(NOW(),INTERVAL 1 DAY));

-- ---------- 8. 管家对话会话 ----------
INSERT INTO chat_session(user_id,type,title,created_at) VALUES
 (1,'butler','最近花了多少钱',DATE_SUB(NOW(),INTERVAL 2 DAY));
SELECT id INTO @bs FROM chat_session WHERE user_id=1 AND title='最近花了多少钱';
INSERT INTO chat_message(session_id,role,content,citations,created_at) VALUES
 (@bs,'user','我最近一个月花了多少钱？',NULL,DATE_SUB(NOW(),INTERVAL 2 DAY)),
 (@bs,'assistant','你本月共支出约 890 元，主要分布在餐饮（约 420 元）和购物（约 260 元）。餐饮有几天外卖偏多，如果想控制在预算 900 元内，接下来减少 2-3 次外卖就够了。需要我帮你看分类明细吗？','[{"tool":"query_expense"}]',DATE_SUB(NOW(),INTERVAL 2 DAY)),
 (@bs,'user','帮我把每天 22 点提醒我写日记的规则删掉，改成 21:30',NULL,DATE_SUB(NOW(),INTERVAL 1 DAY)),
 (@bs,'assistant','好的，已经把写日记的提醒改到每天 21:30，到点会准时提醒你。','[{"tool":"create_reminder"}]',DATE_SUB(NOW(),INTERVAL 1 DAY));

-- ---------- 9. 学习助手会话 ----------
INSERT INTO chat_session(user_id,type,title,created_at) VALUES
 (1,'study','RAG 检索增强生成',DATE_SUB(NOW(),INTERVAL 5 DAY));
SELECT id INTO @st FROM chat_session WHERE user_id=1 AND title='RAG 检索增强生成';
INSERT INTO chat_message(session_id,role,content,citations,created_at) VALUES
 (@st,'user','RAG 的核心流程是什么？',NULL,DATE_SUB(NOW(),INTERVAL 5 DAY)),
 (@st,'assistant','RAG（检索增强生成）的核心流程分三步：1）文档切分并向量化入库；2）用户提问时将问题向量化，从向量库召回 Top-K 相关片段；3）把片段拼进提示词交给大模型生成回答。这样能让模型基于你的资料回答，减少幻觉。','[{"doc":"RAG入门.md","score":"91%"},{"doc":"向量检索笔记.md","score":"85%"}]',DATE_SUB(NOW(),INTERVAL 5 DAY)),
 (@st,'user','切分的时候 chunk 大小怎么选？',NULL,DATE_SUB(NOW(),INTERVAL 5 DAY)),
 (@st,'assistant','chunk 大小一般 300-800 字，太小会丢失上下文语义，太大召回精度下降且占提示词。本系统用 500 字 + 50 字重叠，兼顾了语义完整与检索精度。','[{"doc":"向量检索笔记.md","score":"88%"}]',DATE_SUB(NOW(),INTERVAL 5 DAY));

-- ---------- 10. 健康周报（上周） ----------
INSERT INTO weekly_report(user_id,week_start,content,created_at) VALUES
 (1, DATE_SUB(CURDATE(),INTERVAL WEEKDAY(CURDATE())+7 DAY),
  '上周健康小结：打卡 5 天，运动合计 95 分钟，平均睡眠 7.1 小时，平均心情 4.0 分。整体状态不错，但周三、周五没有运动，建议本周保持每天 20 分钟以上的活动量。饮食方面外卖次数略多，可以多去食堂。',
  NOW());

-- ---------- 11. 通知 ----------
INSERT INTO notification(user_id,type,title,content,source,is_read,created_at) VALUES
 (1,'schedule_due','日程提醒','「和导师沟通论文修改」将于明天开始，记得提前准备修改稿。','system',1,DATE_SUB(NOW(),INTERVAL 1 DAY)),
 (1,'budget_over','预算超支提醒','本月支出已超过总预算，管家建议接下来几天减少非必要开销。','butler',1,DATE_SUB(NOW(),INTERVAL 6 DAY)),
 (1,'health_rule','规律提醒','最近 3 天睡眠都不足 7 小时，建议今晚提前半小时放下手机，确保睡满 7 小时。','butler',1,DATE_SUB(NOW(),INTERVAL 4 DAY)),
 (1,'weekly_report','健康周报已生成','上周健康小结：打卡 5 天，平均睡眠 7.1 小时。点击查看详情。','butler',0,DATE_SUB(NOW(),INTERVAL 12 HOUR)),
 (1,'butler_patrol','管家今日提示','今日待办还有 3 项未完成，其中「完成中期检查 PPT」优先级高且明天截止。建议优先处理。','butler',0,DATE_SUB(NOW(),INTERVAL 1 HOUR));

-- ---------- 完成 ----------
SELECT '演示数据已就绪' AS result,
 (SELECT COUNT(*) FROM expense_record WHERE user_id=1) AS expense_cnt,
 (SELECT COUNT(*) FROM health_record WHERE user_id=1) AS health_cnt,
 (SELECT COUNT(*) FROM diary WHERE user_id=1) AS diary_cnt,
 (SELECT COUNT(*) FROM schedule WHERE user_id=1) AS schedule_cnt,
 (SELECT COUNT(*) FROM todo WHERE user_id=1) AS todo_cnt,
 (SELECT COUNT(*) FROM chat_message WHERE session_id IN (SELECT id FROM chat_session WHERE user_id=1)) AS chat_cnt;
