<template>
  <div class="profile-page">
    <div class="page-banner">
      <h2>个人设置</h2>
      <p>资料维护 · 修改密码 · AI 数据授权 · 管家服务配置 · 定时提醒 · 健康阈值</p>
    </div>
    <el-row :gutter="16">
      <!-- 个人资料 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
          <template #header><b>个人资料</b></template>
          <el-form label-width="70px">
            <el-form-item label="用户名">
              <el-input :model-value="userStore.userInfo?.username" disabled />
            </el-form-item>
            <el-form-item label="昵称">
              <el-input v-model="profile.nickname" placeholder="昵称" />
            </el-form-item>
            <el-form-item label="邮箱">
              <el-input v-model="profile.email" placeholder="邮箱" />
            </el-form-item>
            <el-form-item label="头像">
              <input type="file" accept="image/*" @change="onAvatarChange" />
              <span class="tip">上传后自动保存</span>
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="saving" @click="saveProfile">保存资料</el-button>
            </el-form-item>
          </el-form>
        </el-card>

        <!-- 修改密码 -->
        <el-card shadow="never" style="margin-top: 16px">
          <template #header><b>修改密码</b></template>
          <el-form label-width="90px">
            <el-form-item label="原密码">
              <el-input v-model="pwdForm.oldPassword" type="password" show-password placeholder="请输入原密码" />
            </el-form-item>
            <el-form-item label="新密码">
              <el-input v-model="pwdForm.newPassword" type="password" show-password placeholder="6-20 位" />
            </el-form-item>
            <el-form-item label="确认新密码">
              <el-input v-model="pwdForm.confirmPassword" type="password" show-password
                placeholder="请再次输入新密码" @keyup.enter="onChangePassword" />
            </el-form-item>
            <el-form-item>
              <el-button type="primary" :loading="pwdSaving" @click="onChangePassword">修改密码</el-button>
            </el-form-item>
          </el-form>
        </el-card>
      </el-col>

      <!-- AI 隐私授权 -->
      <el-col :xs="24" :lg="12">
        <el-card shadow="never">
          <template #header><b>AI 数据授权</b><span class="tip">控制生活管家可读取的数据类型</span></template>
          <div class="switch-row">
            <span>消费数据</span>
            <el-switch v-model="settings.ai_read!.expense!" />
          </div>
          <div class="switch-row">
            <span>健康数据</span>
            <el-switch v-model="settings.ai_read!.health!" />
          </div>
          <div class="switch-row">
            <span>日程数据</span>
            <el-switch v-model="settings.ai_read!.schedule!" />
          </div>
        </el-card>

        <el-card shadow="never" style="margin-top: 16px">
          <template #header><b>健康提醒阈值</b></template>
          <div class="threshold-row">
            <span>睡眠不足阈值（小时/天）</span>
            <el-input-number v-model="settings.health_thresholds!.sleep_min" :min="4" :max="12" :step="0.5" size="small" />
          </div>
          <div class="threshold-row">
            <span>连续多少天睡眠不足则提醒</span>
            <el-input-number v-model="settings.health_thresholds!.sleep_days" :min="1" :max="14" size="small" />
          </div>
          <div class="threshold-row">
            <span>多少天未运动则提醒</span>
            <el-input-number v-model="settings.health_thresholds!.exercise_gap_days" :min="1" :max="30" size="small" />
          </div>
          <div class="threshold-row">
            <span>心情低于该值视为低落（1-5）</span>
            <el-input-number v-model="settings.health_thresholds!.mood_min" :min="1" :max="5" size="small" />
          </div>
          <div class="threshold-row">
            <span>连续多少天心情低落则提醒</span>
            <el-input-number v-model="settings.health_thresholds!.mood_days" :min="1" :max="14" size="small" />
          </div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" style="margin-top: 16px">
      <template #header><b>管家主动服务</b></template>
      <el-row :gutter="24">
        <el-col :xs="24" :sm="8">
          <div class="switch-row">
            <span>启用每日主动巡检</span>
            <el-switch v-model="settings.butler!.daily_enabled!" />
          </div>
        </el-col>
        <el-col :xs="24" :sm="8">
          <div class="switch-row">
            <span>巡检时间</span>
            <el-time-select v-model="settings.butler!.daily_time" start="07:00" end="23:00" step="00:30" size="small" />
          </div>
        </el-col>
        <el-col :xs="24" :sm="8">
          <div class="switch-row">
            <span>AI 润色提醒文案</span>
            <el-switch v-model="settings.butler!.ai_polish!" />
          </div>
        </el-col>
      </el-row>
      <div class="save-bar">
        <el-button type="primary" :loading="saving" @click="saveSettings">保存全部设置</el-button>
      </div>
    </el-card>

    <!-- 定时提醒规则 -->
    <el-card shadow="never" style="margin-top: 16px">
      <template #header>
        <div class="card-head">
          <b>定时提醒规则</b><span class="tip">到点后推送到通知中心，也可对生活管家说“每天22点提醒我…”</span>
        </div>
      </template>
      <el-empty v-if="rules.length === 0" description="暂无提醒规则" :image-size="60" />
      <div v-for="r in rules" :key="r.id" class="rule-row">
        <el-tag size="small" :type="r.enabled ? 'success' : 'info'">
          {{ r.enabled ? '启用中' : '已停用' }}
        </el-tag>
        <span class="rule-time"><el-icon><AlarmClock /></el-icon>{{ parseTime(r.config) }}</span>
        <span class="rule-text">{{ parseText(r.config) }}</span>
        <el-switch :model-value="r.enabled" @change="(v: any) => toggleRule(r, v)" />
        <el-button size="small" type="danger" link @click="delRule(r)">删除</el-button>
      </div>
      <div class="rule-add">
        <el-time-select v-model="newRule.time" start="00:00" end="23:30" step="00:30" placeholder="提醒时间"
          size="small" style="width: 130px" />
        <el-input v-model="newRule.text" placeholder="提醒内容，如：写日记" size="small" maxlength="50"
          style="width: 240px" @keyup.enter="addRule" />
        <el-button size="small" type="primary" plain :loading="ruleSaving" @click="addRule">添加规则</el-button>
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { AlarmClock } from '@element-plus/icons-vue'
import { confirmBox } from '../utils/confirm'
import { useUserStore } from '../stores/user'
import { changePassword } from '../api/auth'
import { getSettings, saveSettings as saveUserSettings, updateProfile, type UserSettings } from '../api/settings'
import { uploadFile } from '../api/file'
import { listRules, createRule, updateRule, deleteRule, type ReminderRule } from '../api/reminder'

const userStore = useUserStore()
const saving = ref(false)
const profile = reactive({ nickname: '', email: '' })

const settings = reactive<UserSettings>({
  ai_read: { expense: true, health: true, schedule: true },
  butler: { daily_enabled: true, daily_time: '21:00', ai_polish: true },
  health_thresholds: { sleep_min: 6, sleep_days: 3, exercise_gap_days: 5, mood_min: 2, mood_days: 3 },
})

onMounted(async () => {
  await userStore.fetchUserInfo().catch(() => {})
  profile.nickname = userStore.userInfo?.nickname || ''
  profile.email = userStore.userInfo?.email || ''
  const s = await getSettings()
  Object.assign(settings, s)
})

async function saveProfile() {
  saving.value = true
  try {
    await updateProfile({ nickname: profile.nickname, email: profile.email })
    await userStore.fetchUserInfo()
    ElMessage.success('资料已保存')
  } finally {
    saving.value = false
  }
}

async function onAvatarChange(e: Event) {
  const input = e.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) return
  saving.value = true
  try {
    const res = await uploadFile(file, 'avatar')
    await updateProfile({ nickname: profile.nickname, email: profile.email })
    // 头像文件 id 记入设置，供页面展示
    await saveUserSettings({ avatar_file_id: res.id } as any)
    ElMessage.success('头像已上传')
  } finally {
    saving.value = false
    input.value = ''
  }
}

async function saveSettingsFn() {
  saving.value = true
  try {
    await saveUserSettings({ ...settings })
    ElMessage.success('设置已保存')
  } finally {
    saving.value = false
  }
}

const saveSettings = saveSettingsFn

// ---------- 修改密码 ----------
const pwdForm = reactive({ oldPassword: '', newPassword: '', confirmPassword: '' })
const pwdSaving = ref(false)

async function onChangePassword() {
  if (!pwdForm.oldPassword || !pwdForm.newPassword || !pwdForm.confirmPassword) {
    ElMessage.warning('请填写完整密码信息')
    return
  }
  if (pwdForm.newPassword.length < 6 || pwdForm.newPassword.length > 20) {
    ElMessage.warning('新密码长度需为 6-20 位')
    return
  }
  if (pwdForm.newPassword !== pwdForm.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  if (pwdForm.newPassword === pwdForm.oldPassword) {
    ElMessage.warning('新密码不能与原密码相同')
    return
  }
  pwdSaving.value = true
  try {
    await changePassword({ oldPassword: pwdForm.oldPassword, newPassword: pwdForm.newPassword })
    // 改密成功后主动清理本地会话并跳转登录页（后端已作废旧 token）
    ElMessage.success('密码修改成功，请重新登录')
    userStore.logout()
    router.push('/login')
  } catch {
    /* request 层已统一提示错误 */
  } finally {
    pwdSaving.value = false
  }
}

// ---------- 定时提醒规则 ----------
const rules = ref<ReminderRule[]>([])
const router = useRouter()

const ruleSaving = ref(false)
const newRule = reactive({ time: '', text: '' })

async function loadRules() {
  // 只展示自定义规则（budget/health 由系统内部使用）
  rules.value = (await listRules()).filter(r => r.type === 'custom')
}

function parseTime(config: string) {
  try {
    return JSON.parse(config).time || '--'
  } catch {
    return '--'
  }
}

function parseText(config: string) {
  try {
    return JSON.parse(config).text || '(无内容)'
  } catch {
    return '(无内容)'
  }
}

async function addRule() {
  if (!newRule.time) {
    ElMessage.warning('请选择提醒时间')
    return
  }
  if (!newRule.text.trim()) {
    ElMessage.warning('请填写提醒内容')
    return
  }
  ruleSaving.value = true
  try {
    await createRule('custom', { time: newRule.time, text: newRule.text.trim() })
    ElMessage.success('提醒规则已添加')
    newRule.time = ''
    newRule.text = ''
    await loadRules()
  } finally {
    ruleSaving.value = false
  }
}

async function toggleRule(r: ReminderRule, enabled: any) {
  const on = enabled === true
  await updateRule(r.id, r.type, JSON.parse(r.config), on)
  r.enabled = on
  ElMessage.success(on ? '规则已启用' : '规则已停用')
}

async function delRule(r: ReminderRule) {
  if (!(await confirmBox(`删除「每天 ${parseTime(r.config)} ${parseText(r.config)}」的提醒？`, '删除规则',
    { type: 'warning' }))) return
  await deleteRule(r.id)
  await loadRules()
  ElMessage.success('规则已删除')
}

onMounted(loadRules)
</script>

<style scoped>
.profile-page {
  padding: 4px;
}
.tip {
  font-size: 12px;
  color: #909399;
  margin-left: 8px;
}
.switch-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 10px 4px;
}
.threshold-row {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 8px 4px;
}
.save-bar {
  margin-top: 12px;
  display: flex;
  justify-content: flex-end;
}
.rule-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 4px;
  border-bottom: 1px dashed #ebeef5;
}
.rule-time {
  display: flex;
  align-items: center;
  gap: 4px;
  font-weight: 600;
  color: var(--brand-primary);
  min-width: 70px;
}
.rule-text {
  flex: 1;
  color: var(--text-regular);
  font-size: 14px;
}
.rule-add {
  display: flex;
  align-items: center;
  gap: 10px;
  margin-top: 14px;
}
</style>
