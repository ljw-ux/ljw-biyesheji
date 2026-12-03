<template>
  <div class="dashboard" v-loading="loading">
    <!-- 欢迎横幅：问候 + 右侧当日关键数字 -->
    <div class="page-banner banner-flex">
      <div class="banner-left">
        <h2>{{ greeting }}，{{ nickname }}！</h2>
        <p>{{ todayText }} · 今天也要元气满满地生活</p>
      </div>
      <div class="banner-chips">
        <div class="banner-chip">
          <span class="chip-num">{{ todayCount }}</span>
          <span class="chip-label">今日日程</span>
        </div>
        <div class="banner-chip">
          <span class="chip-num">{{ todoTotal > 0 ? todoRate + '%' : '—' }}</span>
          <span class="chip-label">待办完成率</span>
        </div>
        <div class="banner-chip">
          <span class="chip-num">¥{{ monthExpense }}</span>
          <span class="chip-label">本月支出</span>
        </div>
      </div>
    </div>

    <!-- 四模块概览卡 -->
    <el-row :gutter="16">
      <el-col :xs="12" :md="6" v-for="card in cards" :key="card.label">
        <el-card shadow="never" class="summary-card" @click="router.push(card.to)">
          <div class="sum-label">{{ card.label }}</div>
          <div class="sum-value">{{ card.value }}</div>
          <div class="sum-sub">{{ card.sub }}</div>
          <div class="sum-icon"><el-icon><component :is="card.icon" /></el-icon></div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 快捷入口（紧凑 pill） -->
    <div class="quick-pills">
      <div v-for="q in quickLinks" :key="q.path" class="quick-pill" @click="router.push(q.path)">
        <el-icon><component :is="q.icon" /></el-icon>
        <span>{{ q.title }}</span>
      </div>
    </div>

    <!-- 两栏主体 -->
    <el-row :gutter="16" class="main-row">
      <!-- 左列：日程时间轴 + 待办清单 -->
      <el-col :xs="24" :lg="14">
        <div class="col-inner">
          <!-- 今日日程：时间轴 -->
          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head">
                <b>今日日程</b>
                <span class="head-link" @click="router.push('/schedule')">管理日程 →</span>
              </div>
            </template>
            <el-empty v-if="todaySchedules.length === 0" description="今天没有日程安排" :image-size="60" />
            <el-timeline v-else class="day-timeline">
              <el-timeline-item
                v-for="s in todaySchedules"
                :key="s.id"
                :timestamp="s.startTime?.slice(11, 16)"
                :color="timelineColor[s.status] || '#d9dafb'"
                :hollow="s.status === 0"
                placement="top"
              >
                <div class="tl-row" @click="router.push('/schedule')">
                  <span class="tl-title">{{ s.title }}</span>
                  <el-tag size="small" :type="scheduleStatusType[s.status] || 'info'" effect="light">
                    {{ scheduleStatusText[s.status] || '待开始' }}
                  </el-tag>
                </div>
              </el-timeline-item>
            </el-timeline>
            <div v-if="todayCount > todaySchedules.length" class="more-hint">
              还有 {{ todayCount - todaySchedules.length }} 条日程 · 前往管理查看
            </div>
          </el-card>

          <!-- 待办清单：进度条 + 可勾选列表 -->
          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head">
                <b>待办清单</b>
                <span class="head-link" @click="router.push('/schedule')">全部 →</span>
              </div>
            </template>
            <div v-if="todoTotal > 0" class="progress-wrap">
              <el-progress
                class="progress-bar"
                :percentage="todoRate"
                :stroke-width="10"
                :show-text="false"
              />
              <span class="progress-text">{{ todoRate }}% · {{ todoDone }}/{{ todoTotal }} 已完成</span>
            </div>
            <el-empty v-if="undoneTodos.length === 0" description="太棒了，待办全部完成" :image-size="60" />
            <div
              v-for="t in undoneTodos"
              :key="t.id"
              class="list-row todo-row"
              @click="router.push('/schedule')"
            >
              <span
                class="todo-check"
                :class="{ doing: togglingId === t.id }"
                title="标记完成"
                @click.stop="onToggleTodo(t)"
              >
                <el-icon v-if="togglingId === t.id" class="is-loading"><Loading /></el-icon>
              </span>
              <span class="row-title">{{ t.title }}</span>
              <el-tag size="small" :type="priorityType[t.priority] || 'info'">
                {{ priorityText[t.priority] || '低' }}
              </el-tag>
              <span v-if="t.dueDate" class="row-due" :class="{ overdue: isOverdue(t.dueDate) }">
                {{ t.dueDate.slice(5, 10) }} 截止
              </span>
            </div>
          </el-card>
        </div>
      </el-col>

      <!-- 右列：健康热力 + 最近通知 -->
      <el-col :xs="24" :lg="10">
        <div class="col-inner">
          <!-- 健康速览：近 7 天打卡热力 + 今日数据 -->
          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head">
                <b>健康打卡</b>
                <span class="head-link" @click="router.push('/health')">去打卡 →</span>
              </div>
            </template>
            <!-- 近 7 天热力点 -->
            <div class="heat-row">
              <div v-for="d in heatDays" :key="d.date" class="heat-cell">
                <span
                  class="heat-dot"
                  :class="{ on: d.checked, today: d.date === todayStr }"
                  :title="d.checked ? `${d.date} 已打卡` : `${d.date} 未打卡`"
                >
                  <el-icon v-if="d.checked" :size="12"><Check /></el-icon>
                </span>
                <span class="heat-week">{{ d.week }}</span>
              </div>
            </div>
            <div class="heat-caption">近 7 天打卡 {{ heatCheckedCount }}/7 天</div>
            <!-- 今日数据 -->
            <div v-if="checked && todayRecord" class="health-stats">
              <div class="health-stat">
                <div class="hs-label">睡眠</div>
                <div class="hs-value">{{ sleepText }}</div>
              </div>
              <div class="health-stat">
                <div class="hs-label">心情</div>
                <div class="hs-value">{{ moodText }}</div>
              </div>
              <div class="health-stat">
                <div class="hs-label">运动</div>
                <div class="hs-value">{{ exerciseText }}</div>
              </div>
            </div>
            <div v-else class="health-empty">
              <span>今天还没有打卡</span>
              <el-button type="primary" size="small" @click="router.push('/health')">去打卡</el-button>
            </div>
            <div v-if="lastRecordText" class="health-last">{{ lastRecordText }}</div>
          </el-card>

          <!-- 最近通知 -->
          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head">
                <b>最近通知</b>
                <span class="notice-hint">更多见右上角铃铛</span>
              </div>
            </template>
            <el-empty v-if="notices.length === 0" description="暂无通知" :image-size="60" />
            <div v-for="n in notices" :key="n.id" class="notice-item" :class="{ unread: !n.isRead }">
              <el-tag size="small" :type="n.source === 'butler' ? 'success' : 'info'">
                {{ n.source === 'butler' ? '管家' : '系统' }}
              </el-tag>
              <span class="notice-title">{{ n.title }}</span>
              <span class="notice-time">{{ n.createdAt?.replace('T', ' ').slice(5, 16) }}</span>
            </div>
          </el-card>
        </div>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import {
  Calendar, Wallet, CircleCheck, List, ChatDotRound, Notebook, TrendCharts, User,
  Check, Loading,
} from '@element-plus/icons-vue'
import { ElMessage } from 'element-plus'
import { listDay, type Schedule } from '../api/schedule'
import { listTodos, todoStats, toggleTodo, type Todo } from '../api/todo'
import { getToday, listRecent, type HealthRecord } from '../api/health'
import { getSummary } from '../api/statistics'
import { getSummary as getExpenseSummary } from '../api/expense'
import { listNotifications, type NotificationItem } from '../api/notification'
import { useUserStore } from '../stores/user'

const router = useRouter()
const userStore = useUserStore()
const loading = ref(true)

const fmt = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
const todayStr = fmt(new Date())

const todayCount = ref(0)
const todoRate = ref(0)
const todoDone = ref(0)
const todoTotal = ref(0)
const checked = ref(false)
const monthExpense = ref<string>('0')
const budgetRemain = ref<string>('')
const hasBudget = ref(false)
const notices = ref<NotificationItem[]>([])
const todaySchedules = ref<Schedule[]>([])
const undoneTodos = ref<Todo[]>([])
const todayRecord = ref<HealthRecord | null>(null)
const lastRecord = ref<HealthRecord | null>(null)
const recentRecords = ref<HealthRecord[]>([])
const togglingId = ref<number | null>(null)

const nickname = computed(() => userStore.userInfo?.nickname || userStore.userInfo?.username || '朋友')

const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 12) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

const todayText = computed(() => {
  const d = new Date()
  const week = ['日', '一', '二', '三', '四', '五', '六'][d.getDay()]
  return `${d.getMonth() + 1} 月 ${d.getDate()} 日 · 星期${week}`
})

// 四模块概览卡（带副标题，信息密度更高）
const cards = computed(() => [
  {
    label: '今日日程',
    value: `${todayCount.value} 个`,
    sub: todayCount.value > 0 ? scheduleSubText.value : '点击安排今天',
    icon: Calendar, to: '/schedule',
  },
  {
    label: '待办完成率',
    value: todoTotal.value > 0 ? `${todoRate.value}%` : '暂无待办',
    sub: todoTotal.value > 0 ? `已完成 ${todoDone.value}/${todoTotal.value}` : '添加第一项待办',
    icon: List, to: '/schedule',
  },
  {
    label: '今日打卡',
    value: checked.value ? '已完成' : '未打卡',
    sub: healthSubText.value,
    icon: CircleCheck, to: '/health',
  },
  {
    label: '本月支出',
    value: `¥${monthExpense.value}`,
    sub: hasBudget.value ? `预算剩余 ¥${budgetRemain.value}` : '点击查看明细',
    icon: Wallet, to: '/expense',
  },
])

const allSchedules = ref<Schedule[]>([])

// 今日日程状态分布副标题
const scheduleSubText = computed(() => {
  const map: Record<number, number> = {}
  for (const s of allSchedules.value) map[s.status] = (map[s.status] || 0) + 1
  const parts: string[] = []
  if (map[1]) parts.push(`进行中 ${map[1]}`)
  if (map[0]) parts.push(`待开始 ${map[0]}`)
  if (map[2]) parts.push(`已完成 ${map[2]}`)
  return parts.join(' · ') || '今日无日程'
})

const healthSubText = computed(() => {
  const r = todayRecord.value
  if (!checked.value || !r) return '记得记录今天的状态'
  const parts: string[] = []
  if (r.sleepHours != null) parts.push(`睡 ${r.sleepHours}h`)
  if (r.exerciseMinutes != null) parts.push(`动 ${r.exerciseMinutes}min`)
  return parts.join(' · ') || '今日已记录'
})

const quickLinks = [
  { path: '/schedule', title: '日程待办', icon: Calendar },
  { path: '/diary', title: '日记随笔', icon: Notebook },
  { path: '/expense', title: '消费记账', icon: Wallet },
  { path: '/health', title: '健康打卡', icon: CircleCheck },
  { path: '/stats', title: '统计报表', icon: TrendCharts },
  { path: '/ai', title: 'AI助手中心', icon: ChatDotRound },
  { path: '/profile', title: '个人设置', icon: User },
]

// 日程状态：0待开始 1进行中 2完成 3取消
const scheduleStatusText: Record<number, string> = { 0: '待开始', 1: '进行中', 2: '完成', 3: '取消' }
const scheduleStatusType: Record<number, 'info' | 'warning' | 'success' | 'danger'> = {
  0: 'info', 1: 'warning', 2: 'success', 3: 'danger',
}
// 时间轴节点颜色按状态
const timelineColor: Record<number, string> = {
  0: '#c6c9e8', 1: '#6366f1', 2: '#67c23a', 3: '#f89898',
}

// 待办优先级：0低 1中 2高
const priorityText: Record<number, string> = { 0: '低', 1: '中', 2: '高' }
const priorityType: Record<number, 'info' | 'warning' | 'danger'> = { 0: 'info', 1: 'warning', 2: 'danger' }

const sleepText = computed(() =>
  todayRecord.value?.sleepHours != null ? `${todayRecord.value.sleepHours} 小时` : '未记录')
const moodText = computed(() =>
  todayRecord.value?.moodLevel != null ? `${todayRecord.value.moodLevel}/5` : '未记录')
const exerciseText = computed(() =>
  todayRecord.value?.exerciseMinutes != null ? `${todayRecord.value.exerciseMinutes} 分钟` : '未记录')

// 最近一次打卡摘要（与今日重复时不再显示）
const lastRecordText = computed(() => {
  const r = lastRecord.value
  if (!r || r.recordDate === todayStr) return ''
  const parts: string[] = []
  if (r.sleepHours != null) parts.push(`睡眠 ${r.sleepHours} 小时`)
  if (r.moodLevel != null) parts.push(`心情 ${r.moodLevel}/5`)
  if (r.exerciseMinutes != null) parts.push(`运动 ${r.exerciseMinutes} 分钟`)
  return parts.length > 0 ? `最近一次打卡（${r.recordDate.slice(5, 10)}）：${parts.join(' · ')}` : ''
})

// 近 7 天热力序列（正序，今天在最后）
const weekNames = ['日', '一', '二', '三', '四', '五', '六']
const heatDays = computed(() => {
  const days: { date: string; week: string; checked: boolean }[] = []
  const checkedDates = new Set(recentRecords.value.map((r) => r.recordDate))
  for (let i = 6; i >= 0; i--) {
    const d = new Date()
    d.setDate(d.getDate() - i)
    const date = fmt(d)
    days.push({ date, week: weekNames[d.getDay()], checked: checkedDates.has(date) })
  }
  return days
})
const heatCheckedCount = computed(() => heatDays.value.filter((d) => d.checked).length)

function isOverdue(due: string) {
  return due.slice(0, 10) < todayStr
}

// 勾选完成待办（乐观更新 + 失败回滚提示）
async function onToggleTodo(t: Todo) {
  if (togglingId.value) return
  togglingId.value = t.id
  try {
    await toggleTodo(t.id)
    undoneTodos.value = undoneTodos.value.filter((x) => x.id !== t.id)
    todoDone.value += 1
    todoTotal.value = Math.max(todoTotal.value, todoDone.value)
    todoRate.value = todoTotal.value > 0 ? Math.round((todoDone.value / todoTotal.value) * 100) : 0
    ElMessage.success('已完成：' + t.title)
  } catch {
    ElMessage.error('操作失败，请重试')
  } finally {
    togglingId.value = null
  }
}

onMounted(async () => {
  const monthStart = `${todayStr.slice(0, 7)}-01`

  const [schedules, stats, undone, health, recent, summary, expenseSum, notifications] = await Promise.allSettled([
    listDay(todayStr),
    todoStats(),
    listTodos(0),
    getToday(),
    listRecent(7),
    getSummary(monthStart, todayStr),
    getExpenseSummary(),
    listNotifications(1),
  ])
  if (schedules.status === 'fulfilled') {
    allSchedules.value = [...schedules.value]
      .sort((a, b) => (a.startTime || '').localeCompare(b.startTime || ''))
    todayCount.value = allSchedules.value.length
    todaySchedules.value = allSchedules.value.slice(0, 5)
  }
  if (stats.status === 'fulfilled') {
    todoRate.value = stats.value.rate
    todoDone.value = stats.value.done
    todoTotal.value = stats.value.total
  }
  if (undone.status === 'fulfilled') {
    undoneTodos.value = undone.value.filter((t) => t.status === 0).slice(0, 5)
  }
  if (health.status === 'fulfilled') {
    checked.value = health.value.checked
    todayRecord.value = health.value.record
  }
  if (recent.status === 'fulfilled') {
    recentRecords.value = recent.value
    if (recent.value.length > 0) {
      lastRecord.value = [...recent.value]
        .sort((a, b) => (b.recordDate || '').localeCompare(a.recordDate || ''))[0]
    }
  }
  if (summary.status === 'fulfilled') {
    const exp = Number(summary.value.overview.expense || 0)
    monthExpense.value = exp % 1 === 0 ? String(exp) : exp.toFixed(2)
  }
  if (expenseSum.status === 'fulfilled' && expenseSum.value?.totalBudget > 0) {
    hasBudget.value = true
    const rem = Number(expenseSum.value.remaining || 0)
    budgetRemain.value = rem % 1 === 0 ? String(rem) : rem.toFixed(2)
  }
  if (notifications.status === 'fulfilled') notices.value = notifications.value.list.slice(0, 5)
  loading.value = false
})
</script>

<style scoped>
/* 横幅：左右布局 + 关键数字 chips */
.banner-flex {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 16px;
  flex-wrap: wrap;
}

.banner-chips {
  display: flex;
  gap: 10px;
}

.banner-chip {
  display: flex;
  flex-direction: column;
  align-items: center;
  padding: 8px 18px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.16);
  backdrop-filter: blur(4px);
  min-width: 84px;
}

.chip-num {
  font-size: 18px;
  font-weight: 700;
  line-height: 1.2;
}

.chip-label {
  font-size: 12px;
  opacity: 0.85;
  margin-top: 2px;
}

/* 概览卡副标题 */
.sum-sub {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 4px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  padding-right: 52px;
}

.summary-card .sum-value {
  margin-top: 4px;
}

/* 快捷入口 pill */
.quick-pills {
  display: flex;
  flex-wrap: wrap;
  gap: 10px;
  margin-top: 16px;
}

.quick-pill {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 8px 16px;
  border-radius: 999px;
  background: var(--brand-light-9);
  color: var(--brand-primary);
  font-size: 13px;
  font-weight: 600;
  cursor: pointer;
  transition: background 0.2s, color 0.2s;
}

.quick-pill:hover {
  background: var(--brand-gradient);
  color: #fff;
}

/* 两栏等高 */
.main-row {
  margin-top: 16px;
  align-items: stretch;
}

.col-inner {
  display: flex;
  flex-direction: column;
  gap: 16px;
  height: 100%;
}

.col-inner .block-card {
  flex: 1;
}

.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.head-link {
  font-size: 13px;
  color: var(--brand-primary);
  cursor: pointer;
  transition: opacity 0.2s;
}

.head-link:hover {
  opacity: 0.75;
}

/* 今日日程时间轴 */
.day-timeline {
  padding-left: 4px;
  padding-top: 4px;
}

.day-timeline :deep(.el-timeline-item__timestamp) {
  font-size: 13px;
  font-weight: 700;
  color: var(--brand-primary);
}

.tl-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 12px;
  border-radius: 10px;
  border: 1px solid #ebeef5;
  cursor: pointer;
  transition: background 0.2s, border-color 0.2s;
}

.tl-row:hover {
  background: var(--brand-light-9);
  border-color: var(--el-color-primary-light-7);
}

.tl-title {
  flex: 1;
  font-size: 13px;
  font-weight: 600;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}

.more-hint {
  margin-top: 4px;
  font-size: 12px;
  color: var(--text-secondary);
  text-align: center;
}

/* 通用列表行 */
.list-row {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  margin-bottom: 8px;
  border: 1px solid #ebeef5;
  cursor: pointer;
  transition: background 0.2s, border-color 0.2s;
}

.list-row:hover {
  background: var(--brand-light-9);
  border-color: var(--el-color-primary-light-7);
}

/* 待办勾选圈 */
.todo-check {
  width: 20px;
  height: 20px;
  border-radius: 50%;
  border: 2px solid #c6c9e8;
  flex-shrink: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  cursor: pointer;
  transition: all 0.2s;
}

.todo-check:hover {
  border-color: var(--brand-primary);
  background: var(--brand-light-9);
}

.todo-check.doing {
  border-color: var(--brand-primary);
  color: var(--brand-primary);
}

.row-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
}

.row-due {
  font-size: 12px;
  color: var(--text-secondary);
  flex-shrink: 0;
}

.row-due.overdue {
  color: #f56c6c;
  font-weight: 600;
}

/* 待办进度条 */
.progress-wrap {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-bottom: 12px;
}

.progress-bar {
  flex: 1;
}

.progress-text {
  font-size: 12px;
  color: var(--text-secondary);
  white-space: nowrap;
  flex-shrink: 0;
}

/* 健康热力 */
.heat-row {
  display: flex;
  justify-content: space-between;
  padding: 2px 6px;
}

.heat-cell {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
}

.heat-dot {
  width: 26px;
  height: 26px;
  border-radius: 50%;
  background: #eceef5;
  border: 1px solid #e0e2ef;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  transition: transform 0.15s;
}

.heat-dot.on {
  background: var(--brand-gradient);
  border-color: transparent;
}

.heat-dot.today {
  box-shadow: 0 0 0 2px rgba(99, 102, 241, 0.25);
}

.heat-cell:hover .heat-dot {
  transform: scale(1.12);
}

.heat-week {
  font-size: 11px;
  color: var(--text-secondary);
}

.heat-caption {
  font-size: 12px;
  color: var(--text-secondary);
  text-align: center;
  margin: 10px 0 14px;
  padding-bottom: 12px;
  border-bottom: 1px dashed #ebeef5;
}

/* 健康速览 */
.health-stats {
  display: flex;
  gap: 12px;
}

.health-stat {
  flex: 1;
  padding: 12px;
  border-radius: 10px;
  background: var(--brand-light-9);
  text-align: center;
}

.hs-label {
  font-size: 12px;
  color: var(--text-secondary);
  margin-bottom: 6px;
}

.hs-value {
  font-size: 15px;
  font-weight: 600;
  color: var(--brand-primary);
}

.health-empty {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 12px;
  padding: 10px 0;
  font-size: 13px;
  color: var(--text-secondary);
}

.health-last {
  margin-top: 12px;
  padding-top: 10px;
  border-top: 1px dashed #ebeef5;
  font-size: 12px;
  color: var(--text-secondary);
}

/* 通知 */
.notice-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 10px 12px;
  border-radius: 10px;
  margin-bottom: 8px;
  border: 1px solid #ebeef5;
}

.notice-item.unread {
  background: var(--brand-light-9);
  border-color: var(--el-color-primary-light-7);
}

.notice-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
  font-weight: 600;
}

.notice-time {
  font-size: 12px;
  color: var(--text-secondary);
  flex-shrink: 0;
}
</style>
