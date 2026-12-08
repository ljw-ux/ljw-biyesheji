import request from '../utils/request'

export interface UserSettings {
  ai_read?: { expense?: boolean; health?: boolean; schedule?: boolean }
  butler?: { daily_enabled?: boolean; daily_time?: string; ai_polish?: boolean }
  /** 邮件通知偏好：按通知类型控制是否接收邮件（缺省 true） */
  mail_notify?: Record<string, boolean>
  health_thresholds?: {
    sleep_min?: number
    sleep_days?: number
    exercise_gap_days?: number
    mood_min?: number
    mood_days?: number
  }
}

export function getSettings() {
  return request.get<never, UserSettings>('/user/settings')
}

export function saveSettings(patch: UserSettings) {
  return request.put('/user/settings', patch)
}

export function updateProfile(data: { email?: string }) {
  return request.put('/user/profile', data)
}

/** 更新头像：传入已上传的头像文件 id，后端记入 user.avatar */
export function updateAvatar(fileId: number) {
  return request.put('/user/avatar', { fileId })
}
