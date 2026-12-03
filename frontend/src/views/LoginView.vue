<template>
  <div class="login-page">
    <div class="deco deco-1" />
    <div class="deco deco-2" />
    <el-card class="login-card">
      <div class="brand-badge">生</div>
      <h2 class="title">个人生活管理系统</h2>
      <p class="subtitle">记录生活 · 管理时间 · AI 陪伴</p>
      <el-tabs v-model="mode">
        <el-tab-pane label="登录" name="login">
          <el-form :model="loginForm" label-width="0" @keyup.enter="onLogin">
            <el-form-item>
              <el-input v-model="loginForm.username" placeholder="用户名" size="large" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="loginForm.password" type="password" placeholder="密码" size="large" show-password />
            </el-form-item>
            <el-button type="primary" size="large" style="width: 100%" :loading="loading" @click="onLogin">
              登 录
            </el-button>
          </el-form>
        </el-tab-pane>
        <el-tab-pane label="注册" name="register">
          <el-form :model="regForm" label-width="0" @keyup.enter="onRegister">
            <el-form-item>
              <el-input v-model="regForm.username" placeholder="用户名" size="large" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="regForm.nickname" placeholder="昵称（可选）" size="large" />
            </el-form-item>
            <el-form-item>
              <el-input v-model="regForm.password" type="password" placeholder="密码" size="large" show-password />
            </el-form-item>
            <el-button type="success" size="large" style="width: 100%" :loading="loading" @click="onRegister">
              注 册
            </el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useUserStore } from '../stores/user'

const router = useRouter()
const route = useRoute()
const userStore = useUserStore()
const mode = ref('login')
const loading = ref(false)

const loginForm = reactive({ username: '', password: '' })
const regForm = reactive({ username: '', nickname: '', password: '' })

async function onLogin() {
  if (!loginForm.username || !loginForm.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    await userStore.login(loginForm.username, loginForm.password)
    ElMessage.success('登录成功')
    // 按来源页回跳；redirect 仅允许站内路径（以 / 开头且不以 // 开头），否则回退首页
    const redirect = route.query.redirect as string | undefined
    const target = redirect && redirect.startsWith('/') && !redirect.startsWith('//') ? redirect : '/'
    router.push(target)
  } catch {
    /* request.ts 已统一弹出错误提示，这里捕获避免未处理 rejection */
  } finally {
    loading.value = false
  }
}

async function onRegister() {
  if (!regForm.username || !regForm.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    await userStore.register(regForm.username, regForm.password, regForm.nickname || undefined)
    ElMessage.success('注册成功，请登录')
    mode.value = 'login'
    loginForm.username = regForm.username
    loginForm.password = ''
  } catch {
    /* request.ts 已统一弹出错误提示，这里捕获避免未处理 rejection */
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  height: 100%;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--brand-gradient);
  position: relative;
  overflow: hidden;
}
.deco {
  position: absolute;
  border-radius: 50%;
  background: rgba(255, 255, 255, 0.1);
  pointer-events: none;
}
.deco-1 {
  width: 320px;
  height: 320px;
  left: -100px;
  top: -120px;
}
.deco-2 {
  width: 260px;
  height: 260px;
  right: -80px;
  bottom: -100px;
}
.login-card {
  width: 400px;
  padding: 10px 14px;
  border-radius: var(--radius-lg);
  box-shadow: 0 16px 40px rgba(30, 27, 75, 0.35);
  position: relative;
  z-index: 1;
}
.brand-badge {
  width: 52px;
  height: 52px;
  margin: 4px auto 0;
  border-radius: 16px;
  background: var(--brand-gradient);
  color: #fff;
  font-size: 24px;
  font-weight: 700;
  display: flex;
  align-items: center;
  justify-content: center;
  box-shadow: 0 6px 16px rgba(102, 126, 234, 0.4);
}
.title {
  text-align: center;
  margin: 12px 0 4px;
  color: var(--text-primary);
  font-weight: 700;
}
.subtitle {
  text-align: center;
  margin: 0 0 8px;
  color: var(--text-secondary);
  font-size: 13px;
}
</style>
