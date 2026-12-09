<template>
  <div class="schedule-page">
    <div class="page-banner">
      <h2>日程与待办</h2>
      <p>安排每一天，月历/周历视图 + 待办清单 + 到点提醒</p>
    </div>
    <div class="schedule-grid">
      <!-- 月历视图：格子自适应压缩，整月一屏放完 -->
      <el-card shadow="never" class="cal-card">
        <template #header>
          <div class="card-head">
            <b>{{ viewMode === 'month' ? '日程月历' : '日程周历' }}</b>
            <div class="head-ops">
              <template v-if="viewMode === 'week'">
                <el-tooltip content="上一周" placement="top">
                  <el-button size="small" :icon="ArrowLeft" circle @click="shiftWeek(-1)" />
                </el-tooltip>
                <el-button size="small" @click="backToThisWeek">本周</el-button>
                <el-tooltip content="下一周" placement="top">
                  <el-button size="small" :icon="ArrowRight" circle @click="shiftWeek(1)" />
                </el-tooltip>
              </template>
              <el-radio-group v-model="viewMode" size="small">
                <el-radio-button value="month">月历</el-radio-button>
                <el-radio-button value="week">周历</el-radio-button>
              </el-radio-group>
              <el-button type="primary" size="small" @click="openDialog()">新建日程</el-button>
            </div>
          </div>
        </template>
        <el-calendar v-if="viewMode === 'month'" v-model="selectedDate">
          <template #date-cell="{ data }">
            <div class="cell-day">
              <span>{{ Number(data.day.split('-')[2]) }}</span>
              <div class="cell-dots">
                <span v-for="s in schedulesByDay[data.day] || []" :key="s.id"
                  class="dot" :class="'st-' + s.status" :title="s.title"></span>
              </div>
            </div>
          </template>
        </el-calendar>
        <!-- 周历视图：7 天网格，点击日程块直接编辑 -->
        <div v-else class="week-grid">
          <div v-for="d in weekDays" :key="d.key" class="week-col"
            :class="{ today: d.key === todayKey, selected: d.key === selectedKey }">
            <div class="week-col-head" @click="selectWeekDay(d)">
              <span class="week-weekday">{{ d.label }}</span>
              <span class="week-date">{{ d.date.getMonth() + 1 }}/{{ d.date.getDate() }}</span>
            </div>
            <div class="week-col-body">
              <div v-for="s in weekSchedulesByDay[d.key] || []" :key="s.id" class="week-block"
                :class="'st-' + s.status" :title="s.title" @click="openDialog(s)">
                <div class="wb-time">{{ s.startTime.slice(11, 16) }}</div>
                <div class="wb-title">{{ s.title }}</div>
              </div>
            </div>
          </div>
        </div>
      </el-card>

      <!-- 当日日程 + 待办：自然填充右列，列表内部滚动 -->
      <div class="right-col">
        <el-card shadow="never" class="day-card">
          <template #header>
            <div class="card-head">
              <b>当日日程 · {{ formatDate(selectedDate) }}</b>
              <el-button size="small" @click="openDialog()">新增</el-button>
            </div>
          </template>
          <el-empty v-if="daySchedules.length === 0" description="当日无日程" :image-size="56" />
          <div v-else class="day-list">
            <div v-for="s in daySchedules" :key="s.id" class="sched-item">
              <div class="sched-main">
                <div class="sched-title">
                  <el-tag size="small" :type="statusType(s.status)">{{ statusText(s.status) }}</el-tag>
                  <span :class="{ done: s.status === 2 || s.status === 3 }">{{ s.title }}</span>
                </div>
                <div class="sched-time">
                  {{ s.startTime?.slice(11, 16) }}{{ s.endTime ? ' - ' + s.endTime.slice(11, 16) : '' }}
                  <span class="remind">提前 {{ s.remindMinutes }} 分钟提醒</span>
                </div>
                <div v-if="s.description" class="sched-desc">{{ s.description }}</div>
              </div>
              <div class="sched-ops">
                <el-button v-if="s.status === 0" size="small" type="primary" link @click="changeStatus(s, 1)">开始</el-button>
                <el-button v-if="s.status === 1" size="small" type="success" link @click="changeStatus(s, 2)">完成</el-button>
                <el-button v-if="s.status !== 3 && s.status !== 2" size="small" type="warning" link @click="changeStatus(s, 3)">取消</el-button>
                <el-button v-if="s.status === 0" size="small" link @click="openDialog(s)">编辑</el-button>
                <el-button size="small" type="danger" link @click="removeSchedule(s)">删除</el-button>
              </div>
            </div>
          </div>
        </el-card>

        <!-- 待办 -->
        <el-card shadow="never" class="todo-card">
          <template #header>
            <div class="card-head">
              <b>待办事项</b>
              <el-button size="small" @click="todoDialogVisible = true">新增</el-button>
            </div>
          </template>
          <!-- 页内完成度概览 -->
          <div class="todo-overview">
            <el-progress type="dashboard" :percentage="stats.rate" :width="72" :stroke-width="8"
              :color="stats.rate >= 80 ? '#67c23a' : '#6366f1'">
              <template #default>
                <span class="rate-num">{{ stats.rate }}%</span>
              </template>
            </el-progress>
            <div class="overview-text">
              <div>共 {{ stats.total }} 项 · 完成 {{ stats.done }} · 未完成 {{ stats.undone }}</div>
              <el-radio-group v-model="todoFilter" size="small" @change="loadTodos">
                <el-radio-button :value="-1">全部</el-radio-button>
                <el-radio-button :value="0">未完成</el-radio-button>
                <el-radio-button :value="1">已完成</el-radio-button>
              </el-radio-group>
            </div>
          </div>
          <el-empty v-if="todos.length === 0" description="暂无待办" :image-size="40" />
          <div v-else class="todo-list">
            <div v-for="t in sortedTodos" :key="t.id" class="todo-item" :class="{ overdue: isOverdue(t) }">
              <el-checkbox :model-value="t.status === 1" @change="toggleDone(t)" />
              <div class="todo-main">
                <span :class="{ done: t.status === 1 }">{{ t.title }}</span>
                <span class="todo-meta">
                  <el-tag size="small" :type="priorityType(t.priority)">{{ priorityText(t.priority) }}</el-tag>
                  <span v-if="t.dueDate" class="due" :class="{ 'due-overdue': isOverdue(t) }">截止 {{ t.dueDate }}</span>
                  <el-tag v-if="isOverdue(t)" size="small" type="danger" effect="plain">已过期</el-tag>
                </span>
              </div>
              <el-button size="small" type="danger" link @click="removeTodo(t)">删除</el-button>
            </div>
          </div>
        </el-card>
      </div>
    </div>

    <!-- 日程编辑对话框 -->
    <el-dialog v-model="dialogVisible" :title="editing ? '编辑日程' : '新建日程'" width="480px">
      <el-form label-width="90px">
        <el-form-item label="标题" required>
          <el-input v-model="form.title" placeholder="日程标题" maxlength="50" />
        </el-form-item>
        <el-form-item label="开始时间" required>
          <el-date-picker v-model="form.startTime" type="datetime" format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DDTHH:mm:ss" placeholder="选择开始时间" style="width: 100%" />
        </el-form-item>
        <el-form-item label="结束时间">
          <el-date-picker v-model="form.endTime" type="datetime" format="YYYY-MM-DD HH:mm"
            value-format="YYYY-MM-DDTHH:mm:ss" placeholder="可不填" style="width: 100%" />
        </el-form-item>
        <el-form-item label="提前提醒">
          <el-select v-model="form.remindMinutes" style="width: 100%">
            <el-option label="不提醒" :value="0" />
            <el-option label="提前 5 分钟" :value="5" />
            <el-option label="提前 15 分钟" :value="15" />
            <el-option label="提前 30 分钟" :value="30" />
            <el-option label="提前 60 分钟" :value="60" />
          </el-select>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="form.description" type="textarea" :rows="2" placeholder="备注（可选）" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveSchedule">保存</el-button>
      </template>
    </el-dialog>

    <!-- 待办新增对话框 -->
    <el-dialog v-model="todoDialogVisible" title="新增待办" width="420px">
      <el-form label-width="80px">
        <el-form-item label="标题" required>
          <el-input v-model="todoForm.title" placeholder="待办标题" maxlength="50" />
        </el-form-item>
        <el-form-item label="优先级">
          <el-select v-model="todoForm.priority" style="width: 100%">
            <el-option label="高" :value="2" />
            <el-option label="中" :value="1" />
            <el-option label="低" :value="0" />
          </el-select>
        </el-form-item>
        <el-form-item label="截止日期">
          <el-date-picker v-model="todoForm.dueDate" type="date" value-format="YYYY-MM-DD" placeholder="可不填" style="width: 100%" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="todoDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="saving" @click="saveTodo">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
defineOptions({ name: 'ScheduleView' })
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { ArrowLeft, ArrowRight } from '@element-plus/icons-vue'
import { confirmBox } from '../utils/confirm'
import {
  listMonth, listDay, listRange, createSchedule, updateSchedule, updateScheduleStatus, deleteSchedule,
  type Schedule, type ScheduleRequest,
} from '../api/schedule'
import {
  listTodos, todoStats, createTodo, toggleTodo, deleteTodo,
  type Todo, type TodoStats,
} from '../api/todo'

const selectedDate = ref(new Date())
const monthSchedules = ref<Schedule[]>([])
const daySchedules = ref<Schedule[]>([])
const todos = ref<Todo[]>([])
const stats = ref<TodoStats>({ total: 0, done: 0, undone: 0, rate: 0 })
const todoFilter = ref(-1)

const dialogVisible = ref(false)
const todoDialogVisible = ref(false)
const saving = ref(false)
const editing = ref<Schedule | null>(null)

const form = reactive<ScheduleRequest>({ title: '', description: '', startTime: '', endTime: '', remindMinutes: 15 })
const todoForm = reactive<{ title: string; priority: number; dueDate?: string }>({ title: '', priority: 1 })

function fmtDate(d: Date): string {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

function fmtMonth(d: Date): string {
  return fmtDate(d).slice(0, 7)
}

const formatDate = computed(() => (d: Date) => fmtDate(d))

/** 按日期分组的月历数据 */
const schedulesByDay = computed<Record<string, Schedule[]>>(() => {
  const map: Record<string, Schedule[]> = {}
  for (const s of monthSchedules.value) {
    const day = s.startTime.slice(0, 10)
    ;(map[day] = map[day] || []).push(s)
  }
  return map
})

async function loadMonth() {
  monthSchedules.value = await listMonth(fmtMonth(selectedDate.value))
}

async function loadDay() {
  daySchedules.value = await listDay(fmtDate(selectedDate.value))
}

/** ---- 周历视图 ---- */
const viewMode = ref<'month' | 'week'>('month')
const weekStart = ref(mondayOf(new Date()))
const weekSchedules = ref<Schedule[]>([])
const weekdayLabels = ['周一', '周二', '周三', '周四', '周五', '周六', '周日']
const todayKey = fmtDate(new Date())
const selectedKey = computed(() => fmtDate(selectedDate.value))

/** 取某天所在周的周一 0 点 */
function mondayOf(d: Date): Date {
  const m = new Date(d.getFullYear(), d.getMonth(), d.getDate())
  m.setDate(m.getDate() - ((m.getDay() + 6) % 7))
  return m
}

const weekDays = computed(() => {
  const arr: { date: Date; key: string; label: string }[] = []
  for (let i = 0; i < 7; i++) {
    const d = new Date(weekStart.value)
    d.setDate(d.getDate() + i)
    arr.push({ date: d, key: fmtDate(d), label: weekdayLabels[i] })
  }
  return arr
})

const weekSchedulesByDay = computed<Record<string, Schedule[]>>(() => {
  const map: Record<string, Schedule[]> = {}
  for (const s of weekSchedules.value) {
    const day = s.startTime.slice(0, 10)
    ;(map[day] = map[day] || []).push(s)
  }
  return map
})

async function loadWeek() {
  const end = new Date(weekStart.value)
  end.setDate(end.getDate() + 7)
  weekSchedules.value = await listRange(fmtDate(weekStart.value), fmtDate(end))
}

function shiftWeek(delta: number) {
  const next = new Date(weekStart.value)
  next.setDate(next.getDate() + delta * 7)
  weekStart.value = next
}

function backToThisWeek() {
  const target = mondayOf(new Date())
  if (fmtDate(target) === fmtDate(weekStart.value)) {
    loadWeek()
  } else {
    weekStart.value = target
  }
}

/** 点击周历列头：右侧当日清单联动刷新 */
function selectWeekDay(d: { date: Date }) {
  selectedDate.value = d.date
}

// 切到周历：以当前选中日期所在周初始化；切回来重进同一周也要刷新数据
watch(viewMode, (m) => {
  if (m === 'week') {
    const target = mondayOf(selectedDate.value)
    if (fmtDate(target) !== fmtDate(weekStart.value)) weekStart.value = target
    else loadWeek()
  }
})

watch(weekStart, () => {
  if (viewMode.value === 'week') loadWeek()
})

async function loadTodos() {
  todos.value = await listTodos(todoFilter.value === -1 ? undefined : todoFilter.value)
  stats.value = await todoStats()
}

/** 今日之前截止且未完成的待办视为过期：标红 + 置顶排序 */
function isOverdue(t: Todo): boolean {
  return t.status === 0 && !!t.dueDate && t.dueDate < todayKey
}
const sortedTodos = computed(() => {
  const rank = (t: Todo) => (isOverdue(t) ? 0 : t.status === 1 ? 2 : 1)
  return [...todos.value].sort((a, b) => rank(a) - rank(b))
})

watch(selectedDate, () => {
  loadMonth()
  loadDay()
})

onMounted(() => {
  loadMonth()
  loadDay()
  loadTodos()
})

function openDialog(s?: Schedule) {
  editing.value = s || null
  if (s) {
    Object.assign(form, {
      title: s.title,
      description: s.description || '',
      startTime: s.startTime,
      endTime: s.endTime || '',
      remindMinutes: s.remindMinutes,
    })
  } else {
    const d = selectedDate.value
    const hh = String(new Date().getHours()).padStart(2, '0')
    Object.assign(form, {
      title: '',
      description: '',
      startTime: `${fmtDate(d)}T${hh}:00:00`,
      endTime: '',
      remindMinutes: 15,
    })
  }
  dialogVisible.value = true
}

async function saveSchedule() {
  if (!form.title.trim()) {
    ElMessage.warning('请填写日程标题')
    return
  }
  saving.value = true
  try {
    if (editing.value) {
      await updateSchedule(editing.value.id, { ...form })
    } else {
      await createSchedule({ ...form })
    }
    ElMessage.success('已保存')
    dialogVisible.value = false
    loadMonth()
    loadDay()
    if (viewMode.value === 'week') loadWeek()
  } finally {
    saving.value = false
  }
}

async function changeStatus(s: Schedule, status: number) {
  await updateScheduleStatus(s.id, status)
  loadMonth()
  loadDay()
  if (viewMode.value === 'week') loadWeek()
}

async function removeSchedule(s: Schedule) {
  if (!(await confirmBox(`删除日程「${s.title}」？`, '提示', { type: 'warning' }))) return
  await deleteSchedule(s.id)
  ElMessage.success('已删除')
  loadMonth()
  loadDay()
  if (viewMode.value === 'week') loadWeek()
}

async function saveTodo() {
  if (!todoForm.title.trim()) {
    ElMessage.warning('请填写待办标题')
    return
  }
  saving.value = true
  try {
    await createTodo({ ...todoForm })
    ElMessage.success('已添加')
    todoDialogVisible.value = false
    todoForm.title = ''
    loadTodos()
  } finally {
    saving.value = false
  }
}

async function toggleDone(t: Todo) {
  await toggleTodo(t.id)
  loadTodos()
}

async function removeTodo(t: Todo) {
  if (!(await confirmBox(`删除待办「${t.title}」？`, '提示', { type: 'warning' }))) return
  await deleteTodo(t.id)
  ElMessage.success('已删除')
  loadTodos()
}

function statusText(st: number) {
  return ['待开始', '进行中', '完成', '已取消'][st]
}
function statusType(st: number) {
  return ['info', 'primary', 'success', 'danger'][st] as 'info' | 'primary' | 'success' | 'danger'
}
function priorityText(p: number) {
  return ['低', '中', '高'][p]
}
function priorityType(p: number) {
  return ['info', 'warning', 'danger'][p] as 'info' | 'warning' | 'danger'
}
</script>

<style scoped>
/* 页面锁定视口高度：banner 固定 + 模块区占满剩余空间，页面不滚动 */
.schedule-page {
  height: 100%;
  display: flex;
  flex-direction: column;
  gap: 14px;
  overflow: hidden;
  padding: 4px;
}
.schedule-grid {
  flex: 1;
  min-height: 0;
  display: flex;
  gap: 16px;
}

/* ---- 月历卡：格子自适应压缩，整月一屏放完 ---- */
.cal-card {
  flex: 1 1 0;
  min-width: 0;
  display: flex;
  flex-direction: column;
}
.cal-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.cal-card :deep(.el-calendar) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  width: 100%;
}
.cal-card :deep(.el-calendar__header) {
  padding-bottom: 10px;
}
.cal-card :deep(.el-calendar__body) {
  flex: 1;
  min-height: 0;
  padding: 0;
}
.cal-card :deep(.el-calendar-table) {
  height: 100%;
}
.cal-card :deep(.el-calendar-table thead th) {
  padding: 6px 0;
  font-size: 13px;
}
/* 格子高度由剩余空间均分：5 行月自动加高、6 行月自动压缩 */
.cal-card :deep(.el-calendar-table .el-calendar-day) {
  height: 100%;
  min-height: 0;
  padding: 4px 6px;
}
.cell-day {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 3px;
}
.cell-day > span {
  font-size: 13px;
}
.cell-dots {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 3px;
  max-width: 100%;
  overflow: hidden;
}
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  display: inline-block;
}
.dot.st-0 {
  background: var(--text-secondary);
}
.dot.st-1 {
  background: var(--brand-primary);
}
.dot.st-2 {
  background: #67c23a;
}
.dot.st-3 {
  background: #f56c6c;
}

/* ---- 周历视图：7 天网格 ---- */
.head-ops {
  display: flex;
  align-items: center;
  gap: 8px;
}
.week-grid {
  flex: 1;
  min-height: 0;
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 6px;
}
.week-col {
  min-height: 0;
  display: flex;
  flex-direction: column;
  border: 1px solid var(--border-soft);
  border-radius: 8px;
  background: var(--surface-card);
  overflow: hidden;
}
.week-col-head {
  padding: 6px 8px;
  display: flex;
  flex-direction: column;
  gap: 2px;
  cursor: pointer;
  background: var(--surface-soft);
  transition: background 0.2s;
}
.week-col-head:hover {
  background: var(--surface-dim);
}
.week-weekday {
  font-size: 12px;
  color: var(--el-text-color-secondary);
}
.week-date {
  font-size: 14px;
  font-weight: 600;
}
.week-col.today {
  border-color: var(--brand-primary);
}
.week-col.today .week-date {
  color: var(--brand-primary);
}
.week-col.selected {
  border-color: var(--brand-primary);
  box-shadow: 0 0 0 1px var(--brand-primary) inset;
}
.week-col-body {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  padding: 4px;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.week-block {
  padding: 4px 6px;
  border-radius: 6px;
  border-left: 3px solid;
  background: var(--surface-soft);
  cursor: pointer;
  transition: filter 0.15s;
}
.week-block:hover {
  filter: brightness(0.96);
}
.week-block.st-0 {
  border-color: var(--text-secondary);
}
.week-block.st-1 {
  border-color: var(--brand-primary);
}
.week-block.st-2 {
  border-color: #67c23a;
}
.week-block.st-3 {
  border-color: #f56c6c;
  opacity: 0.6;
}
.wb-time {
  font-size: 11px;
  color: var(--el-text-color-secondary);
}
.wb-title {
  font-size: 12px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* ---- 右列：当日日程自然高（有上限），待办卡填满剩余 ---- */
.right-col {
  flex: 1 1 0;
  min-width: 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.day-card {
  flex: 0 1 auto;
  max-height: 46%;
  display: flex;
  flex-direction: column;
  min-height: 150px;
}
.day-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
/* 空态：紧凑居中，不产生滚动条 */
.day-card :deep(.el-empty),
.todo-card :deep(.el-empty) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  justify-content: center;
  align-items: center;
  padding: 4px 0;
}
.day-card :deep(.el-empty__description),
.todo-card :deep(.el-empty__description) {
  margin-top: 6px;
}
.day-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}
.todo-card {
  flex: 1 1 0;
  min-height: 0;
  display: flex;
  flex-direction: column;
}
.todo-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.todo-overview {
  flex-shrink: 0;
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 4px 0 8px;
}
.todo-list {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
}

/* ---- 列表条目 ---- */
.sched-item {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  padding: 10px 4px;
  border-bottom: 1px solid #f0f0f0;
}
.sched-main {
  flex: 1;
  min-width: 0;
}
.sched-title {
  display: flex;
  align-items: center;
  gap: 8px;
  font-size: 14px;
}
.sched-title span {
  word-break: break-all;
}
.sched-title .done {
  text-decoration: line-through;
  color: var(--text-secondary);
}
.sched-time {
  font-size: 12px;
  color: var(--el-text-color-regular);
  margin-top: 4px;
}
.remind {
  color: var(--text-secondary);
  margin-left: 8px;
}
.sched-desc {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 4px;
}
.sched-ops {
  display: flex;
  flex-shrink: 0;
}
.todo-overview {
  display: flex;
  align-items: center;
  gap: 16px;
  padding: 4px 0 12px;
}
.rate-num {
  font-size: 14px;
  font-weight: 600;
}
.overview-text {
  display: flex;
  flex-direction: column;
  gap: 8px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}
.todo-item {
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 8px 4px;
  border-bottom: 1px solid #f0f0f0;
}
.todo-main {
  flex: 1;
  min-width: 0;
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.todo-main span {
  word-break: break-all;
}
.todo-main .done {
  text-decoration: line-through;
  color: var(--text-secondary);
}
.todo-meta {
  display: flex;
  align-items: center;
  gap: 8px;
}
.due {
  font-size: 12px;
  color: var(--text-secondary);
}
/* 过期未完成待办：红色截止时间 + 行底色提示 */
.todo-item.overdue {
  background: rgba(245, 108, 108, 0.07);
  border-radius: 6px;
}
.due-overdue {
  color: #f56c6c !important;
  font-weight: 600;
}
</style>
