<template>
  <div class="profile-page">
    <div class="page-banner">
      <h2>个人设置</h2>
      <p>资料维护 · AI 数据授权 · 管家服务配置 · 健康阈值</p>
    </div>
    <el-row :gutter="16">
      <!-- 个人资料 -->
      <el-col :span="12">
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
      </el-col>

      <!-- AI 隐私授权 -->
      <el-col :span="12">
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
        <el-col :span="8">
          <div class="switch-row">
            <span>启用每日主动巡检</span>
            <el-switch v-model="settings.butler!.daily_enabled!" />
          </div>
        </el-col>
        <el-col :span="8">
          <div class="switch-row">
            <span>巡检时间</span>
            <el-time-select v-model="settings.butler!.daily_time" start="07:00" end="23:00" step="00:30" size="small" />
          </div>
        </el-col>
        <el-col :span="8">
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
  </div>
</template>

<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'
import { getSettings, saveSettings as saveUserSettings, updateProfile, type UserSettings } from '../api/settings'
import { uploadFile } from '../api/file'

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
</style>
