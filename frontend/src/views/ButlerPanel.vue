<template>
  <div class="butler-wrap">
    <div class="butler-toolbar">
      <el-button size="small" type="warning" plain :loading="patrolling" @click="runPatrol">立即巡检</el-button>
      <el-button size="small" @click="openDynamics">管家动态</el-button>
      <el-button size="small" @click="openReports">健康周报</el-button>
    </div>

    <el-card shadow="never" class="chat-card">
      <template #header>
        <div class="card-header">
          <span>生活管家</span>
          <el-tag size="small" type="success">Agent 工具集 · 数据授权管控 · 主动巡检</el-tag>
        </div>
      </template>

      <div class="chat-box" ref="chatBoxRef">
        <div v-if="messages.length === 0 && !briefingLoading && !briefing && !briefingFailed" class="empty-tip">
          <el-empty description="试试问我：这周我花了多少钱 / 最近睡眠怎么样 / 明天有什么安排 / 每天22点提醒我写日记" />
        </div>
        <!-- 开场简报加载中 -->
        <div v-if="briefingLoading" class="chat-item">
          <div class="bubble assistant">
            <div class="content">管家正在整理你的今日概况…</div>
          </div>
        </div>
        <!-- 开场简报卡：AI 问候语 + 今日数据 + 快捷指令 -->
        <div v-else-if="briefing" class="chat-item">
          <div class="briefing-card">
            <div class="briefing-greeting">{{ briefing.greeting }}</div>
            <div class="briefing-data">
              <span v-if="briefing.data.schedule" class="data-item">
                今日日程 {{ briefing.data.schedule.count }} 条<template v-if="briefing.data.schedule.nextTime">，下一条 {{ briefing.data.schedule.nextTime }} {{ briefing.data.schedule.nextTitle }}</template>
              </span>
              <span v-if="briefing.data.todo" class="data-item">
                待办 未完成 {{ briefing.data.todo.open }}/{{ briefing.data.todo.total }}
              </span>
              <span v-if="briefing.data.expense" class="data-item">
                今日支出 ¥{{ briefing.data.expense.today }}（本月 ¥{{ briefing.data.expense.month }}）
              </span>
              <span v-if="briefing.data.health" class="data-item">健康 {{ healthText }}</span>
            </div>
            <div class="briefing-chips">
              <button v-for="c in QUICK_COMMANDS" :key="c" type="button" class="quick-chip" @click="quickSend(c)">
                {{ c }}
              </button>
            </div>
          </div>
        </div>
        <!-- 开场简报失败：仅提示，不影响手动对话 -->
        <div v-else-if="briefingFailed" class="chat-item">
          <div class="bubble assistant">
            <div class="content">简报暂时不可用，你可以直接和我对话</div>
          </div>
        </div>
        <div v-for="(m, i) in messages" :key="i" class="chat-item">
          <div class="bubble" :class="m.role">
            <div class="content">{{ m.content }}</div>
            <div v-if="m.citations && m.citations.length" class="tools">
              <el-tag v-for="(t, j) in m.citations" :key="j" size="small" class="tool-tag" type="success">
                {{ toolLabel(t.tool) }}
              </el-tag>
            </div>
          </div>
        </div>
        <div v-if="loading" class="chat-item">
          <div class="bubble assistant">
            <div class="content">管家正在查询数据…</div>
          </div>
        </div>
      </div>

      <div class="input-row">
        <el-input v-model="question" placeholder="和管家聊聊你的生活…" size="large" @keyup.enter="send"
          :disabled="loading" />
        <el-button type="primary" size="large" :loading="loading" :disabled="!currentId" @click="send">发送</el-button>
      </div>
    </el-card>

    <!-- 管家动态抽屉 -->
    <el-drawer v-model="dynVisible" title="管家动态" size="45%">
      <el-empty v-if="dynamics.length === 0" description="暂无动态，管家每日会主动巡检推送提示" />
      <div v-for="d in dynamics" :key="d.id" class="dyn-item">
        <div class="dyn-time">{{ (d.createdAt || '').replace('T', ' ').slice(0, 16) }}</div>
        <div class="dyn-content">{{ d.content }}</div>
      </div>
    </el-drawer>

    <!-- 健康周报抽屉 -->
    <el-drawer v-model="repVisible" title="健康周报" size="45%">
      <el-empty v-if="reports.length === 0" description="暂无周报，每周日 20:00 自动生成" />
      <div v-for="r in reports" :key="r.id" class="dyn-item">
        <div class="dyn-time">周起始：{{ r.weekStart }}</div>
        <div class="dyn-content pre">{{ r.content }}</div>
      </div>
    </el-drawer>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { confirmBox } from '../utils/confirm'
import {
  chatStream, createSession, deleteSession, getBriefing, listDynamics, listMessages, listSessions, listReports,
  patrolNow,
  type ButlerBriefing, type ButlerMessage, type ButlerSession, type ToolTraceItem, type WeeklyReport,
} from '../api/butler'

const sessions = ref<ButlerSession[]>([])
const currentId = ref<number | null>(null)
const messages = ref<ButlerMessage[]>([])
const dynamics = ref<ButlerMessage[]>([])
const reports = ref<WeeklyReport[]>([])
const question = ref('')
const loading = ref(false)
const dynVisible = ref(false)
const repVisible = ref(false)
const chatBoxRef = ref<HTMLElement>()

const QUICK_COMMANDS = ['帮我建个提醒', '记一笔消费', '今天有什么日程', '写篇日记']

const briefing = ref<ButlerBriefing | null>(null)
const briefingLoading = ref(false)
const briefingFailed = ref(false)
const patrolling = ref(false)

/** 手动触发一次管家巡检：生成今日提示 → 推送通知 → 打开动态抽屉查看 */
async function runPatrol() {
  if (patrolling.value) return
  patrolling.value = true
  try {
    await patrolNow()
    ElMessage.success('巡检完成，今日提示已生成并推送')
    try {
      dynamics.value = await listDynamics()
      dynVisible.value = true
    } catch {
      /* 动态拉取失败不影响成功提示 */
    }
  } catch {
    /* request 层已提示错误 */
  } finally {
    patrolling.value = false
  }
}

const TOOL_NAMES: Record<string, string> = {
  query_expense: '查询消费',
  query_health: '查询健康',
  query_schedule: '查询日程',
  query_stats: '统计总览',
  create_reminder: '创建提醒',
}

function toolLabel(name: string) {
  return TOOL_NAMES[name] || name
}

/** 健康数据文案：已打卡（附睡眠/心情/运动）或未打卡 */
const healthText = computed(() => {
  const h = briefing.value?.data.health
  if (!h) return ''
  if (!h.checked) return '今日未打卡'
  const parts: string[] = ['已打卡']
  if (h.sleepHours != null) parts.push(`睡眠 ${h.sleepHours} 小时`)
  if (h.mood != null) parts.push(`心情 ${h.mood} 分`)
  if (h.exerciseMinutes != null) parts.push(`运动 ${h.exerciseMinutes} 分钟`)
  return parts.join(' · ')
})

/** 开场简报：进入管家页（组件挂载即 tab 激活）时拉取，后端按用户+日期当天缓存 */
async function loadBriefing() {
  briefingLoading.value = true
  briefingFailed.value = false
  try {
    briefing.value = await getBriefing()
  } catch {
    briefing.value = null
    briefingFailed.value = true
  } finally {
    briefingLoading.value = false
    scrollToBottom()
  }
}

async function ensureSession() {
  sessions.value = (await listSessions()).filter(s => s.title !== '管家动态')
  if (sessions.value.length === 0) {
    sessions.value = [await createSession()]
  }
  currentId.value = sessions.value[0].id
  await loadMessages()
}

async function loadMessages() {
  if (!currentId.value) return
  try {
    messages.value = await listMessages(currentId.value)
  } catch {
    messages.value = []
  }
  scrollToBottom()
}

async function newChat() {
  const s = await createSession()
  sessions.value.unshift(s)
  currentId.value = s.id
  messages.value = []
}

async function send() {
  const q = question.value.trim()
  if (!q || loading.value || !currentId.value) return
  question.value = ''
  await doSend(q)
}

/** 简报快捷指令：点击即作为用户消息发送 */
function quickSend(text: string) {
  if (loading.value || !currentId.value) return
  doSend(text)
}

async function doSend(q: string) {
  if (!q || loading.value || !currentId.value) return
  messages.value.push({ role: 'user', content: q })
  loading.value = true
  scrollToBottom()
  // 流式：先插入空 assistant 气泡，delta 逐字追加，tool 事件显示轨迹标签
  const aiMsg = reactive({ role: 'assistant' as const, content: '', citations: [] as ToolTraceItem[] })
  messages.value.push(aiMsg)
  try {
    await chatStream(currentId.value, q, (event, data) => {
      if (event === 'delta') {
        const m = JSON.parse(data) as { content?: string }
        aiMsg.content += m.content || ''
        scrollToBottom()
      } else if (event === 'tool') {
        const m = JSON.parse(data) as ToolTraceItem
        aiMsg.citations = [...aiMsg.citations, { tool: m.tool, args: m.args }]
        scrollToBottom()
      } else if (event === 'error') {
        const m = JSON.parse(data) as { message?: string }
        aiMsg.content += (aiMsg.content ? '\n\n' : '') + (m.message || '回答失败，请稍后重试。')
      }
    })
    if (!aiMsg.content) {
      aiMsg.content = '抱歉，本次回答失败，请稍后重试。'
    }
  } catch {
    if (!aiMsg.content) {
      aiMsg.content = '抱歉，本次回答失败，请稍后重试。'
    }
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

async function resetChat() {
  if (!currentId.value) return
  if (!(await confirmBox('清空并重新开始本会话？历史消息将被删除。', '新对话', { type: 'warning' }))) return
  const old = currentId.value
  await deleteSession(old)
  await ensureSession()
  ElMessage.success('已开始新对话')
}

async function openDynamics() {
  dynamics.value = await listDynamics()
  dynVisible.value = true
}

async function openReports() {
  reports.value = await listReports()
  repVisible.value = true
}

function scrollToBottom() {
  nextTick(() => {
    chatBoxRef.value?.scrollTo({ top: chatBoxRef.value.scrollHeight, behavior: 'smooth' })
  })
}

onMounted(() => {
  ensureSession()
  loadBriefing()
})
</script>

<style scoped>
.butler-wrap {
  height: 100%;
  display: flex;
  flex-direction: column;
}

.butler-toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 12px;
  justify-content: flex-end;
}

.chat-card {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chat-box {
  flex: 1;
  overflow-y: auto;
  min-height: 380px;
  max-height: calc(62vh - 40px);
  padding: 8px;
  background: var(--surface-soft);
  border-radius: 6px;
}

.empty-tip {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
}

.chat-item {
  margin: 10px 0;
  display: flex;
  justify-content: flex-start;
}

.bubble {
  max-width: 78%;
  padding: 10px 14px;
  border-radius: 10px;
  line-height: 1.6;
  white-space: pre-wrap;
}

.bubble.user {
  margin-left: auto;
  background: var(--brand-gradient);
  color: #fff;
}

.bubble.assistant {
  background: var(--surface-card);
  border: 1px solid var(--border-soft);
}

/* 开场简报卡：管家头像气泡风格，浅品牌底 + 渐变描边 */
.briefing-card {
  max-width: 86%;
  padding: 14px 16px;
  border: 1.5px solid transparent;
  border-radius: 12px;
  background:
    linear-gradient(var(--briefing-bg), var(--briefing-bg)) padding-box,
    var(--brand-gradient) border-box;
  box-shadow: 0 2px 8px rgba(99, 102, 241, 0.08);
}

.briefing-greeting {
  line-height: 1.7;
  white-space: pre-wrap;
}

.briefing-data {
  display: flex;
  flex-wrap: wrap;
  gap: 6px 16px;
  margin-top: 10px;
  font-size: 13px;
  color: var(--el-text-color-regular);
}

.briefing-chips {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-top: 12px;
}

.quick-chip {
  padding: 4px 12px;
  font-size: 12px;
  color: var(--brand-primary);
  background: var(--surface-card);
  border: 1px solid var(--brand-light-9);
  border-radius: 14px;
  cursor: pointer;
  transition: all 0.2s;
}

.quick-chip:hover {
  background: var(--brand-light-9);
  border-color: var(--brand-primary);
}

.tools {
  margin-top: 8px;
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.tool-tag {
  max-width: 160px;
}

.input-row {
  display: flex;
  gap: 10px;
  margin-top: 12px;
}

.dyn-item {
  padding: 12px;
  border: 1px solid var(--border-soft);
  border-radius: 8px;
  margin-bottom: 12px;
}

.dyn-time {
  color: var(--text-secondary);
  font-size: 12px;
  margin-bottom: 6px;
}

.dyn-content {
  line-height: 1.7;
  white-space: pre-wrap;
}
</style>
