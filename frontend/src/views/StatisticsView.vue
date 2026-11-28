<template>
  <div class="stats-page">
    <!-- 顶部：时间范围 + 导出 -->
    <el-card shadow="never" class="toolbar">
      <div class="toolbar-row">
        <span class="toolbar-label">统计区间</span>
        <el-date-picker v-model="range" type="daterange" range-separator="至" start-placeholder="开始日期"
          end-placeholder="结束日期" value-format="YYYY-MM-DD" :clearable="false" style="width: 280px" />
        <el-button type="primary" :loading="loading" @click="load">查询</el-button>
        <el-button :loading="exporting" @click="doExport">导出 Excel</el-button>
        <span class="toolbar-tip">图表趋势固定展示近 6 个月</span>
      </div>
    </el-card>

    <!-- 总览卡 -->
    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="4" v-for="card in overviewCards" :key="card.label">
        <el-card shadow="never" class="summary-card">
          <div class="sum-label">{{ card.label }}</div>
          <div class="sum-value" :class="card.color">{{ card.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 图表 2x2 -->
    <el-row :gutter="16" style="margin-top: 16px">
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><b>消费分类占比</b></template>
          <div ref="pieRef" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><b>月度收支趋势（近 6 个月）</b></template>
          <div ref="trendRef" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><b>日程时段分布</b></template>
          <div ref="slotRef" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :span="12">
        <el-card shadow="never">
          <template #header><b>健康打卡完成率（近 6 个月）</b></template>
          <div ref="rateRef" class="chart-box" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { getSummary, exportUrl, type StatisticsSummary } from '../api/statistics'
import { useUserStore } from '../stores/user'

const userStore = useUserStore()
const monthStart = new Date()
monthStart.setDate(1)
const fmt = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

const range = ref<[string, string]>([fmt(monthStart), fmt(new Date())])
const loading = ref(false)
const exporting = ref(false)
const summary = ref<StatisticsSummary | null>(null)

const pieRef = ref<HTMLDivElement>()
const trendRef = ref<HTMLDivElement>()
const slotRef = ref<HTMLDivElement>()
const rateRef = ref<HTMLDivElement>()

let pieChart: echarts.ECharts | null = null
let trendChart: echarts.ECharts | null = null
let slotChart: echarts.ECharts | null = null
let rateChart: echarts.ECharts | null = null

const overviewCards = computed(() => {
  const o = summary.value?.overview
  if (!o) return []
  const rate = o.todoTotal > 0 ? Math.round((o.todoDone / o.todoTotal) * 100) : 0
  return [
    { label: '区间收入', value: `+${o.income}`, color: 'income' },
    { label: '区间支出', value: `-${o.expense}`, color: 'expense' },
    { label: '打卡天数', value: `${o.checkinDays} 天`, color: '' },
    { label: '日程数', value: `${o.scheduleCount} 个`, color: '' },
    { label: '日记篇数', value: `${o.diaryCount} 篇`, color: '' },
    { label: '待办完成率', value: `${rate}%`, color: '' },
  ]
})

async function load() {
  loading.value = true
  try {
    summary.value = await getSummary(range.value[0], range.value[1])
    renderCharts()
  } finally {
    loading.value = false
  }
}

function doExport() {
  exporting.value = true
  // 下载走浏览器直连（query token 兜底），完成状态无法跟踪，做短暂 loading 提示
  window.open(exportUrl(range.value[0], range.value[1], userStore.token), '_blank')
  ElMessage.success('已开始下载')
  setTimeout(() => (exporting.value = false), 1500)
}

function renderCharts() {
  const s = summary.value
  if (!s) return

  // 消费分类占比饼图
  pieChart = pieChart || echarts.init(pieRef.value!)
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: {c} 元 ({d}%)' },
    legend: { bottom: 0, type: 'scroll' },
    series: [{
      type: 'pie', radius: ['38%', '65%'], center: ['50%', '45%'],
      itemStyle: { borderRadius: 6, borderColor: '#fff', borderWidth: 2 },
      label: { formatter: '{b}\n{d}%' },
      data: s.category.map(c => ({ name: c.name, value: Number(c.total) })),
    }],
  })

  // 月度收支趋势折线
  trendChart = trendChart || echarts.init(trendRef.value!)
  trendChart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { bottom: 0 },
    grid: { left: 50, right: 20, top: 30, bottom: 60 },
    xAxis: { type: 'category', data: s.expenseTrend.map(t => t.month) },
    yAxis: { type: 'value' },
    series: [
      { name: '收入', type: 'line', smooth: true, data: s.expenseTrend.map(t => Number(t.income)),
        lineStyle: { width: 3 }, itemStyle: { color: '#67c23a' } },
      { name: '支出', type: 'line', smooth: true, data: s.expenseTrend.map(t => Number(t.expense)),
        lineStyle: { width: 3 }, itemStyle: { color: '#f56c6c' }, areaStyle: { opacity: 0.08 } },
    ],
  })

  // 日程时段分布柱状
  slotChart = slotChart || echarts.init(slotRef.value!)
  slotChart.setOption({
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, top: 30, bottom: 30 },
    xAxis: { type: 'category', data: s.scheduleDist.map(p => p.slot) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [{
      type: 'bar', barWidth: 40, data: s.scheduleDist.map(p => p.count),
      itemStyle: { borderRadius: [6, 6, 0, 0], color: '#409eff' },
    }],
  })

  // 打卡完成率柱状
  rateChart = rateChart || echarts.init(rateRef.value!)
  rateChart.setOption({
    tooltip: {
      trigger: 'axis',
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params
        const r = s.checkinRate[p.dataIndex]
        return `${r.month}<br/>打卡 ${r.days}/${r.totalDays} 天（${r.rate}%）`
      },
    },
    grid: { left: 50, right: 20, top: 30, bottom: 30 },
    xAxis: { type: 'category', data: s.checkinRate.map(r => r.month) },
    yAxis: { type: 'value', max: 100, axisLabel: { formatter: '{value}%' } },
    series: [{
      type: 'bar', barWidth: 40, data: s.checkinRate.map(r => r.rate),
      itemStyle: { borderRadius: [6, 6, 0, 0], color: '#67c23a' },
      label: { show: true, position: 'top', formatter: '{c}%' },
    }],
  })
}

function onResize() {
  pieChart?.resize()
  trendChart?.resize()
  slotChart?.resize()
  rateChart?.resize()
}

onMounted(async () => {
  await load()
  window.addEventListener('resize', onResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  pieChart?.dispose()
  trendChart?.dispose()
  slotChart?.dispose()
  rateChart?.dispose()
})
</script>

<style scoped>
.toolbar-row {
  display: flex;
  align-items: center;
  gap: 12px;
}

.toolbar-label {
  font-weight: 600;
  color: #303133;
}

.toolbar-tip {
  margin-left: auto;
  color: #909399;
  font-size: 12px;
}

.summary-card {
  text-align: center;
}

.sum-label {
  color: #909399;
  font-size: 13px;
}

.sum-value {
  font-size: 22px;
  font-weight: 700;
  margin-top: 6px;
}

.sum-value.income {
  color: #67c23a;
}

.sum-value.expense {
  color: #f56c6c;
}

.chart-box {
  height: 300px;
  width: 100%;
}
</style>
