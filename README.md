# 个人生活管理多智能体系统

基于 Spring Boot + Vue3 的个人生活管理系统，围绕"记录—统计—问答"主线，将日程待办、日记随笔、消费记账、健康打卡、统计可视化与 AI 智能问答融为一体。

## 技术架构

- **前端** `frontend/`：Vue3 + TypeScript + Vite + Pinia + Element Plus + ECharts（端口 5173）
- **主业务后端** `backend/`：Spring Boot 3.5 + MyBatis + MySQL 8 + Redis + JWT（端口 8080）
- **AI 智能服务** `ai-service/`：FastAPI + LangChain + Chroma 向量库 + bge-m3 本地向量化 + DeepSeek 大模型（端口 8100）

```
浏览器 ──> 前端(5173) ──/api──> 主后端(8080) ──HTTP──> AI服务(8100)
                               │                        │
                               ├── MySQL 8              ├── Chroma(向量库,本地)
                               └── Redis                ├── bge-m3(本地模型)
                                                        └── DeepSeek API
```

## 环境要求

- JDK 21、Maven 3.9+、Node 18+、Python 3.11+、Git
- MySQL 8.x（本地服务）、Redis（Windows 版位于 `C:\Tools\redis`）

## 初始化

1. 建库建表：`docs/sql/init.sql`（含 `user` 等 11 张表）
2. 后端数据库密码等配置：`backend/src/main/resources/application.yml`
3. AI 服务配置：复制 `ai-service/.env.example` 为 `.env`，填入 DeepSeek API Key

## 启动（三个终端）

```bash
# 1) 主后端
cd backend && mvn spring-boot:run

# 2) AI 服务（首次启动会下载 bge-m3 模型，约 2.3GB）
cd ai-service && .venv\Scripts\python -m uvicorn app.main:app --port 8100

# 3) 前端
cd frontend && npm install && npm run dev
```

访问 http://localhost:5173 ，注册并登录后，在「AI助手中心」体验学习助手问答。

## 关键接口

| 接口 | 说明 |
|---|---|
| POST /api/auth/register、/api/auth/login | 注册 / 登录（JWT） |
| GET /api/auth/me | 当前用户信息 |
| POST /api/ai/chat | 学习助手问答（登录态，转发 AI 服务 RAG 链路） |
| GET /api/agent/data/health | 服务间探活（X-Service-Token） |

## 目录

```
docs/sql/       建库脚本与旧表备份
backend/        Spring Boot 主业务后端
frontend/       Vue3 前端
ai-service/     FastAPI AI 智能服务
```
