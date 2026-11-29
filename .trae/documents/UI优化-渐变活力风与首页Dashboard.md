# 系统UI优化计划（渐变活力风 + 首页Dashboard落地）

## Context

八大功能模块已全部开发完成，但前端视觉层存在明显短板：
- 无全局 design token，各页面 scoped 样式各自为政（summary-card / card-head / chart-box 重复定义，颜色混用 Element 默认蓝 #409eff 等）
- 首页 /dashboard 仍是 PlaceholderView 占位页（"模块开发中"），是演示门面的最大缺口
- 登录页已有 #667eea→#764ba2 渐变，但系统内页未与该品牌色呼应

用户已确认方向：**渐变活力风**（靛紫主色系与登录页同源，页面顶部渐变横幅点缀）+ **首页 Dashboard 一并落地**。

## 实施步骤

### 1. 全局主题 `src/styles/theme.css`（新建）+ `src/main.ts` 引入

- 在 `element-plus/dist/index.css` 之后 import `./styles/theme.css`
- `:root` 变量：
  - 主色靛紫：`--brand-primary:#6366f1`、hover `#4f46e5`、active `#4338ca`、浅底 `--brand-light-9:#eef0fe`
  - 品牌渐变：`--brand-gradient:linear-gradient(135deg,#667eea,#764ba2)`（与登录页同源）
  - 侧边栏渐变：`--aside-gradient:linear-gradient(180deg,#1e1b4b,#312e81 55%,#4338ca 140%)`
  - 灰阶/圆角/阴影：`--page-bg:#f4f5fa`、`--radius-md:10px`、`--radius-lg:16px`、`--shadow-card:0 2px 12px rgba(99,102,241,.08)`
- Element Plus 主色覆盖（纯 CSS var）：`--el-color-primary:#6366f1` 及 light-3/5/7/8/9、dark-2
- 公共类：`.page-banner`（渐变横幅，白字圆角，带装饰圆）、`.summary-card`（白卡+阴影+hover 上浮）、`.card-head`

### 2. 布局改造 `src/views/LayoutView.vue`

- aside 背景接 `--aside-gradient`；el-menu 去掉 `background-color="#304156"` 属性改透明
- 菜单项圆角选中态：`:deep(.el-menu-item)` margin 0 10px、border-radius 10px，is-active 时背景 `--brand-gradient` 白字，hover `rgba(255,255,255,.08)`
- logo 区加圆形字母图标 + 渐变点缀，去掉 #263445
- header 白底阴影（去边框线），main 背景 `--page-bg`、padding 20px

### 3. 首页落地：新建 `src/views/DashboardView.vue`，`src/router/index.ts` 替换路由

- 欢迎横幅 `.page-banner`：按时段问候 + 日期
- 四张 `.summary-card`（el-row span=6，带渐变图标、v-loading、点击跳转）：
  - 今日日程数 → `api/schedule.ts listDay(today)` → 跳 /schedule
  - 待办完成率 → `api/todo.ts stats()`（total/done）→ 跳 /schedule
  - 今日打卡 → `api/health.ts getToday()`（checked）→ 跳 /health
  - 本月支出 → `api/statistics.ts getSummary(月初,今天).overview.expense` → 跳 /expense
- 快捷入口磁贴（8 个菜单图标复用）
- 最近通知：`api/notification.ts listNotifications(1)` 取前 5 条，未读用 `--brand-light-9` 高亮
- 所有请求 `Promise.all` 并行 + catch 容错置空

### 4. 登录页微调 `src/views/LoginView.vue`

- 保留品牌渐变（即 `--brand-gradient`），卡片圆角 16px + 深阴影 + 标题字重；按钮/链接自动吃新主色，仅改样式

### 5. 各业务页统一点缀

`ScheduleView / DiaryView / ExpenseView / HealthView / StatisticsView / AiCenterView / ButlerPanel / ProfileView`：
- 顶部加窄条 `.page-banner`（标题+副标题）
- 删除各自 scoped 的重复 `.card-head/.summary-card` 定义，改用全局类
- 硬编码 `#409eff/#ecf5ff` 等替换为 `var(--brand-primary)/var(--brand-light-9)`；语义色 #67c23a/#f56c6c 保留（EP 语义色统一）
- `chart-box` 保留本地（尺寸逻辑），仅统一圆角

## 验证

1. vite 热更新下逐页目检：侧边栏渐变+圆角选中菜单、无 #304156 残留；ElMessage/弹窗按钮为靛紫
2. Dashboard 四卡数值与日程/待办/健康/统计页一致，loading 态正常，点击跳转正确；最近通知与铃铛数据一致
3. 登录/登出、通知抽屉、WebSocket 铃铛徽标不受影响
4. `npm run build`（含 vue-tsc）通过
5. 浏览器截图确认整体风格统一
