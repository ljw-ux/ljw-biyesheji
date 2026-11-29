<template>
  <div class="health-page">
    <div class="page-banner">
      <h2>健康打卡</h2>
      <p>运动 / 睡眠 / 心情 / 饮食，每日四维打卡与规律提醒</p>
    </div>
    <el-row :gutter="16">
      <!-- 今日打卡 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <b>今日打卡 · {{ today }}</b>
              <el-tag v-if="todayRecord" type="success" size="small">已打卡</el-tag>
              <el-tag v-else type="info" size="small">未打卡</el-tag>
            </div>
          </template>
          <el-form label-width="90px">
            <el-form-item label="运动时长">
              <el-slider v-model="form.exerciseMinutes" :min="0" :max="180" :step="10" show-input input-size="small" />
            </el-form-item>
            <el-form-item label="睡眠时长">
              <el-input-number v-model="form.sleepHours" :min="0" :max="24" :step="0.5" :precision="1" style="width: 100%" />
            </el-form-item>
            <el-form-item label="心情">
              <el-rate v-model="form.moodLevel" :max="5" show-score score-template="{value} 分" />
            </el-form-item>
            <el-form-item label="饮食">
              <el-input v-model="form.dietNote" placeholder="今天吃了什么？一句话记录" maxlength="50" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveCheckIn">
                {{ todayRecord ? '更新打卡' : '完成打卡' }}
              </el-button>
              <span class="tip">提醒阈值可在「个人设置 → 健康提醒阈值」调整</span>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <!-- 打卡日历热力 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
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
              :class="{ empty: !cell.date, filled: !!cell.record }"
              :style="cell.record ? { background: heatColor(cell.record) } : {}"
              :title="cell.record ? `${cell.date}：运动${cell.record.exerciseMinutes ?? 0}分/睡眠${cell.record.sleepHours ?? '-'}h/心情${cell.record.moodLevel ?? '-'}分` : cell.date || ''">
              <span class="hm-day">{{ cell.date ? Number(cell.date.slice(8)) : '' }}</span>
              <span v-if="cell.record" class="hm-icon">
                {{ (cell.record.exerciseMinutes ?? 0) > 0 ? '🏃' : '' }}{{ cell.record.moodLevel && cell.record.moodLevel >= 4 ? '😊' : '' }}
              </span>
            </div>
          </div>
          <div class="legend">
            <span><i style="background:#1e7a4f"></i>打卡充分</span>
            <span><i style="background:#e6a23c"></i>部分记录</span>
            <span><i style="background:#dcdfe6"></i>未打卡</span>
          </div>
        </el-card>

        <!-- 最近记录 -->
        <el-card shadow="never" style="margin-top: 16px">
          <template #header><b>最近 7 天记录</b></template>
          <el-table :data="recentRecords" size="small" style="width: 100%">
            <el-table-column prop="recordDate" label="日期" width="100" />
            <el-table-column label="运动" width="80">
              <template #default="{ row }">{{ row.exerciseMinutes ?? '-' }} 分钟</template>
            </el-table-column>
            <el-table-column label="睡眠" width="80">
              <template #default="{ row }">{{ row.sleepHours ?? '-' }} 小时</template>
            </el-table-column>
            <el-table-column label="心情" width="100">
              <template #default="{ row }"><el-rate :model-value="row.moodLevel" disabled size="small" /></template>
            </el-table-column>
            <el-table-column prop="dietNote" label="饮食" min-width="140">
              <template #default="{ row }">{{ row.dietNote || '-' }}</template>
            </el-table-column>
          </el-table>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { checkIn, getToday, listMonth, listRecent, type HealthRecord } from '../api/health'

// 本地时区"今天"（不能用 toISOString，UTC 会导致凌晨 0-8 点记到昨天）
const now = new Date()
const pad = (x: number) => String(x).padStart(2, '0')
const today = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
const currentMonth = today.slice(0, 7)
const calendarMonth = ref(currentMonth)

const todayRecord = ref<HealthRecord | null>(null)
const monthRecords = ref<HealthRecord[]>([])
const recentRecords = ref<HealthRecord[]>([])
const saving = ref(false)

const form = reactive<{ exerciseMinutes: number; sleepHours: number | undefined; moodLevel: number; dietNote: string }>({
  exerciseMinutes: 0, sleepHours: 7, moodLevel: 3, dietNote: '',
})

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
  if ((r.dietNote ?? '').length > 0) score++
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

async function loadAll() {
  const t = await getToday()
  todayRecord.value = t.record
  if (t.record) {
    Object.assign(form, {
      exerciseMinutes: t.record.exerciseMinutes ?? 0,
      sleepHours: t.record.sleepHours ?? undefined,
      moodLevel: t.record.moodLevel ?? 3,
      dietNote: t.record.dietNote ?? '',
    })
  }
  recentRecords.value = await listRecent(7)
  await loadMonth()
}

async function saveCheckIn() {
  saving.value = true
  try {
    const saved = await checkIn({
      recordDate: today,
      exerciseMinutes: form.exerciseMinutes,
      sleepHours: form.sleepHours,
      moodLevel: form.moodLevel,
      dietNote: form.dietNote,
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
.tip {
  font-size: 12px;
  color: #c0c4cc;
  margin-left: 10px;
}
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
  color: #909399;
}
.heatmap-grid {
  display: grid;
  grid-template-columns: repeat(7, 1fr);
  gap: 4px;
}
.hm-cell {
  aspect-ratio: 1.3;
  border-radius: 6px;
  background: #f0f2f5;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  color: #606266;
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
  color: #909399;
}
.legend i {
  display: inline-block;
  width: 10px;
  height: 10px;
  border-radius: 3px;
  margin-right: 4px;
  vertical-align: middle;
}
</style>
