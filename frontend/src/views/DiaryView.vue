<template>
  <div class="diary-page">
    <div class="page-banner">
      <h2>日记随笔</h2>
      <p>富文本记录心情，支持图片与关键词检索</p>
    </div>
    <el-row :gutter="16">
      <!-- 左侧：列表与检索 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
          <template #header>
            <div class="card-head">
              <b>我的日记</b>
              <el-button type="primary" size="small" @click="startNew">写日记</el-button>
            </div>
          </template>
          <el-input v-model="keyword" placeholder="搜索标题或内容关键词" clearable @input="onSearch">
            <template #prefix><el-icon><Search /></el-icon></template>
          </el-input>
          <el-empty v-if="diaries.length === 0" :description="keyword ? '未找到匹配日记' : '还没有日记，写一篇吧'" :image-size="70" />
          <div v-for="d in diaries" :key="d.id" class="diary-item" :class="{ active: current?.id === d.id }"
            @click="openDiary(d)">
            <div class="diary-item-title">{{ d.title }}</div>
            <div class="diary-item-excerpt">{{ d.contentText }}</div>
            <div class="diary-item-time">{{ d.updatedAt?.replace('T', ' ').slice(0, 16) }}</div>
          </div>
        </el-card>
      </el-col>

      <!-- 右侧：查看 / 编辑 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never" class="editor-card">
          <template #header>
            <div class="card-head">
              <b>{{ mode === 'view' ? '日记详情' : editing ? '编辑日记' : '新写日记' }}</b>
              <div v-if="mode === 'view' && current">
                <el-button size="small" @click="startEdit">编辑</el-button>
                <el-button size="small" type="danger" @click="removeDiary">删除</el-button>
              </div>
            </div>
          </template>

          <!-- 查看态 -->
          <div v-if="mode === 'view'">
            <el-empty v-if="!current" description="从左侧选择一篇日记" :image-size="90" />
            <template v-else>
              <h2 class="view-title">{{ current.title }}</h2>
              <div class="view-time">{{ current.updatedAt?.replace('T', ' ').slice(0, 16) }}</div>
              <el-divider />
              <!-- 图片走 query token 加载 -->
              <div class="view-content" v-html="renderedHtml"></div>
            </template>
          </div>

          <!-- 编辑态 -->
          <div v-else>
            <el-input v-model="form.title" placeholder="日记标题" maxlength="50" class="title-input" />
            <div style="border: 1px solid #dcdfe6; border-top: none; z-index: 100">
              <Toolbar :editor="editorRef" :default-config="toolbarConfig" style="border-bottom: 1px solid #dcdfe6" />
              <Editor v-model="form.contentHtml" :default-config="editorConfig" style="height: 380px; overflow-y: hidden"
                @on-created="onEditorCreated" />
            </div>
            <div class="edit-ops">
              <el-button @click="cancelEdit">取消</el-button>
              <el-button type="primary" :loading="saving" @click="saveDiary">保存</el-button>
            </div>
          </div>
        </el-card>
      </el-col>
    </el-row>
  </div>
</template>

<script setup lang="ts">
import '@wangeditor/editor/dist/css/style.css'
import { onBeforeUnmount, onMounted, ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { Search } from '@element-plus/icons-vue'
import { confirmBox } from '../utils/confirm'
import { Toolbar, Editor } from '@wangeditor/editor-for-vue'
import type { IDomEditor, IEditorConfig, IToolbarConfig } from '@wangeditor/editor'
import {
  listDiaries, getDiary, createDiary, updateDiary, deleteDiary, type Diary,
} from '../api/diary'
import { uploadFile } from '../api/file'
import { useUserStore } from '../stores/user'

const userStore = useUserStore()
const diaries = ref<Diary[]>([])
const keyword = ref('')
const current = ref<Diary | null>(null)
const mode = ref<'view' | 'edit'>('view')
const editing = ref<Diary | null>(null)
const saving = ref(false)
const searchTimer = ref<number | null>(null)
let openSeq = 0 // openDiary 请求序号：响应返回时序号不匹配则丢弃

const form = ref({ title: '', contentHtml: '' })

// wangEditor 实例与配置
const editorRef = ref<IDomEditor | null>(null)
const toolbarConfig: Partial<IToolbarConfig> = {}
const editorConfig: Partial<IEditorConfig> = {
  placeholder: '记录今天的心情与见闻...',
  MENU_CONF: {
    uploadImage: {
      // 自定义上传：走统一文件接口，图片入库 file 表（biz=diary）
      async customUpload(file: File, insertFn: (url: string, alt?: string, href?: string) => void) {
        try {
          const res = await uploadFile(file, 'diary')
          insertFn(`/api/file/${res.id}`, file.name, `/api/file/${res.id}`)
          ElMessage.success('图片已上传')
        } catch {
          ElMessage.error('图片上传失败')
        }
      },
    },
  },
}

/** 查看态渲染：图片 URL 补当前 token（img 标签无法带请求头） */
const renderedHtml = computed(() => {
  if (!current.value?.contentHtml) return ''
  const token = userStore.token || ''
  return current.value.contentHtml.replace(
    /src="(\/api\/file\/\d+)"/g,
    `src="$1?token=${encodeURIComponent(token)}"`,
  )
})

async function loadList() {
  diaries.value = await listDiaries(keyword.value || undefined)
}

function onSearch() {
  if (searchTimer.value) window.clearTimeout(searchTimer.value)
  searchTimer.value = window.setTimeout(loadList, 300)
}

async function openDiary(d: Diary) {
  const seq = ++openSeq
  const res = await getDiary(d.id)
  // 快速连续点击时仅采纳最后一次请求的响应，避免乱序返回导致详情串台
  if (seq !== openSeq) return
  current.value = res
  mode.value = 'view'
}

function startNew() {
  editing.value = null
  form.value = { title: '', contentHtml: '' }
  mode.value = 'edit'
}

function startEdit() {
  if (!current.value) return
  editing.value = current.value
  form.value = { title: current.value.title, contentHtml: current.value.contentHtml || '' }
  mode.value = 'edit'
}

function cancelEdit() {
  if (editing.value) {
    openDiary(editing.value)
  } else {
    mode.value = 'view'
  }
}

async function saveDiary() {
  if (!form.value.title.trim()) {
    ElMessage.warning('请填写日记标题')
    return
  }
  if (!form.value.contentHtml || form.value.contentHtml === '<p><br></p>') {
    ElMessage.warning('请填写日记内容')
    return
  }
  saving.value = true
  try {
    let saved: Diary
    if (editing.value) {
      saved = await updateDiary(editing.value.id, { ...form.value })
    } else {
      saved = await createDiary({ ...form.value })
    }
    ElMessage.success('已保存')
    mode.value = 'view'
    await loadList()
    current.value = await getDiary(saved.id)
  } finally {
    saving.value = false
  }
}

async function removeDiary() {
  if (!current.value) return
  if (!(await confirmBox(`删除日记「${current.value.title}」？`, '提示', { type: 'warning' }))) return
  await deleteDiary(current.value.id)
  ElMessage.success('已删除')
  current.value = null
  await loadList()
}

function onEditorCreated(editor: IDomEditor) {
  editorRef.value = editor
}

onBeforeUnmount(() => {
  const editor = editorRef.value
  if (editor) editor.destroy()
})

onMounted(loadList)
</script>

<style scoped>
.diary-page {
  padding: 4px;
}
.diary-item {
  padding: 10px 6px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
  border-radius: 6px;
}
.diary-item:hover,
.diary-item.active {
  background: #f5f7fa;
}
.diary-item-title {
  font-size: 14px;
  font-weight: 600;
}
.diary-item-excerpt {
  font-size: 12px;
  color: #909399;
  margin-top: 4px;
  display: -webkit-box;
  -webkit-line-clamp: 2;
  line-clamp: 2;
  -webkit-box-orient: vertical;
  overflow: hidden;
}
.diary-item-time {
  font-size: 12px;
  color: #c0c4cc;
  margin-top: 4px;
}
.editor-card {
  min-height: 560px;
}
.view-title {
  margin: 0;
  font-size: 20px;
}
.view-time {
  font-size: 12px;
  color: #909399;
  margin-top: 6px;
}
.view-content {
  line-height: 1.8;
  word-break: break-word;
}
.view-content :deep(img) {
  max-width: 100%;
  border-radius: 6px;
}
.title-input {
  margin-bottom: 12px;
}
.title-input :deep(.el-input__inner) {
  font-size: 16px;
  font-weight: 600;
}
.edit-ops {
  margin-top: 12px;
  display: flex;
  justify-content: flex-end;
}
</style>
