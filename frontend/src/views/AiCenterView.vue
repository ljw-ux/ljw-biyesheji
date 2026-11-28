<template>
  <div class="ai-center">
    <el-card shadow="never" class="chat-card">
      <template #header>
        <div class="card-header">
          <span>学习助手（RAG 知识库问答）</span>
          <el-tag size="small" type="info">骨架版 · 支持引用溯源</el-tag>
        </div>
      </template>

      <div class="chat-box" ref="chatBoxRef">
        <div v-if="messages.length === 0" class="empty-tip">
          <el-empty description="向学习助手提问吧，例如：什么是 RAG？" />
        </div>
        <div v-for="(m, i) in messages" :key="i" class="chat-item">
          <div class="bubble" :class="m.role">
            <div class="content">{{ m.content }}</div>
            <div v-if="m.sources && m.sources.length" class="sources">
              引用来源：
              <el-tag v-for="(s, j) in m.sources" :key="j" size="small" class="src-tag" type="warning">
                {{ s.filename || s.chunk_id }}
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
        <el-button type="primary" size="large" :loading="loading" @click="send">发送</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { nextTick, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { aiChat, type ChatSource } from '../api/ai'

const question = ref('')
const loading = ref(false)
const chatBoxRef = ref<HTMLElement>()
const messages = ref<{ role: 'user' | 'assistant'; content: string; sources?: ChatSource[] }[]>([])

async function send() {
  const q = question.value.trim()
  if (!q || loading.value) return
  messages.value.push({ role: 'user', content: q })
  question.value = ''
  loading.value = true
  scrollToBottom()
  try {
    const res = await aiChat(q)
    messages.value.push({ role: 'assistant', content: res.answer, sources: res.sources || [] })
  } catch {
    messages.value.push({ role: 'assistant', content: '抱歉，本次回答失败，请稍后重试。' })
  } finally {
    loading.value = false
    scrollToBottom()
  }
}

function scrollToBottom() {
  nextTick(() => {
    chatBoxRef.value?.scrollTo({ top: chatBoxRef.value.scrollHeight, behavior: 'smooth' })
  })
}
</script>

<style scoped>
.ai-center {
  height: 100%;
  display: flex;
}
.chat-card {
  flex: 1;
  display: flex;
  flex-direction: column;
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
  background: #409eff;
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
</style>
