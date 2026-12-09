<template>
  <div class="stats-page">
    <div class="page-banner">
      <h2>统计报表</h2>
      <p>多维度可视化统计，支持 Excel 导出（明细 + 汇总）</p>
    </div>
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
      <el-col :xs="12" :md="4" v-for="card in overviewCards" :key="card.label">
        <el-card shadow="never" class="summary-card">
          <div class="sum-label">{{ card.label }}</div>
          <div class="sum-value" :class="card.color">{{ card.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 管家超支分析（超出预算的归生活管家管理） -->
    <el-card v-if="adviceData" shadow="never" class="butler-card">
      <template #header>
        <div class="butler-head">
          <b>管家超支分析</b>
          <el-tag type="danger" size="small" effect="dark">本月超支 {{ adviceData.overAmount }} 元</el-tag>
        </div>
      </template>
      <div class="butler-body">
        <div class="butler-facts">
          <div class="fact-line">
            本月支出 <b>{{ adviceData.expense }}</b> 元 / 预算 {{ adviceData.totalBudget || '未设' }} 元，
            占预算 {{ adviceData.percent }}%
          </div>
          <div class="fact-tags" v-if="adviceData.overspent.length">
            <el-tag v-for="c in adviceData.overspent" :key="c.name" type="danger" effect="plain" size="small">
              {{ c.name }} 超 {{ c.over }} 元
            </el-tag>
          </div>
        </div>
        <div class="butler-advice">
          <div class="advice-label">管家建议</div>
          <div class="advice-text">{{ adviceData.advice }}</div>
        </div>
      </div>
    </el-card>

    <!-- 图表 2x2 -->
    <el-row :gutter="16" style="margin-top: 16px" class="chart-row">
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header><b>消费分类占比</b></template>
          <div ref="pieRef" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header><b>月度收支趋势（近 6 个月）</b></template>
          <div ref="trendRef" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header><b>日程时段分布</b></template>
          <div ref="slotRef" class="chart-box" />
        </el-card>
      </el-col>
      <el-col :xs="24" :md="12">
        <el-card shadow="never">
          <template #header><b>健康打卡完成率（近 6 个月）</b></template>
          <div ref="rateRef" class="chart-box" />
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
defineOptions({ name: 'StatisticsView' })
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts'
import { ElMessage } from 'element-plus'
import { getSummary, exportExcel, type StatisticsSummary } from '../api/statistics'
import { getButlerAdvice, type ButlerAdvice } from '../api/expense'

const monthStart = new Date()
monthStart.setDate(1)
const fmt = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

const range = ref<[string, string]>([fmt(monthStart), fmt(new Date())])
const loading = ref(false)
const exporting = ref(false)
const summary = ref<StatisticsSummary | null>(null)
const adviceData = ref<ButlerAdvice | null>(null)

const pieRef = ref<HTMLDivElement>()
const trendRef = ref<HTMLDivElement>()
const slotRef = ref<HTMLDivElement>()
const rateRef = ref<HTMLDivElement>()

let pieChart: echarts.ECharts | null = null
let trendChart: echarts.ECharts | null = null
let slotChart: echarts.ECharts | null = null
let rateChart: echarts.ECharts | null = null

// 主题感知：html.dark class 变化时重渲染图表（MutationObserver 对 keep-alive 安全）
const isDark = ref(document.documentElement.classList.contains('dark'))
let themeObserver: MutationObserver | null = null
watch(isDark, () => renderCharts())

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

async function doExport() {
  exporting.value = true
  try {
    const blob = await exportExcel(range.value[0], range.value[1])
    // 动态 a 标签触发浏览器保存（不依赖 window.open，避免弹窗拦截）
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = `统计报表_${range.value[0]}_至_${range.value[1]}.xlsx`
    document.body.appendChild(a)
    a.click()
    a.remove()
    URL.revokeObjectURL(url)
    ElMessage.success('导出成功')
  } catch {
    /* request 层已统一提示错误 */
  } finally {
    exporting.value = false
  }
}

function renderCharts() {
  const s = summary.value
  if (!s) return

  // 主题配色：图例/轴标签/轴线随深浅色切换；标签显式清零描边与阴影光晕
  const txt = isDark.value ? '#cbd5e1' : '#606266'
  const dim = isDark.value ? '#8a93a6' : '#909399'
  const line = isDark.value ? '#2a2e3f' : '#e4e7ed'

  // 消费分类占比饼图
  pieChart = pieChart || echarts.init(pieRef.value!)
  pieChart.setOption({
    textStyle: { color: txt },
    tooltip: { trigger: 'item', formatter: '{b}: {c} 元 ({d}%)' },
    legend: { bottom: 0, type: 'scroll', textStyle: { color: txt } },
    series: [{
      type: 'pie', radius: ['38%', '65%'], center: ['50%', '45%'],
      itemStyle: { borderRadius: 6, borderColor: isDark.value ? '#1b1e2b' : '#fff', borderWidth: 2 },
      label: {
        formatter: '{b}\n{d}%', color: txt,
        textBorderColor: 'transparent', textBorderWidth: 0,
        shadowBlur: 0, shadowColor: 'transparent',
      },
      data: s.category.map(c => ({ name: c.name, value: Number(c.total) })),
    }],
  })

  // 月度收支趋势折线
  trendChart = trendChart || echarts.init(trendRef.value!)
  trendChart.setOption({
    textStyle: { color: txt },
    tooltip: { trigger: 'axis' },
    legend: { bottom: 0, textStyle: { color: txt } },
    grid: { left: 50, right: 20, top: 30, bottom: 60 },
    xAxis: {
      type: 'category', data: s.expenseTrend.map(t => t.month),
      axisLabel: { color: dim }, axisLine: { lineStyle: { color: line } },
    },
    yAxis: {
      type: 'value',
      axisLabel: { color: dim }, axisLine: { lineStyle: { color: line } },
      splitLine: { lineStyle: { color: line } },
    },
    series: [
      { name: '收入', type: 'line', smooth: true, symbol: 'circle', symbolSize: 7,
        data: s.expenseTrend.map(t => Number(t.income)),
        lineStyle: { width: 3 }, itemStyle: { color: '#67c23a' } },
      { name: '支出', type: 'line', smooth: true, symbol: 'circle', symbolSize: 7,
        data: s.expenseTrend.map(t => Number(t.expense)),
        lineStyle: { width: 3 }, itemStyle: { color: '#f56c6c' }, areaStyle: { opacity: 0.08 } },
    ],
  })

  // 日程时段分布柱状
  slotChart = slotChart || echarts.init(slotRef.value!)
  slotChart.setOption({
    textStyle: { color: txt },
    tooltip: { trigger: 'axis' },
    grid: { left: 50, right: 20, top: 30, bottom: 30 },
    xAxis: {
      type: 'category', data: s.scheduleDist.map(p => p.slot),
      axisLabel: { color: dim }, axisLine: { lineStyle: { color: line } },
    },
    yAxis: {
      type: 'value', minInterval: 1,
      axisLabel: { color: dim }, splitLine: { lineStyle: { color: line } },
    },
    series: [{
      type: 'bar', barWidth: 40, data: s.scheduleDist.map(p => p.count),
      itemStyle: { borderRadius: [6, 6, 0, 0], color: '#6366f1' },
    }],
  })

  // 打卡完成率柱状
  rateChart = rateChart || echarts.init(rateRef.value!)
  rateChart.setOption({
    textStyle: { color: txt },
    tooltip: {
      trigger: 'axis',
      formatter: (params: any) => {
        const p = Array.isArray(params) ? params[0] : params
        const r = s.checkinRate[p.dataIndex]
        return `${r.month}<br/>打卡 ${r.days}/${r.totalDays} 天（${r.rate}%）`
      },
    },
    grid: { left: 50, right: 20, top: 30, bottom: 30 },
    xAxis: {
      type: 'category', data: s.checkinRate.map(r => r.month),
      axisLabel: { color: dim }, axisLine: { lineStyle: { color: line } },
    },
    yAxis: {
      type: 'value', max: 100,
      axisLabel: { color: dim, formatter: '{value}%' }, splitLine: { lineStyle: { color: line } },
    },
    series: [{
      type: 'bar', barWidth: 40, data: s.checkinRate.map(r => r.rate),
      itemStyle: { borderRadius: [6, 6, 0, 0], color: '#67c23a' },
      label: {
        show: true, position: 'top', formatter: '{c}%', color: txt,
        textBorderColor: 'transparent', textBorderWidth: 0,
        shadowBlur: 0, shadowColor: 'transparent',
      },
    }],
  })
}

function onResize() {
  pieChart?.resize()
  trendChart?.resize()
  slotChart?.resize()
  rateChart?.resize()
}

/** 管家超支建议（本月预算维度，与统计区间无关） */
async function loadAdvice() {
  try {
    adviceData.value = await getButlerAdvice()
  } catch {
    adviceData.value = null
  }
}

onMounted(async () => {
  await load()
  loadAdvice()
  window.addEventListener('resize', onResize)
  themeObserver = new MutationObserver(() => {
    isDark.value = document.documentElement.classList.contains('dark')
  })
  themeObserver.observe(document.documentElement, { attributes: true, attributeFilter: ['class'] })
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  themeObserver?.disconnect()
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
  color: var(--el-text-color-primary);
}

.toolbar-tip {
  margin-left: auto;
  color: var(--text-secondary);
  font-size: 12px;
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
  border-radius: 12px;
}

/* 图表上下两行之间留出间隔 */
.chart-row {
  row-gap: 16px;
}

.butler-card {
  margin-top: 16px;
}

.butler-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.butler-body {
  display: flex;
  gap: 16px;
  flex-wrap: wrap;
}

.butler-facts {
  flex: 1;
  min-width: 220px;
}

.fact-line {
  color: var(--el-text-color-regular);
  font-size: 13px;
  margin-bottom: 10px;
}

.fact-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.butler-advice {
  flex: 1.2;
  min-width: 260px;
  padding: 10px 14px;
  background: var(--surface-soft);
  border-left: 3px solid #409eff;
  border-radius: 6px;
}

.advice-label {
  font-size: 12px;
  color: var(--text-secondary);
  margin-bottom: 4px;
  font-weight: 600;
}

.advice-text {
  font-size: 13px;
  color: var(--el-text-color-primary);
  line-height: 1.6;
}
</style>
