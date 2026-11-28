import request from '../utils/request'

export interface UserSettings {
  ai_read?: { expense?: boolean; health?: boolean; schedule?: boolean }
  butler?: { daily_enabled?: boolean; daily_time?: string; ai_polish?: boolean }
  health_thresholds?: {
    sleep_min?: number
    sleep_days?: number
    exercise_gap_days?: number
    mood_min?: number
    mood_days?: number
  }
  avatar_file_id?: number
}

export function getSettings() {
  return request.get<never, UserSettings>('/user/settings')
}

export function saveSettings(patch: UserSettings) {
  return request.put('/user/settings', patch)
}

export function updateProfile(data: { nickname?: string; email?: string }) {
  return request.put('/user/profile', data)
}
