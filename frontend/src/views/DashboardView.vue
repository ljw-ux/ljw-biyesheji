<template>
  <div class="dashboard" v-loading="loading">
    <!-- 欢迎横幅 -->
    <div class="page-banner">
      <h2>{{ greeting }}，{{ nickname }}！</h2>
      <p>{{ todayText }} · 今天也要元气满满地生活</p>
    </div>

    <!-- 概览卡 -->
    <el-row :gutter="16">
      <el-col :xs="12" :md="6" v-for="card in cards" :key="card.label">
        <el-card shadow="never" class="summary-card" @click="router.push(card.to)">
          <div class="sum-label">{{ card.label }}</div>
          <div class="sum-value">{{ card.value }}</div>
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
      <!-- 左列 -->
      <el-col :xs="24" :lg="12">
        <div class="col-inner">
          <!-- 今日日程 -->
          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head">
                <b>今日日程</b>
                <span class="head-link" @click="router.push('/schedule')">全部 →</span>
              </div>
            </template>
            <el-empty v-if="todaySchedules.length === 0" description="今天没有日程安排" :image-size="60" />
            <div
              v-for="s in todaySchedules"
              :key="s.id"
              class="list-row"
              @click="router.push('/schedule')"
            >
              <span class="row-time">{{ s.startTime?.slice(11, 16) }}</span>
              <span class="row-title">{{ s.title }}</span>
              <el-tag size="small" :type="scheduleStatusType[s.status] || 'info'">
                {{ scheduleStatusText[s.status] || '待开始' }}
              </el-tag>
            </div>
          </el-card>

          <!-- 待办进度 -->
          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head">
                <b>待办进度</b>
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
            <el-empty v-if="undoneTodos.length === 0" description="全部完成" :image-size="60" />
            <div
              v-for="t in undoneTodos"
              :key="t.id"
              class="list-row"
              @click="router.push('/schedule')"
            >
              <el-tag size="small" :type="priorityType[t.priority] || 'info'">
                {{ priorityText[t.priority] || '低' }}
              </el-tag>
              <span class="row-title">{{ t.title }}</span>
              <span v-if="t.dueDate" class="row-due">{{ t.dueDate.slice(5, 10) }} 截止</span>
            </div>
          </el-card>
        </div>
      </el-col>

      <!-- 右列 -->
      <el-col :xs="24" :lg="12">
        <div class="col-inner">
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

          <!-- 健康速览 -->
          <el-card shadow="never" class="block-card">
            <template #header>
              <div class="card-head"><b>健康速览</b></div>
            </template>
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
              <el-button type="primary" @click="router.push('/health')">去打卡</el-button>
            </div>
            <div v-if="lastRecordText" class="health-last">{{ lastRecordText }}</div>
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
} from '@element-plus/icons-vue'
import { listDay, type Schedule } from '../api/schedule'
import { listTodos, todoStats, type Todo } from '../api/todo'
import { getToday, listRecent, type HealthRecord } from '../api/health'
import { getSummary } from '../api/statistics'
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
const notices = ref<NotificationItem[]>([])
const todaySchedules = ref<Schedule[]>([])
const undoneTodos = ref<Todo[]>([])
const todayRecord = ref<HealthRecord | null>(null)
const lastRecord = ref<HealthRecord | null>(null)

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

const cards = computed(() => [
  { label: '今日日程', value: `${todayCount.value} 个`, icon: Calendar, to: '/schedule' },
  {
    label: '待办完成率',
    value: todoTotal.value > 0 ? `${todoRate.value}%` : '暂无待办',
    icon: List, to: '/schedule',
  },
  { label: '今日打卡', value: checked.value ? '已完成' : '未打卡', icon: CircleCheck, to: '/health' },
  { label: '本月支出', value: `¥${monthExpense.value}`, icon: Wallet, to: '/expense' },
])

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

onMounted(async () => {
  const monthStart = `${todayStr.slice(0, 7)}-01`

  const [schedules, stats, undone, health, recent, summary, notifications] = await Promise.allSettled([
    listDay(todayStr),
    todoStats(),
    listTodos(0),
    getToday(),
    listRecent(7),
    getSummary(monthStart, todayStr),
    listNotifications(1),
  ])
  if (schedules.status === 'fulfilled') {
    todayCount.value = schedules.value.length
    todaySchedules.value = [...schedules.value]
      .sort((a, b) => (a.startTime || '').localeCompare(b.startTime || ''))
      .slice(0, 5)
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
  if (recent.status === 'fulfilled' && recent.value.length > 0) {
    lastRecord.value = [...recent.value]
      .sort((a, b) => (b.recordDate || '').localeCompare(a.recordDate || ''))[0]
  }
  if (summary.status === 'fulfilled') {
    const exp = Number(summary.value.overview.expense || 0)
    monthExpense.value = exp % 1 === 0 ? String(exp) : exp.toFixed(2)
  }
  if (notifications.status === 'fulfilled') notices.value = notifications.value.list.slice(0, 5)
  loading.value = false
})
</script>

<style scoped>
.block-card {
  border-radius: var(--radius-lg);
  box-shadow: var(--shadow-card);
  border: none;
}

.block-card :deep(.el-card__body) {
  min-height: 180px;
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

.row-time {
  font-size: 13px;
  font-weight: 600;
  color: var(--brand-primary);
  flex-shrink: 0;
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
  padding: 16px 0;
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
