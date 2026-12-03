<template>
  <div class="ai-wrap">
    <div class="ai-tabs">
      <div class="ai-tab" :class="{ active: tab === 'study' }" @click="tab = 'study'">学习助手</div>
      <div class="ai-tab" :class="{ active: tab === 'butler' }" @click="tab = 'butler'">生活管家</div>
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
        <el-empty v-if="sessions.length === 0" description="暂无会话" :image-size="50" />
        <div v-for="s in sessions" :key="s.id" class="session-item" :class="{ active: s.id === currentId }"
          @click="selectSession(s.id)">
          <span class="session-title">{{ s.title || '新会话' }}</span>
          <el-icon class="session-del" @click.stop="removeSession(s.id)">
            <Delete />
          </el-icon>
        </div>
      </el-card>

      <el-card shadow="never" class="side-card">
        <template #header>
          <div class="side-head">
            <b>知识库</b>
            <el-upload :show-file-list="false" :http-request="doUpload" accept=".txt,.md,.pdf,.docx">
              <el-button size="small" type="primary" plain :loading="uploading">上传</el-button>
            </el-upload>
          </div>
        </template>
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
      </el-card>
    </div>

    <!-- 右侧：聊天区 -->
    <el-card shadow="never" class="chat-card">
      <template #header>
        <div class="card-header">
          <span>学习助手{{ currentTitle ? ' · ' + currentTitle : '' }}</span>
          <el-tag size="small" type="info">RAG 问答 · 引用溯源 · 上下文记忆</el-tag>
        </div>
      </template>

      <div class="chat-box" ref="chatBoxRef">
        <div v-if="messages.length === 0" class="empty-tip">
          <el-empty description="向学习助手提问吧，支持基于知识库的问答" />
        </div>
        <div v-for="(m, i) in messages" :key="i" class="chat-item">
          <div class="bubble" :class="m.role">
            <div class="content">{{ m.content }}</div>
            <div v-if="m.citations && m.citations.length" class="sources">
              引用来源：
              <el-tag v-for="(s, j) in m.citations" :key="j" size="small" class="src-tag" type="warning">
                {{ s.filename }}{{ s.score ? ` (${Math.round(s.score * 100)}%)` : '' }}
              </el-tag>
            </div>
          </div>
        </div>
        <div v-if="loading" class="chat-item">
          <div class="bubble assistant">
            <div class="content">思考中…</div>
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
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { Delete } from '@element-plus/icons-vue'
import { confirmBox } from '../utils/confirm'
import ButlerPanel from './ButlerPanel.vue'
import {
  chatStream, createSession, deleteDocument, deleteSession, listDocuments, listMessages,
  listSessions, uploadDocument,
  type ChatMessage, type ChatSession, type KnowledgeDoc,
} from '../api/ai'

const tab = ref<'study' | 'butler'>('study')
const sessions = ref<ChatSession[]>([])
const currentId = ref<number | null>(null)
const messages = ref<ChatMessage[]>([])
const docs = ref<KnowledgeDoc[]>([])
const question = ref('')
const loading = ref(false)
const uploading = ref(false)
const chatBoxRef = ref<HTMLElement>()

const currentTitle = computed(() => sessions.value.find(s => s.id === currentId.value)?.title ?? '')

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

.ai-tabs {
  display: flex;
  gap: 4px;
  margin-bottom: 12px;
  border-bottom: 1px solid #e4e7ed;
}

.ai-tab {
  padding: 8px 18px;
  cursor: pointer;
  font-size: 14px;
  color: #606266;
  border-bottom: 2px solid transparent;
}

.ai-tab.active {
  color: var(--brand-primary);
  border-bottom-color: var(--brand-primary);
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
  overflow-y: auto;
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
  background: #f5f7fa;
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
  color: #c0c4cc;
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
  border-bottom: 1px dashed #ebeef5;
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
  color: #909399;
}

.chat-card {
  flex: 1;
  display: flex;
  flex-direction: column;
  min-width: 0;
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
  max-height: 60vh;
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

.sources {
  margin-top: 8px;
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 12px;
  color: #909399;
}

.src-tag {
  max-width: 200px;
  overflow: hidden;
  text-overflow: ellipsis;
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
    min-height: 360px;
    max-height: none;
  }
}
</style>
