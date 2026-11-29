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

    <el-row :gutter="16" style="margin-top: 16px">
      <!-- 快捷入口 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="block-card">
          <template #header><b>快捷入口</b></template>
          <div class="quick-grid">
            <div v-for="q in quickLinks" :key="q.path" class="quick-item" @click="router.push(q.path)">
              <div class="quick-icon"><el-icon><component :is="q.icon" /></el-icon></div>
              <span>{{ q.title }}</span>
            </div>
          </div>
        </el-card>
      </el-col>

      <!-- 最近通知 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="block-card">
          <template #header>
            <div class="card-head">
              <b>最近通知</b>
              <span class="notice-hint">更多通知见右上角铃铛</span>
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
import { listDay } from '../api/schedule'
import { todoStats } from '../api/todo'
import { getToday } from '../api/health'
import { getSummary } from '../api/statistics'
import { listNotifications, type NotificationItem } from '../api/notification'
import { useUserStore } from '../stores/user'

const router = useRouter()
const userStore = useUserStore()
const loading = ref(true)

const todayCount = ref(0)
const todoRate = ref(0)
const todoDone = ref(0)
const todoTotal = ref(0)
const checked = ref(false)
const monthExpense = ref<string>('0')
const notices = ref<NotificationItem[]>([])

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

onMounted(async () => {
  const today = new Date()
  const fmt = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
  const monthStart = `${fmt(today).slice(0, 7)}-01`

  const [schedules, stats, health, summary, notifications] = await Promise.allSettled([
    listDay(fmt(today)),
    todoStats(),
    getToday(),
    getSummary(monthStart, fmt(today)),
    listNotifications(1),
  ])
  if (schedules.status === 'fulfilled') todayCount.value = schedules.value.length
  if (stats.status === 'fulfilled') {
    todoRate.value = stats.value.rate
    todoDone.value = stats.value.done
    todoTotal.value = stats.value.total
  }
  if (health.status === 'fulfilled') checked.value = health.value.checked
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
  min-height: 220px;
}

.quick-grid {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 12px;
}

.quick-item {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;
  padding: 14px 0;
  border-radius: 12px;
  cursor: pointer;
  transition: background 0.2s;
  font-size: 13px;
  color: var(--text-regular);
}

.quick-item:hover {
  background: var(--brand-light-9);
}

.quick-icon {
  width: 42px;
  height: 42px;
  border-radius: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--brand-light-9);
  color: var(--brand-primary);
  font-size: 20px;
}

.quick-item:hover .quick-icon {
  background: var(--brand-gradient);
  color: #fff;
}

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
