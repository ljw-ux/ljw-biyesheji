<template>
  <div class="ai-wrap">
    <div class="ai-tabs">
      <div class="ai-switch" :class="{ right: tab === 'butler' }">
        <span class="ai-switch-thumb"></span>
        <div class="ai-tab" :class="{ active: tab === 'study' }" @click="tab = 'study'">学习助手</div>
        <div class="ai-tab" :class="{ active: tab === 'butler' }" @click="tab = 'butler'">生活管家</div>
      </div>
    </div>
    <div v-if="tab === 'study'" class="ai-center">
    <!-- 左栏：会话 + 知识库 -->
    <div class="side-col">
      <el-card shadow="never" class="side-card">
        <template #header>
          <div class="side-head">
            <b>会话列表</b>
            <el-button size="small" type="primary" plain @click="newSession">新建</el-button>
          </div>
        </template>
        <div class="side-pane">
          <el-empty v-if="sessions.length === 0" description="暂无会话" :image-size="50" />
          <div v-for="s in sessions" :key="s.id" class="session-item" :class="{ active: s.id === currentId }"
            @click="selectSession(s.id)">
            <span class="session-title">{{ s.title || '新会话' }}</span>
            <el-icon class="session-del" @click.stop="removeSession(s.id)">
              <Delete />
            </el-icon>
          </div>
        </div>

        <!-- 知识库（与会话列表上下均分，横线分隔，各自滚动） -->
        <div class="side-pane">
          <div class="kb-section-head">
            <b>知识库</b>
            <el-upload :show-file-list="false" :http-request="doUpload" accept=".txt,.md,.pdf,.docx">
              <el-button size="small" type="primary" plain :loading="uploading">上传</el-button>
            </el-upload>
          </div>
          <el-empty v-if="docs.length === 0" description="暂无文档" :image-size="50" />
          <div v-for="d in docs" :key="d.id" class="doc-item">
            <span class="doc-name" :title="d.filename">{{ d.filename }}</span>
            <el-tag size="small" :type="d.status === 'ready' ? 'success' : d.status === 'failed' ? 'danger' : 'info'">
              {{ d.status === 'ready' ? `${d.chunkCount} 片` : d.status === 'failed' ? '失败' : '解析中' }}
            </el-tag>
            <label v-if="d.status === 'failed'" class="doc-retry">
              重传
              <input type="file" accept=".txt,.md,.pdf,.docx" @change="doRetry(d, $event)" />
            </label>
            <el-icon class="doc-del" @click="removeDoc(d)">
              <Delete />
            </el-icon>
          </div>
          <div class="kb-tip">支持 txt/md/pdf/docx，上传后自动向量化，可引用溯源</div>
        </div>
      </el-card>
    </div>

    <!-- 右侧：聊天区 -->
    <el-card shadow="never" class="chat-card">
      <template #header>
        <div class="card-header">
          <span>学习助手</span>
          <el-tag size="small" type="info">RAG 问答 · 引用溯源 · 上下文记忆</el-tag>
        </div>
      </template>

      <div class="chat-box" ref="chatBoxRef">
        <div v-if="messages.length === 0" class="empty-guide">
          <el-icon class="guide-icon"><ChatDotRound /></el-icon>
          <div class="guide-title">向学习助手提问吧</div>
          <div class="guide-sub">支持基于知识库的问答与溯源</div>
          <div class="guide-chips">
            <button v-for="q in presetQuestions" :key="q" class="guide-chip" type="button" @click="askPreset(q)">
              {{ q }}
            </button>
          </div>
        </div>
        <div v-for="(m, i) in messages" :key="i" class="chat-item">
          <div class="bubble" :class="m.role">
            <div v-if="m.role === 'assistant'" class="content md-body" v-html="renderMd(m.content)"></div>
            <div v-else class="content">{{ m.content }}</div>
            <div v-if="m.citations && m.citations.length" class="sources">
              引用来源：
              <el-tag v-for="(s, j) in m.citations" :key="j" size="small" class="src-tag" type="warning">
                {{ s.filename || '未知文档' }}{{ scoreLabel(s.score) }}
              </el-tag>
            </div>
          </div>
        </div>
        <div v-if="loading" class="chat-item">
          <div class="bubble assistant thinking-bubble">
            <span class="thinking">
              <span class="dot"></span><span class="dot"></span><span class="dot"></span>
              <span class="thinking-text">思考中</span>
            </span>
          </div>
        </div>
      </div>

      <div class="input-row">
        <el-input v-model="question" placeholder="输入你的问题…" size="large" @keyup.enter="send" :disabled="loading" />
        <el-button type="primary" size="large" :loading="loading" :disabled="!currentId" @click="send">发送</el-button>
      </div>
    </el-card>
    </div>
    <ButlerPanel v-else />
  </div>
</template>

<script setup lang="ts">
defineOptions({ name: 'AiCenterView' })
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { ChatDotRound, Delete } from '@element-plus/icons-vue'
import { marked } from 'marked'
import DOMPurify from 'dompurify'
import { confirmBox } from '../utils/confirm'
import ButlerPanel from './ButlerPanel.vue'
import {
  chatStream, createSession, deleteDocument, deleteSession, listDocuments, listMessages,
  listSessions, uploadDocument,
  type ChatMessage, type ChatSession, type KnowledgeDoc,
} from '../api/ai'

// 支持 /ai?tab=butler 从通知中心直达生活管家页签
const route = useRoute()
const tab = ref<'study' | 'butler'>(route.query.tab === 'butler' ? 'butler' : 'study')
const sessions = ref<ChatSession[]>([])
const currentId = ref<number | null>(null)
const messages = ref<ChatMessage[]>([])
const docs = ref<KnowledgeDoc[]>([])
const question = ref('')
const loading = ref(false)
const uploading = ref(false)
const chatBoxRef = ref<HTMLElement>()

const currentTitle = computed(() => sessions.value.find(s => s.id === currentId.value)?.title ?? '')

/** 空状态引导问题：点击直接发送 */
const presetQuestions = [
  'RAG 的核心流程是什么？',
  '知识库支持哪些文档格式？',
  '如何提出好问题？',
]

function askPreset(q: string) {
  if (loading.value) return
  question.value = q
  send()
}

/** AI 回答 markdown 渲染（DOMPurify 消毒防 XSS） */
function renderMd(text: string): string {
  return DOMPurify.sanitize(marked.parse(text ?? '', { breaks: true, async: false }) as string)
}

async function loadSessions() {
  sessions.value = await listSessions()
  if (sessions.value.length === 0) {
    const s = await createSession()
    sessions.value.unshift(s)
  }
  if (currentId.value === null) {
    await selectSession(sessions.value[0].id)
  }
}

async function selectSession(id: number) {
  if (currentId.value === id && messages.value.length > 0) return
  currentId.value = id
  try {
    const msgs = await listMessages(id)
    // 请求期间已切换到其他会话则丢弃本次响应，避免消息串会话
    if (currentId.value === id) messages.value = msgs
  } catch {
    if (currentId.value === id) messages.value = []
  }
  scrollToBottom()
}

/** 引用相关度兼容渲染：数字(0-1)/数字字符串/"88%"字符串/其他 → 稳健输出，杜绝 NaN%；超出 0-1（负相似度/异常值）不显示百分比 */
function scoreLabel(score: unknown): string {
  if (typeof score === 'number' && isFinite(score)) {
    if (score < 0 || score > 1) return ''
    return ` (${Math.round(score * 100)}%)`
  }
  if (typeof score === 'string') {
    if (score.endsWith('%')) return ` (${score})`
    const n = Number(score)
    if (isFinite(n) && n >= 0 && n <= 1) return ` (${Math.round(n * 100)}%)`
  }
  return ''
}

async function newSession() {
  const s = await createSession()
  sessions.value.unshift(s)
  await selectSession(s.id)
}

async function removeSession(id: number) {
  if (!(await confirmBox('删除后该会话的全部消息将不可恢复，确定删除？', '删除会话', { type: 'warning' }))) return
  await deleteSession(id)
  sessions.value = sessions.value.filter(s => s.id !== id)
  if (currentId.value === id) {
    currentId.value = null
    messages.value = []
    if (sessions.value.length > 0) {
      await selectSession(sessions.value[0].id)
    }
  }
  ElMessage.success('会话已删除')
}

async function send() {
  const q = question.value.trim()
  if (!q || loading.value || !currentId.value) return
  const sessionId = currentId.value
  messages.value.push({ role: 'user', content: q })
  question.value = ''
  loading.value = true
  scrollToBottom()
  // 流式：sources 事件先设置引用，delta 逐字追加到占位气泡
  const aiMsg = reactive({ role: 'assistant' as const, content: '', citations: [] as NonNullable<ChatMessage['citations']> })
  messages.value.push(aiMsg)
  try {
    await chatStream(sessionId, q, (event, data) => {
      if (currentId.value !== sessionId) return
      if (event === 'sources') {
        const m = JSON.parse(data) as { sources?: ChatMessage['citations'] }
        aiMsg.citations = m.sources || []
      } else if (event === 'delta') {
        const m = JSON.parse(data) as { content?: string }
        aiMsg.content += m.content || ''
        scrollToBottom()
      } else if (event === 'error') {
        const m = JSON.parse(data) as { message?: string }
        aiMsg.content += (aiMsg.content ? '\n\n' : '') + (m.message || '回答失败，请稍后重试。')
      }
    })
    if (currentId.value !== sessionId) return
    if (!aiMsg.content) {
      aiMsg.content = '抱歉，本次回答失败，请稍后重试。'
    }
    // 首轮提问后刷新会话标题
    const s = sessions.value.find(x => x.id === sessionId)
    if (s && s.title === '新会话') loadSessions()
  } catch {
    if (currentId.value === sessionId && !aiMsg.content) {
      aiMsg.content = '抱歉，本次回答失败，请稍后重试。'
    }
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

async function doUpload(options: { file: File }) {
  uploading.value = true
  try {
    const doc = await uploadDocument(options.file)
    ElMessage.success(`${doc.filename} 已入库（${doc.chunkCount} 个片段）`)
    docs.value = await listDocuments()
  } catch {
    /* request 层已提示错误 */
    docs.value = await listDocuments()
  } finally {
    uploading.value = false
  }
}

/** failed 文档重传：上传新文件成功后清理旧的失败记录 */
async function doRetry(d: KnowledgeDoc, e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  uploading.value = true
  try {
    const doc = await uploadDocument(file)
    await deleteDocument(d.id)
    ElMessage.success(`${doc.filename} 已重新入库（${doc.chunkCount} 个片段）`)
  } catch {
    /* request 层已提示错误 */
  } finally {
    docs.value = await listDocuments()
    uploading.value = false
    input.value = ''
  }
}

async function removeDoc(d: KnowledgeDoc) {
  if (!(await confirmBox(`删除「${d.filename}」将同步清理向量数据，确定？`, '删除文档', { type: 'warning' }))) return
  await deleteDocument(d.id)
  docs.value = await listDocuments()
  ElMessage.success('文档已删除')
}

function scrollToBottom() {
  nextTick(() => {
    chatBoxRef.value?.scrollTo({ top: chatBoxRef.value.scrollHeight, behavior: 'smooth' })
  })
}

onMounted(() => {
  loadSessions()
  listDocuments().then(d => (docs.value = d))
})
</script>

<style scoped>
.ai-wrap {
  height: 100%;
  display: flex;
  flex-direction: column;
}

/* 页签栏：与其他模块 page-banner 同款渐变背景 */
.ai-tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 12px;
  padding: 10px 18px;
  border-radius: var(--radius-lg);
  background: var(--brand-gradient);
  box-shadow: 0 4px 16px rgba(102, 126, 234, 0.25);
}

/* 页签：左右拨动开关（白色滑块停在选中项下方） */
.ai-switch {
  position: relative;
  display: flex;
  padding: 4px;
  border-radius: 999px;
  background: rgba(255, 255, 255, 0.18);
}
.ai-switch-thumb {
  position: absolute;
  top: 4px;
  left: 4px;
  width: calc(50% - 4px);
  height: calc(100% - 8px);
  background: #fff;
  border-radius: 999px;
  box-shadow: 0 2px 8px rgba(0, 0, 0, 0.15);
  transition: transform 0.25s ease;
}
.ai-switch.right .ai-switch-thumb {
  transform: translateX(100%);
}
.ai-tab {
  position: relative;
  z-index: 1;
  width: 108px;
  padding: 8px 0;
  text-align: center;
  cursor: pointer;
  font-size: 14px;
  color: rgba(255, 255, 255, 0.85);
  border-radius: 999px;
  transition: color 0.2s;
}

.ai-tab:hover {
  color: #fff;
}

.ai-tab.active {
  color: var(--brand-primary);
  font-weight: 600;
  font-weight: 600;
}

.ai-center {
  height: 100%;
  flex: 1;
  display: flex;
  min-height: 0;
  gap: 16px;
}

.side-col {
  width: 250px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.side-card {
  flex: 1;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

/* 卡片内容区撑满高度，两个区块上下均分 */
.side-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  overflow: hidden;
  display: flex;
  flex-direction: column;
}

.side-pane {
  flex: 1 1 0;
  min-height: 0;
  overflow-y: auto;
}

/* 知识库小节头：横线与区块顶端（滚动条顶端）齐平 */
.kb-section-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 0;
  border-top: 1px solid var(--border-soft);
}

.side-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.session-item {
  display: flex;
  align-items: center;
  padding: 8px 10px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 4px;
}

.session-item:hover {
  background: var(--surface-soft);
}

.session-item.active {
  background: var(--brand-light-9);
  color: var(--brand-primary);
}

.session-title {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.session-del,
.doc-del {
  color: var(--text-secondary);
  flex-shrink: 0;
}

.session-del:hover,
.doc-del:hover {
  color: #f56c6c;
}

.doc-item {
  display: flex;
  align-items: center;
  gap: 6px;
  padding: 6px 0;
  border-bottom: 1px dashed var(--border-soft);
}

.doc-name {
  flex: 1;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
  font-size: 13px;
}

.doc-retry {
  color: var(--brand-primary);
  font-size: 12px;
  cursor: pointer;
  flex-shrink: 0;
}

.doc-retry input {
  display: none;
}

.kb-tip {
  margin-top: 8px;
  font-size: 12px;
  color: var(--text-secondary);
}

.chat-card {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
}

/* 卡片主体转 flex 纵向布局：chat-box 才能随视口伸缩，输入行不再被挤出卡片 */
.chat-card :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}

.card-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
}

.chat-box {
  flex: 1;
  overflow-y: auto;
  min-height: 0;
  max-height: calc(60vh - 20px);
  padding: 12px;
  background: var(--surface-soft);
  border-radius: 8px;
}

/* 空状态引导 */
.empty-guide {
  height: 100%;
  display: flex;
  flex-direction: column;
  align-items: center;
  justify-content: center;
  gap: 8px;
  text-align: center;
}

.guide-icon {
  font-size: 44px;
  color: var(--el-color-primary, #4b5ef5);
  opacity: 0.85;
}

.guide-title {
  font-size: 16px;
  font-weight: 600;
  color: var(--el-text-color-primary);
}

.guide-sub {
  font-size: 13px;
  color: var(--text-secondary);
}

.guide-chips {
  display: flex;
  flex-wrap: wrap;
  justify-content: center;
  gap: 10px;
  margin-top: 8px;
}

.guide-chip {
  padding: 7px 16px;
  font-size: 13px;
  color: var(--brand-primary);
  background: var(--surface-card);
  border: 1px solid var(--border-soft);
  border-radius: 999px;
  cursor: pointer;
  transition: all 120ms ease;
}

.guide-chip:hover {
  color: #fff;
  background: var(--brand-gradient, #4b5ef5);
  border-color: transparent;
  transform: translateY(-1px);
}

.chat-item {
  margin: 10px 0;
  display: flex;
  justify-content: flex-start;
  animation: msg-in 160ms ease both;
}

@keyframes msg-in {
  from { opacity: 0; transform: translateY(4px); }
  to { opacity: 1; transform: none; }
}

@media (prefers-reduced-motion: reduce) {
  .chat-item { animation: none; }
}

.bubble {
  max-width: 78%;
  padding: 10px 14px;
  border-radius: 12px;
  line-height: 1.6;
  white-space: pre-wrap;
}

.bubble.user {
  margin-left: auto;
  background: var(--brand-gradient);
  color: #fff;
  border-bottom-right-radius: 4px;
}

.bubble.assistant {
  background: var(--surface-card);
  border: 1px solid var(--border-soft);
  box-shadow: 0 1px 2px rgba(0, 0, 0, 0.04);
  border-bottom-left-radius: 4px;
  white-space: normal;
}

/* 思考动画：三点跳动 */
.thinking {
  display: inline-flex;
  align-items: center;
  gap: 4px;
}

.thinking .dot {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: var(--text-secondary);
}

.thinking-text {
  margin-left: 6px;
  font-size: 13px;
  color: var(--text-secondary);
}

@media (prefers-reduced-motion: no-preference) {
  .thinking .dot {
    animation: dot-blink 1.2s ease-in-out infinite;
  }
  .thinking .dot:nth-child(2) { animation-delay: 0.2s; }
  .thinking .dot:nth-child(3) { animation-delay: 0.4s; }
}

@keyframes dot-blink {
  0%, 60%, 100% { opacity: 0.35; transform: translateY(0); }
  30% { opacity: 1; transform: translateY(-3px); }
}

.sources {
  margin-top: 8px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 12px;
  color: var(--text-secondary);
}

.src-tag {
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
}

/* AI 回答 markdown 渲染样式 */
.md-body {
  white-space: normal;
}

.md-body p {
  margin: 0 0 8px;
}

.md-body p:last-child {
  margin-bottom: 0;
}

.md-body ul,
.md-body ol {
  margin: 6px 0;
  padding-left: 22px;
}

.md-body li {
  margin: 3px 0;
}

.md-body strong {
  font-weight: 600;
}

.md-body h1,
.md-body h2,
.md-body h3,
.md-body h4 {
  font-size: 14px;
  font-weight: 600;
  margin: 10px 0 6px;
}

.md-body code {
  font-family: var(--font-mono, Consolas, monospace);
  font-size: 12px;
  padding: 1px 5px;
  background: var(--surface-dim);
  border-radius: 4px;
}

.md-body pre {
  margin: 8px 0;
  padding: 10px 12px;
  background: var(--surface-dim);
  border-radius: 8px;
  overflow-x: auto;
}

.md-body pre code {
  padding: 0;
  background: transparent;
}

.md-body table {
  border-collapse: collapse;
  margin: 8px 0;
  font-size: 13px;
}

.md-body th,
.md-body td {
  border: 1px solid var(--border-soft);
  padding: 5px 10px;
}

.md-body blockquote {
  margin: 8px 0;
  padding: 4px 12px;
  border-left: 3px solid var(--border-soft);
  color: var(--el-text-color-regular);
}

.input-row {
  display: flex;
  gap: 10px;
  margin-top: 12px;
}

/* 窄屏：左右分栏改为上下堆叠 */
@media (max-width: 992px) {
  .ai-center {
    flex-direction: column;
    height: auto;
  }
  .side-col {
    width: 100%;
  }
  .chat-card {
    width: 100%;
  }
  /* 小屏放宽聊天区固定高度，改为最小高度随内容撑开 */
  .chat-box {
    min-height: 0;
    max-height: none;
  }
}
</style>
