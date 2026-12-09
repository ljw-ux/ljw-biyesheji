<template>
  <div class="health-page">
    <div class="page-banner">
      <h2>健康打卡</h2>
      <p>运动 / 饮食 / 睡眠 / 心情，每日四维打卡与规律提醒</p>
    </div>
    <el-row :gutter="16">
      <!-- 今日打卡 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="checkin-card">
          <template #header>
            <div class="card-head">
              <b>今日打卡 · {{ today }}</b>
              <el-tag v-if="todayRecord" type="success" size="small">已打卡</el-tag>
              <el-tag v-else type="info" size="small">未打卡</el-tag>
            </div>
          </template>

          <!-- 运动明细 -->
          <div class="sec-title">
            <el-icon><Stopwatch /></el-icon>
            <span>运动</span>
            <span class="sec-extra" v-if="form.exercises.length > 0">共 {{ totalMinutes }} 分钟</span>
            <el-button size="small" text type="primary" class="sec-add" @click="addExercise">+ 添加运动</el-button>
          </div>
          <div v-if="form.exercises.length === 0" class="zero-tip">今天没安排运动？添加一项记录吧</div>
          <div v-for="(ex, i) in form.exercises" :key="i" class="ex-row">
            <el-input v-model="ex.name" placeholder="运动名称，如 跑步/游泳/力量训练" maxlength="20" class="ex-name" />
            <el-input-number v-model="ex.minutes" :min="1" :max="600" :step="5" controls-position="right" class="ex-min" />
            <span class="ex-unit">分钟</span>
            <el-button :icon="CircleCloseFilled" text type="danger" @click="form.exercises.splice(i, 1)" />
          </div>

          <!-- 饮食三餐 -->
          <div class="sec-title">
            <el-icon><Food /></el-icon>
            <span>饮食</span>
          </div>
          <div class="meal-grid">
            <div v-for="meal in MEALS" :key="meal.key" class="meal-row">
              <span class="meal-label">{{ meal.label }}</span>
              <span class="meal-tags">
                <el-tag v-for="(food, i) in form.diet[meal.key]" :key="i" closable size="small"
                  @close="form.diet[meal.key].splice(i, 1)">{{ food }}</el-tag>
                <el-input v-model="mealInput[meal.key]" size="small" class="meal-input"
                  :placeholder="form.diet[meal.key].length ? '继续添加' : meal.placeholder"
                  @keyup.enter="addFood(meal.key)" />
                <el-button v-if="mealInput[meal.key]" size="small" text type="primary" @click="addFood(meal.key)">添加</el-button>
              </span>
            </div>
          </div>
          <el-input v-model="form.dietNote" placeholder="今日饮食总评（可选），如 少油少盐、下午喝了奶茶" maxlength="50" style="margin-top: 6px" />

          <!-- 睡眠 -->
          <div class="sec-title">
            <el-icon><Moon /></el-icon>
            <span>睡眠</span>
          </div>
          <div class="sleep-row">
            <span class="sleep-label">就寝</span>
            <el-time-select v-model="bedTimeStr" start="00:00" step="00:10" end="23:50" placeholder="选择" clearable class="sleep-time" />
            <span class="sleep-label">起床</span>
            <el-time-select v-model="wakeTimeStr" start="00:00" step="00:10" end="23:50" placeholder="选择" clearable class="sleep-time" />
            <span class="sleep-label">时长</span>
            <el-input-number v-if="!sleepAuto" v-model="form.sleepHours" :min="0" :max="24" :step="0.5"
              :precision="1" controls-position="right" class="sleep-hours" />
            <div v-else class="sleep-hours-text">{{ formatDuration(sleepMinutes ?? 0) }}</div>
            <span v-if="sleepAuto" class="sleep-auto">已自动计算</span>
          </div>

          <!-- 心情 -->
          <div class="sec-title">
            <el-icon><Sunny /></el-icon>
            <span>心情</span>
          </div>
          <div class="mood-row">
            <el-rate v-model="form.moodLevel" :max="5" />
            <el-radio-group v-model="form.moodTag" size="small" class="mood-tags">
              <el-radio-button v-for="tag in MOOD_TAGS" :key="tag" :value="tag">{{ tag }}</el-radio-button>
            </el-radio-group>
          </div>
          <el-input v-model="form.moodNote" placeholder="今天的心情怎么样？（可选备注）" maxlength="200" style="margin-top: 8px" />

          <div class="save-row">
            <el-button type="primary" :loading="saving" @click="saveCheckIn">
              {{ todayRecord ? '更新打卡' : '完成打卡' }}
            </el-button>
            <span class="tip">提醒阈值可在「个人中心 → 健康提醒阈值」调整</span>
          </div>
        </el-card>
      </el-col>

      <!-- 打卡日历热力 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="calendar-card">
          <template #header><b>打卡日历（{{ calendarMonth }}）</b></template>
          <div class="heatmap-head">
            <el-button size="small" @click="changeMonth(-1)">&lt; 上月</el-button>
            <el-button size="small" @click="calendarMonth = currentMonth; loadMonth()">今天</el-button>
            <el-button size="small" :disabled="calendarMonth >= currentMonth" @click="changeMonth(1)">下月 &gt;</el-button>
          </div>
          <div class="heatmap-week">
            <span v-for="w in ['日', '一', '二', '三', '四', '五', '六']" :key="w" class="wk">{{ w }}</span>
          </div>
          <div class="heatmap-grid">
            <div v-for="cell in calendarCells" :key="cell.key" class="hm-cell"
              :class="{ empty: !cell.date, filled: !!cell.record, clickable: !!cell.date }"
              :style="cell.record ? { background: heatColor(cell.record) } : {}"
              :title="cell.record ? `${cell.date}：${daySummary(cell.record)}` : cell.date || ''"
              @click="cell.date && openDayDetail(cell.date)">
              <span class="hm-day">{{ cell.date ? Number(cell.date.slice(8)) : '' }}</span>
              <span v-if="cell.record" class="hm-icon">
                {{ (cell.record.exerciseMinutes ?? 0) > 0 ? '🏃' : '' }}{{ cell.record.moodLevel && cell.record.moodLevel >= 4 ? '😊' : '' }}
              </span>
            </div>
          </div>
          <div class="legend">
            <span><i style="background:#1e7a4f"></i>打卡充分</span>
            <span><i style="background:#e6a23c"></i>部分记录</span>
            <span><i style="background:var(--surface-dim)"></i>未打卡</span>
          </div>
        </el-card>

      </el-col>
    </el-row>

    <!-- 当日打卡详情弹窗 -->
    <el-dialog v-model="dayDetailVisible" :title="`${dayDetailDate} 打卡详情`" width="420px">
      <template v-if="dayDetail">
        <div class="sec-title">
          <el-icon><Stopwatch /></el-icon>
          <span>运动</span>
        </div>
        <div v-if="detailExercises.length > 0" class="dt-ex-list">
          <div v-for="(ex, i) in detailExercises" :key="i" class="dt-ex-row">
            <span>{{ ex.name }}</span>
            <span class="dt-ex-min">{{ ex.minutes }} 分钟</span>
          </div>
        </div>
        <div v-else class="zero-tip">{{ (dayDetail.exerciseMinutes ?? 0) > 0 ? `共 ${dayDetail.exerciseMinutes} 分钟` : '未运动' }}</div>

        <div class="sec-title">
          <el-icon><Food /></el-icon>
          <span>饮食</span>
        </div>
        <div class="dt-meal-list">
          <div v-for="meal in MEALS" :key="meal.key" class="dt-meal-row">
            <span class="dt-meal-label">{{ meal.label }}</span>
            <span v-if="detailDiet[meal.key].length > 0" class="dt-meal-tags">
              <el-tag v-for="food in detailDiet[meal.key]" :key="food" size="small" type="success" effect="plain">{{ food }}</el-tag>
            </span>
            <span v-else class="dt-none">没记录</span>
          </div>
        </div>
        <div v-if="dayDetail.dietNote" class="dt-note">总评：{{ dayDetail.dietNote }}</div>

        <div class="sec-title">
          <el-icon><Moon /></el-icon>
          <span>睡眠</span>
        </div>
        <div class="dt-sleep">
          <template v-if="dayDetail.bedTime || dayDetail.wakeTime">
            就寝 {{ dayDetail.bedTime?.slice(0, 5) || '-' }} ~ 起床 {{ dayDetail.wakeTime?.slice(0, 5) || '-' }}
          </template>
          <template v-else>未记录起止时间</template>
          <span class="dt-sleep-hours">
            {{ dayDetail.sleepHours != null ? `时长 ${formatDuration(Math.round(dayDetail.sleepHours * 60))}` : '' }}
          </span>
        </div>

        <div class="sec-title">
          <el-icon><Sunny /></el-icon>
          <span>心情</span>
        </div>
        <div class="dt-mood">
          <el-rate :model-value="dayDetail.moodLevel" disabled size="small" />
          <el-tag v-if="dayDetail.moodTag" size="small" effect="plain">{{ dayDetail.moodTag }}</el-tag>
        </div>
        <div v-if="dayDetail.moodNote" class="dt-note">{{ dayDetail.moodNote }}</div>
      </template>
      <el-empty v-else description="这一天没有打卡记录" :image-size="80" />
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
defineOptions({ name: 'HealthView' })
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { CircleCloseFilled, Food, Moon, Stopwatch, Sunny } from '@element-plus/icons-vue'
import { checkIn, getToday, listMonth, parseDiet, parseExercises,
  exerciseSummary, type DietMap, type ExerciseItem, type HealthRecord } from '../api/health'

// 本地时区"今天"（不能用 toISOString，UTC 会导致凌晨 0-8 点记到昨天）
const now = new Date()
const pad = (x: number) => String(x).padStart(2, '0')
const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
const currentMonth = today.slice(0, 7)
const calendarMonth = ref(currentMonth)

const todayRecord = ref<HealthRecord | null>(null)
const monthRecords = ref<HealthRecord[]>([])
const saving = ref(false)

// 当日打卡详情弹窗（点击日历日期触发）
const dayDetailVisible = ref(false)
const dayDetailDate = ref('')
const dayDetail = ref<HealthRecord | null>(null)
const detailExercises = computed(() => parseExercises(dayDetail.value?.exercises))
const detailDiet = computed(() => parseDiet(dayDetail.value?.diet))

// 三餐分区定义
const MEALS = [
  { key: 'breakfast' as const, label: '早餐', placeholder: '如 包子、豆浆' },
  { key: 'lunch' as const, label: '午餐', placeholder: '如 米饭、青菜' },
  { key: 'dinner' as const, label: '晚餐', placeholder: '如 面条' },
  { key: 'snack' as const, label: '加餐', placeholder: '如 苹果、奶茶' },
]
// 心情标签快选
const MOOD_TAGS = ['开心', '平静', '疲惫', '焦虑', '低落']

interface ExItem { name: string; minutes: number }
const form = reactive<{
  exercises: ExItem[]
  diet: DietMap
  dietNote: string
  sleepHours: number | undefined
  moodLevel: number
  moodTag: string
  moodNote: string
}>({
  exercises: [],
  diet: { breakfast: [], lunch: [], dinner: [], snack: [] },
  dietNote: '',
  sleepHours: 0,
  moodLevel: 3,
  moodTag: '',
  moodNote: '',
})
const mealInput = reactive<Record<string, string>>({ breakfast: '', lunch: '', dinner: '', snack: '' })
const bedTimeStr = ref<string | null>(null)
const wakeTimeStr = ref<string | null>(null)

/** 运动明细合计分钟 */
const totalMinutes = computed(() =>
  form.exercises.reduce((sum, e) => sum + (e.minutes || 0), 0))

/** 就寝+起床算出的睡眠分钟数（null = 未同时填写，走手动模式） */
const sleepMinutes = computed<number | null>(() => {
  if (!bedTimeStr.value || !wakeTimeStr.value) return null
  const [bh, bm] = bedTimeStr.value.split(':').map(Number)
  const [wh, wm] = wakeTimeStr.value.split(':').map(Number)
  let minutes = (wh * 60 + wm) - (bh * 60 + bm)
  if (minutes <= 0) minutes += 24 * 60
  return minutes
})

/** 自动模式：就寝+起床都填（跨夜按次日起床处理） */
const sleepAuto = computed(() => sleepMinutes.value !== null)
function autoSleepHours(): number | undefined {
  return sleepMinutes.value == null ? undefined : Math.round(sleepMinutes.value / 6) / 10
}

/** 时长展示格式：X小时Y分钟，不足 1 小时只显示 Y 分钟 */
function formatDuration(totalMinutes: number): string {
  const h = Math.floor(totalMinutes / 60)
  const m = totalMinutes % 60
  if (h === 0) return `${m}分钟`
  return m === 0 ? `${h}小时` : `${h}小时${m}分钟`
}

// 就寝+起床都填时，前端即时同步自动算出的时长（后端入库也会覆盖计算，保持显示与实际一致）
watch(sleepMinutes, (m) => {
  if (m !== null) {
    form.sleepHours = autoSleepHours()
  }
})

function addExercise() {
  form.exercises.push({ name: '', minutes: 30 })
}

function addFood(key: string) {
  const v = (mealInput[key] || '').trim()
  if (!v) return
  const list = form.diet[key as keyof DietMap]
  if (list.length >= 10) {
    ElMessage.warning('这一餐最多记 10 项')
    return
  }
  list.push(v)
  mealInput[key] = ''
}

/** 日历格 tooltip：当日摘要 */
function daySummary(r: HealthRecord): string {
  const parts: string[] = []
  const ex = exerciseSummary(r.exercises)
  parts.push(ex ? `运动 ${ex}` : '未运动')
  if (r.sleepHours) parts.push(`睡眠 ${formatDuration(Math.round(r.sleepHours * 60))}`)
  const diet = dietSummary(r.diet)
  if (diet) parts.push(`饮食 ${diet}`)
  if (r.moodLevel) parts.push(`心情 ${r.moodLevel}分${r.moodTag ? `（${r.moodTag}）` : ''}`)
  return parts.join(' / ')
}

/** 三餐合并摘要："包子豆浆、米饭青菜、面条" */
function dietSummary(raw?: string | DietMap | null): string {
  const d = parseDiet(raw)
  const parts = [d.breakfast, d.lunch, d.dinner, d.snack].filter((arr) => arr.length > 0)
  return parts.map((arr) => arr.join('、')).join('、')
}

/** 日历格子：当月每天 + 前后补齐整周 */
const calendarCells = computed(() => {
  const [y, m] = calendarMonth.value.split('-').map(Number)
  const first = new Date(y, m - 1, 1)
  const daysInMonth = new Date(y, m, 0).getDate()
  const startPad = first.getDay()
  const byDate = new Map(monthRecords.value.map((r) => [r.recordDate.slice(0, 10), r]))
  const cells: { key: string; date: string | null; record?: HealthRecord }[] = []
  for (let i = 0; i < startPad; i++) {
    cells.push({ key: `pad-${i}`, date: null })
  }
  for (let d = 1; d <= daysInMonth; d++) {
    const date = `${calendarMonth.value}-${String(d).padStart(2, '0')}`
    cells.push({ key: date, date, record: byDate.get(date) })
  }
  return cells
})

function heatColor(r: HealthRecord): string {
  let score = 0
  if ((r.exerciseMinutes ?? 0) > 0) score++
  if ((r.sleepHours ?? 0) >= 7) score++
  if ((r.moodLevel ?? 0) >= 4) score++
  if ((r.dietNote ?? '').length > 0 || dietSummary(r.diet)) score++
  return ['#dcdfe6', '#f5dab1', '#fbc98a', '#95d475', '#1e7a4f'][score]
}

function changeMonth(delta: number) {
  const [y, m] = calendarMonth.value.split('-').map(Number)
  const d = new Date(y, m - 1 + delta, 1)
  calendarMonth.value = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
  loadMonth()
}

async function loadMonth() {
  monthRecords.value = await listMonth(calendarMonth.value)
}

/** 把已有记录回显到表单 */
function fillForm(r: HealthRecord) {
  form.exercises = parseExercises(r.exercises).map((e) => ({ ...e }))
  form.diet = parseDiet(r.diet)
  form.dietNote = r.dietNote ?? ''
  form.sleepHours = r.sleepHours ?? 0
  form.moodLevel = r.moodLevel ?? 3
  form.moodTag = r.moodTag ?? ''
  form.moodNote = r.moodNote ?? ''
  bedTimeStr.value = r.bedTime ? r.bedTime.slice(0, 5) : null
  wakeTimeStr.value = r.wakeTime ? r.wakeTime.slice(0, 5) : null
}

async function loadAll() {
  const t = await getToday()
  todayRecord.value = t.record
  if (t.record) {
    fillForm(t.record)
  }
  await loadMonth()
}

/** 点击日历日期：弹出当天打卡详情 */
function openDayDetail(date: string) {
  dayDetailDate.value = date
  dayDetail.value = monthRecords.value.find((r) => r.recordDate.slice(0, 10) === date) ?? null
  dayDetailVisible.value = true
}

async function saveCheckIn() {
  // 有明细行但名称为空/分钟非法的行剔除
  const items: ExerciseItem[] = form.exercises.filter((e) => e.name.trim() && e.minutes > 0)
  const dietPayload: DietMap = form.diet
  const hasDiet = MEALS.some((m) => dietPayload[m.key].length > 0)

  saving.value = true
  try {
    const saved = await checkIn({
      recordDate: today,
      exerciseMinutes: items.length > 0 ? totalMinutes.value : 0,
      sleepHours: form.sleepHours,
      moodLevel: form.moodLevel,
      dietNote: form.dietNote,
      exercises: items.length > 0 ? JSON.stringify(items) : undefined,
      diet: hasDiet ? JSON.stringify(dietPayload) : undefined,
      moodTag: form.moodTag || undefined,
      moodNote: form.moodNote || undefined,
      bedTime: bedTimeStr.value ? `${bedTimeStr.value}:00` : undefined,
      wakeTime: wakeTimeStr.value ? `${wakeTimeStr.value}:00` : undefined,
    })
    todayRecord.value = saved
    ElMessage.success(todayRecord.value ? '打卡已保存' : '打卡完成')
    await loadAll()
  } finally {
    saving.value = false
  }
}

onMounted(loadAll)
</script>

<style scoped>
/* 左右两列卡片高度齐平：col 等高（el-row 本身是 flex），卡片拉满列高 */
.health-page > .el-row > .el-col {
  display: flex;
}
.checkin-card,
.calendar-card {
  width: 100%;
}
.checkin-card :deep(.el-card__body) {
  padding-top: 14px;
}
.tip {
  font-size: 12px;
  color: var(--text-placeholder);
  margin-left: 10px;
}
/* 分区标题 */
.sec-title {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 14px;
  font-weight: 600;
  color: var(--text-primary);
  margin: 14px 0 10px;
}
.sec-title:first-of-type {
  margin-top: 4px;
}
.sec-extra {
  font-size: 12px;
  font-weight: 400;
  color: var(--brand-primary);
}
.sec-add {
  margin-left: auto;
}
.zero-tip {
  font-size: 12px;
  color: var(--text-placeholder);
  margin-bottom: 8px;
}
/* 运动明细行 */
.ex-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 8px;
}
.ex-name {
  flex: 1;
}
.ex-min {
  width: 120px;
}
.ex-unit {
  font-size: 12px;
  color: var(--text-secondary);
}
/* 饮食三餐行 */
/* 饮食 2×2 网格（早/午 + 晚/加餐 两两并排） */
.meal-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 8px 12px;
}
.meal-row {
  display: flex;
  align-items: flex-start;
  gap: 6px;
  min-width: 0;
}
.meal-label {
  width: 38px;
  font-size: 13px;
  color: var(--text-regular);
  line-height: 24px;
  flex-shrink: 0;
}
.meal-tags {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  flex: 1;
}
.meal-input {
  flex: 1;
  min-width: 0;
  max-width: 180px;
}
/* 睡眠行 */
.sleep-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.sleep-label {
  font-size: 13px;
  color: var(--text-regular);
}
.sleep-time {
  width: 110px;
}
.sleep-hours {
  width: 110px;
}
/* 自动计算时的只读时长展示（X小时Y分钟） */
.sleep-hours-text {
  min-width: 110px;
  height: 32px;
  line-height: 30px;
  padding: 0 12px;
  box-sizing: border-box;
  font-size: 14px;
  color: var(--text-regular);
  background: var(--el-fill-color-light);
  border: 1px solid var(--el-border-color);
  border-radius: var(--el-border-radius-base);
  white-space: nowrap;
}
.sleep-auto {
  font-size: 12px;
  color: var(--brand-primary);
}
/* 心情行 */
.mood-row {
  display: flex;
  align-items: center;
  gap: 14px;
  flex-wrap: wrap;
}
.mood-tags :deep(.el-radio-button__inner) {
  padding: 5px 12px;
}
/* 保存行 */
.save-row {
  margin-top: 16px;
  display: flex;
  align-items: center;
}
.mood-tag-mini {
  font-size: 12px;
  color: var(--brand-primary);
  margin-left: 4px;
}
/* 日历热力（保持原实现） */
.heatmap-head {
  display: flex;
  gap: 8px;
  margin-bottom: 10px;
}
.heatmap-week {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
  margin-bottom: 4px;
}
.wk {
  text-align: center;
  font-size: 12px;
  color: var(--text-secondary);
}
.heatmap-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
}
.hm-cell {
  aspect-ratio: 1.3;
  border-radius: 6px;
  background: var(--surface-soft);
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: var(--el-text-color-regular);
}
/* 有日期的格子可点击查看当日详情 */
.hm-cell.clickable {
  cursor: pointer;
}
.hm-cell.clickable:hover {
  outline: 2px solid var(--brand-primary);
  outline-offset: -1px;
}
.hm-cell.empty {
  background: transparent;
}
.hm-icon {
  font-size: 12px;
  line-height: 1;
}
.legend {
  display: flex;
  gap: 16px;
  margin-top: 10px;
  font-size: 12px;
  color: var(--text-secondary);
}
.legend i {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 3px;
  margin-right: 4px;
  vertical-align: middle;
}
/* 当日详情弹窗 */
.dt-ex-list {
  margin-top: 6px;
}
.dt-ex-row {
  display: flex;
  justify-content: space-between;
  font-size: 13px;
  color: var(--text-regular);
  padding: 4px 2px;
  border-bottom: 1px dashed var(--border-soft);
}
.dt-ex-row:last-child {
  border-bottom: none;
}
.dt-ex-min {
  color: var(--text-secondary);
}
.dt-meal-list {
  margin-top: 6px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.dt-meal-row {
  display: flex;
  align-items: flex-start;
  gap: 8px;
  font-size: 13px;
}
.dt-meal-label {
  width: 34px;
  flex-shrink: 0;
  color: var(--text-secondary);
}
.dt-meal-tags {
  display: flex;
  flex-wrap: wrap;
  gap: 4px;
}
.dt-none {
  color: var(--text-placeholder);
}
.dt-note {
  margin-top: 8px;
  font-size: 12px;
  color: var(--text-secondary);
  background: var(--page-bg);
  border-radius: 6px;
  padding: 6px 10px;
}
.dt-sleep {
  margin-top: 6px;
  font-size: 13px;
  color: var(--text-regular);
}
.dt-sleep-hours {
  margin-left: 10px;
  color: var(--text-secondary);
}
.dt-mood {
  margin-top: 6px;
  display: flex;
  align-items: center;
  gap: 8px;
}
</style>
