-- MySQL dump 10.13  Distrib 8.4.8, for Win64 (x86_64)
--
-- Host: 127.0.0.1    Database: life_manager
-- ------------------------------------------------------
-- Server version	8.0.44

/*!40101 SET @OLD_CHARACTER_SET_CLIENT=@@CHARACTER_SET_CLIENT */;
/*!40101 SET @OLD_CHARACTER_SET_RESULTS=@@CHARACTER_SET_RESULTS */;
/*!40101 SET @OLD_COLLATION_CONNECTION=@@COLLATION_CONNECTION */;
/*!50503 SET NAMES utf8mb4 */;
/*!40103 SET @OLD_TIME_ZONE=@@TIME_ZONE */;
/*!40103 SET TIME_ZONE='+00:00' */;
/*!40014 SET @OLD_UNIQUE_CHECKS=@@UNIQUE_CHECKS, UNIQUE_CHECKS=0 */;
/*!40014 SET @OLD_FOREIGN_KEY_CHECKS=@@FOREIGN_KEY_CHECKS, FOREIGN_KEY_CHECKS=0 */;
/*!40101 SET @OLD_SQL_MODE=@@SQL_MODE, SQL_MODE='NO_AUTO_VALUE_ON_ZERO' */;
/*!40111 SET @OLD_SQL_NOTES=@@SQL_NOTES, SQL_NOTES=0 */;

--
-- Table structure for table `sys_user`
--

DROP TABLE IF EXISTS `sys_user`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `sys_user` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `username` varchar(50) NOT NULL COMMENT '鐧诲綍鍚',
  `password` varchar(100) NOT NULL COMMENT 'BCrypt 鍔犲瘑鍚庣殑瀵嗙爜',
  `nickname` varchar(50) DEFAULT NULL COMMENT '鏄电О',
  `avatar` varchar(255) DEFAULT NULL COMMENT '澶村儚 URL',
  `email` varchar(100) DEFAULT NULL COMMENT '閭??',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  `updated_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='鐢ㄦ埛琛';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `sys_user`
--

LOCK TABLES `sys_user` WRITE;
/*!40000 ALTER TABLE `sys_user` DISABLE KEYS */;
INSERT INTO `sys_user` VALUES (1,'ljw','$2a$10$wd2TQL2QmKDkEX62zo2CK.HWEcgtNFFhWxJ4qstsRLA2EG04csQS6','ljw',NULL,NULL,'2026-09-28 10:59:40','2026-09-29 15:17:02'),(2,'user2','$2a$10$6NFSKUtJeFEDr2Mv0KWCCOUfdUBir1IfIbzGyhRUyFAaG.tdFWhaa','user2',NULL,NULL,'2026-09-28 11:06:20','2026-09-28 11:06:20');
/*!40000 ALTER TABLE `sys_user` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `document`
--

DROP TABLE IF EXISTS `document`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `document` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `filename` varchar(255) NOT NULL,
  `file_path` varchar(500) DEFAULT NULL,
  `file_type` varchar(20) DEFAULT NULL,
  `status` tinyint DEFAULT '0' COMMENT '0澶勭悊涓?1灏辩华 2澶辫触',
  `chunk_count` int DEFAULT '0',
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_doc_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='鐭ヨ瘑搴撴枃妗ｈ〃';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `document`
--

LOCK TABLES `document` WRITE;
/*!40000 ALTER TABLE `document` DISABLE KEYS */;
/*!40000 ALTER TABLE `document` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `health_record`
--

DROP TABLE IF EXISTS `health_record`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `health_record` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `record_date` date NOT NULL,
  `exercise_minutes` int DEFAULT '0' COMMENT '杩愬姩鏃堕暱(鍒嗛挓)',
  `sleep_hours` decimal(4,1) DEFAULT NULL COMMENT '鐫＄湢鏃堕暱(灏忔椂)',
  `mood_score` tinyint DEFAULT NULL COMMENT '蹇冩儏 1-5',
  `diet` varchar(50) DEFAULT NULL COMMENT '楗??姒傚喌',
  `note` varchar(255) DEFAULT NULL,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_health_user_date` (`user_id`,`record_date`)
) ENGINE=InnoDB AUTO_INCREMENT=4 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='鍋ュ悍鎵撳崱琛';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `health_record`
--

LOCK TABLES `health_record` WRITE;
/*!40000 ALTER TABLE `health_record` DISABLE KEYS */;
INSERT INTO `health_record` VALUES (1,1,'2026-09-28',60,8.0,5,'外卖为主',NULL,'2026-09-28 12:50:15'),(2,1,'2026-09-27',30,6.5,3,NULL,NULL,'2026-09-28 12:50:16'),(3,1,'2026-09-29',53,8.0,NULL,'清淡',NULL,'2026-09-29 10:32:04');
/*!40000 ALTER TABLE `health_record` ENABLE KEYS */;
UNLOCK TABLES;

--
-- Table structure for table `weekly_report`
--

DROP TABLE IF EXISTS `weekly_report`;
/*!40101 SET @saved_cs_client     = @@character_set_client */;
/*!50503 SET character_set_client = utf8mb4 */;
CREATE TABLE `weekly_report` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `user_id` bigint NOT NULL,
  `report_week` varchar(20) DEFAULT NULL COMMENT '濡?2026-W39',
  `content` text,
  `created_at` datetime DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=14 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='鍋ュ悍鍛ㄦ姤琛';
/*!40101 SET character_set_client = @saved_cs_client */;

--
-- Dumping data for table `weekly_report`
--

LOCK TABLES `weekly_report` WRITE;
/*!40000 ALTER TABLE `weekly_report` DISABLE KEYS */;
INSERT INTO `weekly_report` VALUES (1,1,'2026-W40','# 生活管家周报（09-28～09-29）\n\n你好呀，这周的数据已经帮你整理好啦～日程数据实际覆盖到了 10-05，下面一起看看重点。\n\n## 📅 本周日程\n\n本周共记录 **7 条日程**，目前均未完成/待进行：\n\n- 09-29 08:00 高数课\n- 09-30 10:00 Spring 框架复习\n- 10-01 08:00 国庆出游\n- 10-02 18:00 朋友聚餐\n- 10-03 15:00 看电影\n- 10-04 14:00 项目讨论\n- 10-05 09:00 图书馆复习\n\n## ✅ 待办完成情况\n\n- 总任务：**20 项**\n- 已完成：**9 项**\n- 待完成：**11 项**\n- 完成率：**45%**\n\n已完成项包括：交高数作业、买生活用品、网购文具、给家里打电话、清理邮箱、看技术博客、整理书桌、洗衣服、充值公交卡。\n\n仍待完成的高优先级任务需要特别关注：\n\n- 完成毕设开题报告（截止 10-10）\n- 整理 Spring 笔记\n- 更新简历\n- 投递实习岗位（截止 10-15）\n\n中优先级未完成项包括：预约体检、复习英语单词、下载论文文献、买生日礼物（截止 10-12）、取快递、制定下周计划。低优先级未完成项：修自行车。\n\n## 💰 消费概况\n\n2026 年 9 月数据：\n\n- 总收入：**5795 元**\n  - 工资 5200 元\n  - 兼职 500 元\n  - 理财 95 元\n- 总支出：**1964 元**\n- 结余：**3831 元**\n\n支出分类：\n\n- 购物：1420 元（3 笔，占支出约 72.3%）\n- 居住：200 元\n- 娱乐：135 元\n- 餐饮：132 元（4 笔）\n- 其他：68 元\n- 交通：9 元\n\n本月结余表现不错，不过购物支出占比偏高，下个月可以留意一下非必要消费。\n\n## 🌙 健康作息\n\n近 7 天只记录了 **3 天**健康数据，分别是：\n\n- 09-27：运动 30 分钟，睡眠 6.5 小时，心情 3 分\n- 09-28：运动 60 分钟，睡眠 8.0 小时，心情 5 分，饮食：外卖为主\n- 09-29：运动 53 分钟，睡眠 8.0 小时，饮食：清淡，心情未记录\n\n已有记录的平均运动时长约为 **47.7 分钟/天**，平均睡眠约 **7.5 小时/天**。整体睡眠和运动状态还不错，但健康记录断档较多，心情记录也有缺失。\n\n## 💡 下周建议\n\n1. **优先推进毕设开题报告**：距离 10-10 截止只剩一周多。可以结合你已有的 RAG 知识库问答和智能体项目积累，每天固定 1～2 小时，先搞定“创新点”部分，再补框架和文献，争取 10-08 前完成初稿。\n\n2. **集中处理求职相关任务**：更新简历和投递实习岗位都是高优先级，且投递截止 10-15。建议 10-06～10-07 集中完成简历更新，并至少投递 3 个实习岗位，避免截止前堆积。\n\n3. **健康管理别断更**：下周有国庆出游、聚餐、看电影等安排，尽量保证每天 7 小时以上睡眠，每天至少 30 分钟运动或步行，并把心情记录补上。假期也要记得照顾好自己呀～','2026-09-29 10:41:13'),(10,1,'2026-W36','## 📅 本周日程\n\n开学第一周，课程安排陆续就位：\n\n| 日期 | 时间 | 事项 | 状态 |\n|---|---|---|---|\n| 09-01 | 08:00 | 开学典礼 | ✅ |\n| 09-02 | 10:00 | 高数第一课 | ✅ |\n| 09-04 | 14:00 | 班会 | ✅ |\n| 09-05 | 19:00 | 社团招新 | ✅ |\n\n## ✅ 待办完成情况\n\n本周待办共 **10 项**，已完成 **3 项**，完成率 **30%**。开学事务缠身，不少学习类待办被挤掉了，下周需要优先补上《数据结构》预习和英语单词打卡。\n\n## 💰 消费概况\n\n本月支出合计 **890.50 元**，开学季采购是大头：\n\n- 生活用品：420.00 元（7 笔）\n- 教材与文具：310.00 元（3 笔）\n- 餐饮：145.50 元（12 笔）\n- 交通：15.00 元（5 笔）\n\n开学采购属于一次性支出，后续月份会明显回落。\n\n## 🌙 健康作息\n\n本周打卡 **4 天**：运动 2 次（合计 50 分钟），睡眠平均 6.8 小时，偏少。有两天熬夜到凌晨一点，早上第一节课差点迟到。\n\n## 💡 下周建议\n\n1. 睡眠是当前最短板，目标 23:30 前入睡，先把平均睡眠拉到 7.5 小时；\n2. 待办完成率只有 30%，每天早上花 5 分钟按四象限排一下优先级；\n3. 开学采购已结束，接下来控制非必要支出在 300 元/周以内。\n','2026-09-29 14:35:28'),(11,1,'2026-W37','## 📅 本周日程\n\n| 日期 | 时间 | 事项 | 状态 |\n|---|---|---|---|\n| 09-08 | 08:00 | 高数课 | ✅ |\n| 09-09 | 10:00 | 数据结构课 | ✅ |\n| 09-11 | 15:00 | 实验室例会 | ✅ |\n| 09-12 | 19:00 | 篮球赛 | ✅ |\n| 09-13 | 09:00 | 图书馆自习 | ✅ |\n\n## ✅ 待办完成情况\n\n本周待办共 **12 项**，已完成 **5 项**，完成率 **42%**，比上周提升 12 个百分点。英语单词连打 7 天没有断，《数据结构》预习完成了一半。\n\n## 💰 消费概况\n\n本周支出合计 **326.80 元**，回落明显：\n\n- 餐饮：186.30 元（14 笔）\n- 学习资料：75.00 元（2 笔）\n- 日用：45.50 元（3 笔）\n- 娱乐：20.00 元（1 笔）\n\n连续两周控制在预算内，记账习惯开始起作用了。\n\n## 🌙 健康作息\n\n打卡 **5 天**：运动 3 次（慢跑 2 次 + 篮球 1 次，合计 95 分钟），睡眠平均 7.2 小时，比上周改善。周四熬夜刷手机到一点，其余几天都在 23:30 左右入睡。\n\n## 💡 下周建议\n\n1. 完成率往 50% 冲，先把每天最重要的一件事做完再碰娱乐；\n2. 运动已经连续三周有记录，保持节奏，本周争取 4 次；\n3. 《数据结构》预习收尾，别拖到下周和新内容叠加。\n','2026-09-29 14:35:28'),(12,1,'2026-W38','## 📅 本周日程\n\n| 日期 | 时间 | 事项 | 状态 |\n|---|---|---|---|\n| 09-15 | 08:00 | 高数课 | ✅ |\n| 09-16 | 14:00 | 毕设选题沟通 | ✅ |\n| 09-17 | 10:00 | 数据结构课 | ✅ |\n| 09-19 | 18:30 | 有氧跑 5km | ✅ |\n| 09-20 | 09:00 | 图书馆复习 | ✅ |\n\n## ✅ 待办完成情况\n\n本周待办共 **11 项**，已完成 **6 项**，完成率 **55%**，连续两周上升。最重要的一件事是确定了毕设方向：个人生活管理系统，本周内完成了选题沟通。\n\n## 💰 消费概况\n\n本周支出合计 **262.40 元**，结构健康：\n\n- 餐饮：158.90 元（13 笔）\n- 学习资料：48.00 元（1 笔）\n- 日用：35.50 元（4 笔）\n- 交通：20.00 元（6 笔）\n\n娱乐支出为零，冲动消费得到了控制。\n\n## 🌙 健康作息\n\n打卡 **6 天**：运动 4 次（合计 130 分钟），睡眠平均 7.6 小时，心情平均 4.2 分（满分 5）。本周是近一个月状态最好的一周，运动和睡眠形成了正循环。\n\n## 💡 下周建议\n\n1. 完成率冲击 60%，挑战连续三周上升；\n2. 毕设方向定了就该开工，下周安排 2 个晚上做技术选型和表设计；\n3. 睡眠稳定在 7.5 小时以上，运动会后注意补充蛋白质。\n','2026-09-29 14:35:28'),(13,1,'2026-W39','## 📅 本周日程\n\n| 日期 | 时间 | 事项 | 状态 |\n|---|---|---|---|\n| 09-22 | 08:00 | 高数课 | ✅ |\n| 09-23 | 19:00 | 毕设表设计 | ✅ |\n| 09-24 | 10:00 | 数据结构课 | ✅ |\n| 09-26 | 15:00 | 项目讨论 | ✅ |\n| 09-27 | 09:00 | 图书馆自习 | ✅ |\n| 09-28 | 08:00 | 国庆前收心会 | ✅ |\n\n## ✅ 待办完成情况\n\n本周待办共 **10 项**，已完成 **7 项**，完成率 **70%**，创近一个月新高。毕设数据库表设计完成，学习助手的测试资料也整理入库了。\n\n## 💰 消费概况\n\n本周支出合计 **198.60 元**，四个连续下降周：\n\n- 餐饮：142.30 元（12 笔）\n- 日用：36.30 元（3 笔）\n- 交通：20.00 元（5 笔）\n\n消费控制进入稳定期，非必要支出几乎没有。\n\n## 🌙 健康作息\n\n打卡 **6 天**：运动 3 次（合计 105 分钟），睡眠平均 7.8 小时，稳定达标。周三有一点感冒前兆，及时补充睡眠后恢复。\n\n## 💡 下周建议\n\n1. 国庆假期是习惯的最大考验：作息和记账至少保住一样，别全崩；\n2. 毕设表设计已定，假期后立即进入后端开发，国庆期间可以先把需求文档过一遍；\n3. 完成率 70% 之后边际难度上升，试试把大任务拆成 25 分钟的小块。\n','2026-09-29 14:35:28');
/*!40000 ALTER TABLE `weekly_report` ENABLE KEYS */;
UNLOCK TABLES;
/*!40103 SET TIME_ZONE=@OLD_TIME_ZONE */;

/*!40101 SET SQL_MODE=@OLD_SQL_MODE */;
/*!40014 SET FOREIGN_KEY_CHECKS=@OLD_FOREIGN_KEY_CHECKS */;
/*!40014 SET UNIQUE_CHECKS=@OLD_UNIQUE_CHECKS */;
/*!40101 SET CHARACTER_SET_CLIENT=@OLD_CHARACTER_SET_CLIENT */;
/*!40101 SET CHARACTER_SET_RESULTS=@OLD_CHARACTER_SET_RESULTS */;
/*!40101 SET COLLATION_CONNECTION=@OLD_COLLATION_CONNECTION */;
/*!40111 SET SQL_NOTES=@OLD_SQL_NOTES */;

-- Dump completed on 2026-11-28 11:00:17
