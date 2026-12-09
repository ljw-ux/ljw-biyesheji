<template>
  <div class="diary-page">
    <div class="page-banner">
      <h2>日记随笔</h2>
      <p>富文本记录心情，支持图片与关键词检索</p>
    </div>

    <!-- 日记列表（全宽卡片网格，点击弹出查看卡片） -->
    <el-card shadow="never">
      <template #header>
        <div class="card-head">
          <b>我的日记 · {{ diaries.length }} 篇</b>
          <el-button type="primary" @click="startNew">
            <el-icon style="margin-right: 4px"><Plus /></el-icon>写日记
          </el-button>
        </div>
      </template>
      <!-- 统计条：篇数/字数/本月/连续（纯前端计算） -->
      <div class="stats-bar">
        <div class="stat-item"><span class="stat-num">{{ stats.count }}</span><span class="stat-label">累计篇数</span></div>
        <div class="stat-item"><span class="stat-num">{{ stats.words }}</span><span class="stat-label">累计字数</span></div>
        <div class="stat-item"><span class="stat-num">{{ stats.monthCount }}</span><span class="stat-label">本月篇数</span></div>
        <div class="stat-item"><span class="stat-num">{{ stats.streak }}</span><span class="stat-label">连续天数</span></div>
      </div>
      <el-input v-model="keyword" placeholder="搜索标题或内容关键词" clearable @input="onSearch" class="search-bar">
        <template #prefix><el-icon><Search /></el-icon></template>
      </el-input>
      <!-- 列表区限高滚动，整页锁定视口；按月时间轴分组 -->
      <div class="diary-scroll">
        <el-empty v-if="diaries.length === 0" :description="keyword ? '未找到匹配日记' : '还没有日记，写一篇吧'" :image-size="80" />
        <div v-else class="timeline">
          <div v-for="g in grouped" :key="g.month" class="tl-group">
            <div class="tl-badge">
              {{ g.month }}
              <span class="tl-count">{{ g.items.length }} 篇</span>
            </div>
            <el-row :gutter="14">
              <el-col :xs="24" :sm="12" :lg="8" v-for="d in g.items" :key="d.id">
                <div class="diary-card" @click="openDiary(d)">
                  <div class="diary-card-head">
                    <span class="diary-card-title">{{ d.title }}</span>
                    <span class="diary-card-day">{{ (d.createdAt || '').slice(5, 10) }}</span>
                  </div>
                  <div class="diary-card-excerpt">{{ d.contentText || '（无文字内容）' }}</div>
                  <div class="diary-card-foot">
                    <span class="diary-card-time">{{ d.updatedAt?.replace('T', ' ').slice(0, 16) }}</span>
                    <span v-if="d.contentText" class="diary-card-words">{{ d.contentText.length }} 字</span>
                    <span class="diary-card-more">查看 →</span>
                  </div>
                </div>
              </el-col>
            </el-row>
          </div>
        </div>
      </div>
    </el-card>

    <!-- 新建 / 查看 / 编辑 弹窗卡片 -->
    <el-dialog
      v-model="dialogVisible"
      :title="dialogTitle"
      width="700px"
      class="diary-dialog"
      :class="{ 'view-dark-dialog': mode === 'view' }"
      :show-header="mode !== 'view'"
      :close-on-click-modal="false"
      @opened="onDialogOpened"
      @closed="onDialogClosed"
    >
      <!-- 查看态：深色卡片（日期 + 标题 + 正文段落 + 图片网格 / 视频），无状态标签 -->
      <div v-if="mode === 'view' && current" class="view-dark">
        <div class="view-top">
          <span class="view-date">{{ viewDate }}</span>
          <span class="view-close" title="关闭" @click="dialogVisible = false">
            <el-icon :size="18"><Close /></el-icon>
          </span>
        </div>
        <h2 class="view-title">{{ current.title }}</h2>
        <div class="view-paras">
          <p v-for="(p, i) in parsed.paragraphs" :key="i">{{ p }}</p>
          <p v-if="parsed.paragraphs.length === 0" class="view-nopara">（无文字内容）</p>
        </div>
        <div v-if="parsed.images.length || parsed.videos.length" class="view-grid">
          <!-- 缩略图走后端 480px 缩略图接口 + 懒加载；点击放大查看原图，可左右切换 -->
          <el-image
            v-for="(src, i) in parsed.images"
            :key="i"
            :src="thumbSrc(src)"
            :preview-src-list="parsed.images.map(previewSrc)"
            :initial-index="i"
            fit="cover"
            lazy
            preview-teleported
            hide-on-click-modal
            class="view-thumb"
          />
          <!-- 视频缩略格：与图片同尺寸进入网格；点击弹出大屏播放 -->
          <div v-for="(src, i) in parsed.videos" :key="'v' + i" class="view-video-card" @click="openVideo(i)">
            <video :src="tokenSrc(src) + '#t=0.1'" preload="metadata" muted class="view-video-poster"></video>
            <span class="view-video-play"><el-icon :size="22"><VideoPlay /></el-icon></span>
          </div>
        </div>
      </div>

      <!-- 编辑态（新建 / 编辑共用）：Ctrl+Enter 快捷保存 -->
      <div v-else-if="mode === 'edit'" @keydown.ctrl.enter.prevent="saveDiary">
        <el-input v-model="form.title" placeholder="日记标题" maxlength="50" class="title-input" />
        <div class="editor-wrap">
          <Toolbar :editor="editorRef" :default-config="toolbarConfig" class="editor-toolbar" />
          <Editor v-model="form.contentHtml" :default-config="editorConfig" style="height: 240px; overflow-y: hidden"
            @on-created="onEditorCreated" />
        </div>
      </div>

      <template #footer>
        <template v-if="mode === 'view'">
          <div class="view-footer">
            <div class="view-footer-nav">
              <el-button size="small" text type="primary" :disabled="navIndex >= diaries.length - 1"
                :title="navIndex < diaries.length - 1 ? diaries[navIndex + 1]?.title : ''"
                @click="gotoDiary(navIndex + 1)">← 上一篇</el-button>
              <el-button size="small" text type="primary" :disabled="navIndex <= 0"
                :title="navIndex > 0 ? diaries[navIndex - 1]?.title : ''"
                @click="gotoDiary(navIndex - 1)">下一篇 →</el-button>
            </div>
            <div class="view-footer-actions">
              <el-button @click="dialogVisible = false">关闭</el-button>
              <el-button type="danger" plain @click="removeDiary">删除</el-button>
              <el-button type="primary" @click="startEdit">编辑</el-button>
            </div>
          </div>
        </template>
        <template v-else>
          <el-button @click="cancelEdit">取消</el-button>
          <el-button type="primary" :loading="saving" @click="saveDiary">保存</el-button>
        </template>
      </template>
    </el-dialog>

    <!-- 视频大屏播放层（仿图片 viewer：深色遮罩 + 居中播放器，关闭即销毁释放带宽） -->
    <teleport to="body">
      <div v-if="videoViewer !== null" class="video-viewer" @click.self="closeVideo">
        <span class="video-viewer-close" title="关闭" @click="closeVideo">
          <el-icon :size="26"><Close /></el-icon>
        </span>
        <video
          v-if="videoViewer !== null && parsed.videos[videoViewer]"
          :src="tokenSrc(parsed.videos[videoViewer])"
          controls autoplay
          class="video-viewer-player"
        ></video>
      </div>
    </teleport>
  </div>
</template>

<script setup lang="ts">
defineOptions({ name: 'DiaryView' })
import '@wangeditor/editor/dist/css/style.css'
import { onBeforeUnmount, onMounted, ref, computed, nextTick } from 'vue'
import { ElMessage } from 'element-plus'
import { Search, Plus, Close } from '@element-plus/icons-vue'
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
const dialogVisible = ref(false)
const mode = ref<'view' | 'edit'>('view')
const editing = ref<Diary | null>(null)
const saving = ref(false)
const searchTimer = ref<number | null>(null)
let openSeq = 0 // openDiary 请求序号：响应返回时序号不匹配则丢弃

const form = ref({ title: '', contentHtml: '' })

const dialogTitle = computed(() => {
  if (mode.value === 'edit') return editing.value ? '编辑日记' : '新写日记'
  return '日记详情'
})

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
    // 视频上传：同样走统一文件接口
    uploadVideo: {
      async customUpload(file: File, insertFn: (url: string, poster?: string) => void) {
        try {
          const res = await uploadFile(file, 'diary')
          insertFn(`/api/file/${res.id}`)
          ElMessage.success('视频已上传')
        } catch {
          ElMessage.error('视频上传失败')
        }
      },
    },
  },
}

/** 查看态解析：正文拆为段落文字 + 图片列表 + 视频列表（图片/视频独立网格展示） */
const parsed = computed(() => {
  const empty = { paragraphs: [] as string[], images: [] as string[], videos: [] as string[] }
  if (!current.value?.contentHtml) return empty
  const doc = new DOMParser().parseFromString(current.value.contentHtml, 'text/html')
  const images: string[] = []
  const videos: string[] = []
  doc.querySelectorAll('img').forEach((n) => {
    const src = n.getAttribute('src')
    if (src) images.push(src)
  })
  doc.querySelectorAll('video').forEach((v) => {
    const src = v.getAttribute('src') || v.querySelector('source')?.getAttribute('src')
    if (src) videos.push(src)
  })
  doc.querySelectorAll('img,video').forEach((n) => n.remove())
  let paragraphs = Array.from(doc.querySelectorAll('p,div'))
    .map((p) => (p.textContent || '').trim())
    .filter((t) => t)
  if (paragraphs.length === 0) {
    const t = (doc.body.textContent || '').trim()
    if (t) paragraphs = [t]
  }
  return { paragraphs, images, videos }
})

const viewDate = computed(() => (current.value?.createdAt || current.value?.updatedAt || '').slice(0, 10))

/** 日期格式化：Date → yyyy-MM-dd（本月统计/连续天数用） */
function fmtDay(d: Date) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`
}

/** 统计条：累计篇数/累计字数/本月篇数/连续天数（纯前端计算） */
const stats = computed(() => {
  const list = diaries.value
  const words = list.reduce((sum, d) => sum + (d.contentText?.length || 0), 0)
  const now = new Date()
  const ym = fmtDay(now).slice(0, 7)
  const monthCount = list.filter((d) => (d.createdAt || '').startsWith(ym)).length
  const days = new Set(list.map((d) => (d.createdAt || '').slice(0, 10)))
  let streak = 0
  const cur = new Date(now.getFullYear(), now.getMonth(), now.getDate())
  // 今天没写则从昨天开始往前数连续
  if (!days.has(fmtDay(cur))) cur.setDate(cur.getDate() - 1)
  while (days.has(fmtDay(cur))) {
    streak++
    cur.setDate(cur.getDate() - 1)
  }
  return { count: list.length, words, monthCount, streak }
})

/** 按月分组（时间轴展示：yyyy年M月 + 篇数） */
const grouped = computed(() => {
  const map = new Map<string, Diary[]>()
  for (const d of diaries.value) {
    const t = d.createdAt || ''
    const key = `${t.slice(0, 4)}年${Number(t.slice(5, 7))}月`
    if (!map.has(key)) map.set(key, [])
    map.get(key)!.push(d)
  }
  return Array.from(map.entries()).map(([month, items]) => ({ month, items }))
})

/** 查看弹窗导航：当前篇在列表中的索引与相邻跳转 */
const navIndex = computed(() => diaries.value.findIndex((d) => d.id === current.value?.id))

function gotoDiary(idx: number) {
  const d = diaries.value[idx]
  if (!d) return
  openDiary(d)
  // 切换后弹窗内容回顶
  nextTick(() => document.querySelector('.diary-page .diary-dialog .el-dialog__body')?.scrollTo({ top: 0 }))
}

/** 视频大屏播放：索引为 null 时不渲染（关闭即卸载 video，停止下载） */
const videoViewer = ref<number | null>(null)
function openVideo(i: number) {
  videoViewer.value = i
}
function closeVideo() {
  videoViewer.value = null
}

/** 图片/视频地址补 query token（媒体标签无法带请求头） */
function tokenSrc(src: string) {
  if (!src || src.includes('token=')) return src
  const token = userStore.token || ''
  return src + (src.includes('?') ? '&' : '?') + `token=${encodeURIComponent(token)}`
}

/** 缩略图地址：本系统文件改走后端 480px 缩略图接口（避免原图几十 MB 直接当小图加载） */
function thumbSrc(src: string) {
  const m = src?.match(/^\/api\/file\/(\d+)$/)
  return m ? tokenSrc(`/api/file/${m[1]}/thumb`) : tokenSrc(src)
}

/** 放大预览地址：1600px 预览图（几百 KB 级别秒开，替代几十 MB 原图） */
function previewSrc(src: string) {
  const m = src?.match(/^\/api\/file\/(\d+)$/)
  return m ? tokenSrc(`/api/file/${m[1]}/preview`) : tokenSrc(src)
}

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
  dialogVisible.value = true
}

function startNew() {
  editing.value = null
  current.value = null
  form.value = { title: '', contentHtml: '' }
  mode.value = 'edit'
  dialogVisible.value = true
}

function startEdit() {
  if (!current.value) return
  editing.value = current.value
  form.value = { title: current.value.title, contentHtml: current.value.contentHtml || '' }
  mode.value = 'edit'
}

function cancelEdit() {
  if (editing.value) {
    // 从编辑返回查看态
    mode.value = 'view'
  } else {
    dialogVisible.value = false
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
    dialogVisible.value = false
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
  dialogVisible.value = false
  current.value = null
  await loadList()
}

function onEditorCreated(editor: IDomEditor) {
  editorRef.value = editor
  // 自动聚焦建立选区：无选区时 wangEditor 的上传/插入类菜单为 disabled
  try {
    editor.focus()
  } catch {
    // 弹窗动画未完成时聚焦失败可忽略，onDialogOpened 会再次聚焦兜底
  }
}

/** 弹窗动画结束后再次聚焦（确保选区建立，上传菜单可用） */
function onDialogOpened() {
  const editor = editorRef.value
  if (mode.value === 'edit' && editor) {
    try {
      editor.focus()
    } catch {
      // 忽略聚焦异常
    }
  }
}

// 弹窗关闭：复位查看态并销毁富文本实例（edit 态的 Editor 随 v-if 卸载）
function onDialogClosed() {
  const editor = editorRef.value
  if (editor) {
    try {
      editor.destroy()
    } catch {
      // 实例已随组件卸载销毁时忽略
    }
    editorRef.value = null
  }
  mode.value = 'view'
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
  /* 整页锁定视口：高度=视口-顶栏60-内容区上下padding40，页面级滚动条消失 */
  height: calc(100vh - 100px);
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.diary-page :deep(.page-banner) {
  flex-shrink: 0;
  margin-bottom: 14px;
}
/* 列表卡弹性填充剩余高度 */
.diary-page :deep(> .el-card) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.diary-page :deep(.el-card__header) {
  flex-shrink: 0;
}
.diary-page :deep(.el-card__body) {
  flex: 1;
  min-height: 0;
  display: flex;
  flex-direction: column;
  overflow: hidden;
}
.search-bar {
  margin-bottom: 14px;
  flex-shrink: 0;
}
/* 列表区内部滚动：滑块按需出现，横向溢出裁剪 */
.diary-scroll {
  flex: 1;
  min-height: 0;
  overflow-y: auto;
  overflow-x: hidden;
  padding-right: 4px;
}
.search-bar {
  margin-bottom: 14px;
}
/* 统计条：篇数/字数/本月/连续 */
.stats-bar {
  display: flex;
  gap: 32px;
  padding: 10px 16px;
  margin-bottom: 14px;
  border-radius: 10px;
  background: var(--surface-soft);
  flex-shrink: 0;
}
.stat-item {
  display: flex;
  align-items: baseline;
  gap: 6px;
}
.stat-num {
  font-size: 20px;
  font-weight: 700;
  color: var(--brand-primary);
  font-variant-numeric: tabular-nums;
}
.stat-label {
  font-size: 12px;
  color: var(--text-secondary);
}
/* 时间轴：左侧轴线 + 月份徽章 */
.timeline {
  position: relative;
  padding-left: 18px;
}
.timeline::before {
  content: '';
  position: absolute;
  left: 5px;
  top: 10px;
  bottom: 10px;
  width: 2px;
  border-radius: 1px;
  background: var(--border-soft);
}
.tl-group {
  position: relative;
}
.tl-group + .tl-group {
  margin-top: 8px;
}
.tl-badge {
  position: relative;
  display: flex;
  align-items: baseline;
  gap: 8px;
  font-size: 14px;
  font-weight: 700;
  color: var(--text-primary);
  margin-bottom: 12px;
  padding-top: 2px;
}
.tl-badge::before {
  content: '';
  position: absolute;
  left: -17px;
  top: 6px;
  width: 10px;
  height: 10px;
  border-radius: 50%;
  background: var(--brand-primary);
  box-shadow: 0 0 0 3px var(--surface-card);
}
.tl-count {
  font-size: 12px;
  font-weight: 400;
  color: var(--text-secondary);
}
/* 日记卡片网格（纯文字卡：标题/摘要/底部信息） */
.diary-card {
  border: 1px solid var(--border-soft);
  border-radius: 12px;
  padding: 14px 16px;
  margin-bottom: 14px;
  cursor: pointer;
  background: var(--surface-card);
  transition: transform 0.18s, box-shadow 0.18s, border-color 0.18s;
  min-height: 128px;
  display: flex;
  flex-direction: column;
}
.diary-card:hover {
  transform: translateY(-3px);
  box-shadow: 0 8px 20px rgba(99, 102, 241, 0.14);
  border-color: var(--el-color-primary-light-7);
}
.diary-card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 8px;
  min-width: 0;
}
.diary-card-title {
  font-size: 15px;
  font-weight: 700;
  color: var(--text-primary);
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
.diary-card-day {
  flex-shrink: 0;
  font-size: 12px;
  color: var(--text-placeholder);
  font-variant-numeric: tabular-nums;
}
.diary-card-excerpt {
  flex: 1;
  font-size: 13px;
  color: var(--text-secondary);
  margin-top: 8px;
  display: -webkit-box;
  -webkit-line-clamp: 3;
  line-clamp: 3;
  -webkit-box-orient: vertical;
  overflow: hidden;
  line-height: 1.6;
}
.diary-card-foot {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 10px;
}
.diary-card-time {
  font-size: 12px;
  color: var(--text-placeholder);
}
.diary-card-words {
  font-size: 12px;
  color: var(--brand-primary);
  opacity: 0.75;
}
.diary-card-more {
  margin-left: auto;
  font-size: 12px;
  color: var(--brand-primary);
  opacity: 0;
  transition: opacity 0.18s;
}
.diary-card:hover .diary-card-more {
  opacity: 1;
}
/* 查看态弹窗 footer：左侧上一篇/下一篇导航 + 右侧操作按钮 */
.view-footer {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.view-footer-nav {
  display: flex;
  align-items: center;
  min-width: 0;
}
.view-footer-nav .el-button {
  max-width: 150px;
  overflow: hidden;
  text-overflow: ellipsis;
}
/* 弹窗整体限高：完整暴露于视口内，内容过多时 body 滚动 */
.diary-page :deep(.diary-dialog) {
  margin-top: 5vh;
  display: flex;
  flex-direction: column;
  max-height: 88vh;
}
.diary-page :deep(.diary-dialog .el-dialog__body) {
  flex: 1;
  overflow-y: auto;
  padding-top: 10px;
  padding-bottom: 10px;
}
/* 查看态弹窗（白底卡片：日期/标题/正文/图片网格，无状态标签） */
.diary-page :deep(.view-dark-dialog .el-dialog__header) {
  display: none;
}
.diary-page :deep(.view-dark-dialog .el-dialog__footer) {
  border-top: none;
}
.view-dark .view-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.view-dark .view-date {
  color: var(--text-secondary);
  font-size: 14px;
}
.view-dark .view-close {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: var(--text-secondary);
  cursor: pointer;
  transition: background 0.15s, color 0.15s;
}
.view-dark .view-close:hover {
  background: var(--surface-dim);
  color: var(--text-primary);
}
.view-dark .view-title {
  margin: 6px 0 14px;
  font-size: 22px;
  font-weight: 700;
  color: var(--el-text-color-primary);
  word-break: break-word;
}
.view-dark .view-paras p {
  margin: 0 0 10px;
  font-size: 14px;
  line-height: 1.9;
  color: var(--el-text-color-regular);
  word-break: break-word;
}
.view-dark .view-nopara {
  color: var(--text-placeholder);
}
.view-dark .view-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(86px, 1fr));
  gap: 8px;
  margin: 6px 0 14px;
}
.view-dark .view-thumb {
  width: 100%;
  height: 86px;
  border-radius: 8px;
  display: block;
  cursor: zoom-in;
}
.view-dark .view-video-card {
  position: relative;
  height: 86px;
  border-radius: 8px;
  overflow: hidden;
  cursor: pointer;
  background: #000;
}
.view-dark .view-video-poster {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
}
.view-dark .view-video-play {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  background: rgba(0, 0, 0, 0.25);
  transition: background 0.15s;
}
.view-dark .view-video-card:hover .view-video-play {
  background: rgba(0, 0, 0, 0.45);
}
/* 视频大屏播放层 */
.video-viewer {
  position: fixed;
  inset: 0;
  z-index: 2100;
  background: rgba(0, 0, 0, 0.85);
  display: flex;
  align-items: center;
  justify-content: center;
}
.video-viewer-player {
  max-width: 90vw;
  max-height: 88vh;
  border-radius: 8px;
  background: #000;
  outline: none;
}
.video-viewer-close {
  position: absolute;
  top: 20px;
  right: 24px;
  width: 40px;
  height: 40px;
  border-radius: 50%;
  display: flex;
  align-items: center;
  justify-content: center;
  color: #fff;
  cursor: pointer;
  transition: background 0.15s;
}
.video-viewer-close:hover {
  background: rgba(255, 255, 255, 0.15);
}
/* 编辑态 */
.title-input {
  margin-bottom: 12px;
}
.title-input :deep(.el-input__inner) {
  font-size: 16px;
  font-weight: 600;
}
.editor-wrap {
  border: 1px solid var(--el-border-color);
  border-radius: 6px;
  z-index: 100;
}
.editor-toolbar {
  border-bottom: 1px solid var(--el-border-color);
}
/* 深色模式：wangEditor 走 --w-e-* CSS 变量，覆盖为暗色皮肤 */
html.dark .editor-wrap {
  --w-e-toolbar-background-color: #232736;
  --w-e-toolbar-color: #cbd5e1;
  --w-e-toolbar-active-color: #e5e7eb;
  --w-e-toolbar-active-bg-color: #2a2e3f;
  --w-e-toolbar-border-color: #2a2e3f;
  --w-e-textarea-bg-color: #1b1e2b;
  --w-e-textarea-color: #e5e7eb;
  --w-e-textarea-border-color: #2a2e3f;
  --w-e-textarea-slight-border-color: #2a2e3f;
  --w-e-textarea-code-bg-color: #232736;
  --w-e-modal-bg-color: #232736;
  --w-e-modal-button-bg-color: #2a2e3f;
  --w-e-modal-border-color: #2a2e3f;
}
/* wangEditor 在 .w-e-bar 上自带变量定义且其 DOM 无 scoped 属性，须 :deep 同层级覆盖 */
html.dark .editor-wrap :deep(.w-e-toolbar),
html.dark .editor-wrap :deep(.w-e-bar) {
  --w-e-toolbar-bg-color: #232736;
  --w-e-toolbar-color: #cbd5e1;
  --w-e-toolbar-active-color: #e5e7eb;
  --w-e-toolbar-active-bg-color: #2a2e3f;
  --w-e-toolbar-border-color: #2a2e3f;
}
</style>
