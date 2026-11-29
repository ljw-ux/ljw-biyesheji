<template>
  <div class="butler-wrap">
    <div class="butler-toolbar">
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
        <div v-if="messages.length === 0" class="empty-tip">
          <el-empty description="试试问我：这周我花了多少钱 / 最近睡眠怎么样 / 明天有什么安排 / 每天22点提醒我写日记" />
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
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { confirmBox } from '../utils/confirm'
import {
  chat, createSession, deleteSession, listDynamics, listMessages, listSessions, listReports,
  type ButlerMessage, type ButlerSession, type ToolTraceItem, type WeeklyReport,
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
  messages.value.push({ role: 'user', content: q })
  question.value = ''
  loading.value = true
  scrollToBottom()
  try {
    const res = await chat(currentId.value, q)
    messages.value.push({
      role: 'assistant',
      content: res.answer,
      citations: (res.toolTrace || []) as ToolTraceItem[],
    })
  } catch {
    messages.value.push({ role: 'assistant', content: '抱歉，本次回答失败，请稍后重试。' })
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

onMounted(ensureSession)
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
  min-height: 420px;
  max-height: 62vh;
  padding: 8px;
  background: #fafafa;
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
  background: #fff;
  border: 1px solid #e4e7ed;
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
  border: 1px solid #ebeef5;
  border-radius: 8px;
  margin-bottom: 12px;
}

.dyn-time {
  color: #909399;
  font-size: 12px;
  margin-bottom: 6px;
}

.dyn-content {
  line-height: 1.7;
  white-space: pre-wrap;
}
</style>
