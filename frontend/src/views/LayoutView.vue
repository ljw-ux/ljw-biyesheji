<template>
  <el-container class="layout">
    <el-aside :width="isCollapse ? '64px' : '220px'" class="aside">
      <div class="logo" :class="{ mini: isCollapse }">
        <span class="logo-badge">
          <!-- 树苗 logo：Remix Icon plant-line（Element Plus 图标同源风格，fill + currentColor） -->
          <svg viewBox="0 0 24 24" fill="currentColor" width="18" height="18" xmlns="http://www.w3.org/2000/svg">
            <path d="M5.99805 2C8.68733 2 11.0224 3.51653 12.1947 5.74104C13.372 4.08252 15.3086 3 17.498 3H20.998V5.5C20.998 9.08985 18.0879 12 14.498 12H12.998V13H17.998V20C17.998 21.1046 17.1026 22 15.998 22H7.99805C6.89348 22 5.99805 21.1046 5.99805 20V13H10.998V11H8.99805C5.13205 11 1.99805 7.86599 1.99805 4V2H5.99805ZM15.998 15H7.99805V20H15.998V15ZM18.998 5H17.498C15.0128 5 12.998 7.01472 12.998 9.5V10H14.498C16.9833 10 18.998 7.98528 18.998 5.5V5ZM5.99805 4H3.99805C3.99805 6.76142 6.23662 9 8.99805 9H10.998C10.998 6.23858 8.75947 4 5.99805 4Z" />
          </svg>
        </span>
        <span v-show="!isCollapse">生活管理系统</span>
      </div>
      <el-menu :default-active="$route.path" router text-color="#c7cbf5"
        active-text-color="#ffffff" class="side-menu"
        :collapse="isCollapse" :collapse-transition="false">
        <el-menu-item v-for="m in menus" :key="m.path" :index="m.path">
          <el-icon><component :is="m.icon" /></el-icon>
          <span>{{ m.title }}</span>
        </el-menu-item>
      </el-menu>
      <!-- 侧边栏底部：深色模式开关条 -->
      <div class="aside-theme" :class="{ mini: isCollapse }" @click="toggleTheme">
        <span class="aside-theme-icon">
          <el-icon :size="17"><component :is="isDark ? Sunny : Moon" /></el-icon>
        </span>
        <span v-show="!isCollapse" class="aside-theme-text">{{ isDark ? '浅色模式' : '深色模式' }}</span>
      </div>
    </el-aside>
    <el-container>
      <el-header class="header">
        <!-- 侧边栏折叠/展开按钮 -->
        <el-button :icon="isCollapse ? Expand : Fold" circle text @click="toggleSidebar" class="fold-btn" />
        <span class="page-title">{{ $route.meta.title }}</span>
        <div class="header-right">
          <span class="greeting">{{ greeting }}，{{ userStore.userInfo?.username || '同学' }}</span>
          <el-badge :value="notifStore.unread" :hidden="notifStore.unread === 0" :max="99">
            <el-button :icon="Bell" circle text @click="drawerVisible = true" />
          </el-badge>
          <el-dropdown @command="onCommand">
            <span class="user-info">
              <img v-if="avatarSrc" :src="avatarSrc" class="user-avatar-sm" alt="头像" />
              <el-icon v-else><User /></el-icon>
              {{ userStore.userInfo?.username || '用户' }}
              <el-icon><ArrowDown /></el-icon>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main">
        <router-view v-slot="{ Component }">
          <transition name="page-fade" mode="out-in">
            <keep-alive>
              <component :is="Component" />
            </keep-alive>
          </transition>
        </router-view>
      </el-main>
    </el-container>

    <!-- 通知中心抽屉 -->
    <el-drawer v-model="drawerVisible" title="通知中心" size="380px">
      <div class="notify-toolbar">
        <el-button size="small" type="primary" link :disabled="notifStore.unread === 0" @click="notifStore.readAll()">
          全部已读
        </el-button>
      </div>
      <el-empty v-if="notifStore.list.length === 0" description="暂无通知" />
      <div v-for="n in notifStore.list" :key="n.id" class="notify-item" :class="{ unread: !n.isRead }"
        @click="onNotifyClick(n)">
        <div class="notify-head">
          <el-tag size="small" :type="n.source === 'butler' ? 'success' : 'info'">
            {{ n.source === 'butler' ? '管家' : '系统' }}
          </el-tag>
          <span class="notify-title">{{ n.title }}</span>
        </div>
        <div class="notify-content">{{ n.content }}</div>
        <div class="notify-time">{{ n.createdAt?.replace('T', ' ').slice(0, 19) }}</div>
      </div>
      <div v-if="notifStore.list.length > 0" class="notify-more">
        <el-button v-if="notifStore.hasMore" size="small" text type="primary"
          :loading="notifStore.loadingMore" @click="notifStore.loadMore()">加载更多</el-button>
        <span v-else class="notify-end">— 没有更多了 —</span>
      </div>
    </el-drawer>
  </el-container>
</template>

<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Bell, User, ArrowDown, Expand, Fold, Sunny, Moon } from '@element-plus/icons-vue'
import { useUserStore } from '../stores/user'
import { useNotificationStore } from '../stores/notification'
import { confirmBox } from '../utils/confirm'
import type { NotificationItem } from '../api/notification'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const notifStore = useNotificationStore()
const drawerVisible = ref(false)

// 侧边栏折叠状态（持久化到本地存储）
const isCollapse = ref(localStorage.getItem('sidebar-collapsed') === '1')

// 头像地址：user.avatar 存文件 id，走缩略图接口并补 query token（img 标签无法带请求头）
const avatarSrc = computed(() => {
  const a = userStore.userInfo?.avatar
  if (!a) return ''
  return `/api/file/${a}/thumb?token=${encodeURIComponent(userStore.token || '')}`
})
function toggleSidebar() {
  isCollapse.value = !isCollapse.value
  localStorage.setItem('sidebar-collapsed', isCollapse.value ? '1' : '0')
}

// 从路由表读取菜单（取当前布局下的子路由）
const menus = computed(() =>
  (router.options.routes.find((r) => r.path === '/')?.children || []).map((r) => ({
    path: '/' + r.path,
    title: r.meta?.title as string,
    icon: r.meta?.icon as string,
  })),
)

// 按当前时段变化的问候语
const greeting = computed(() => {
  const h = new Date().getHours()
  if (h < 6) return '夜深了'
  if (h < 11) return '早上好'
  if (h < 14) return '中午好'
  if (h < 18) return '下午好'
  return '晚上好'
})

/** 深色模式：跟随 main.ts 初始化结果，切换持久化到 localStorage */
const isDark = ref(document.documentElement.classList.contains('dark'))
function toggleTheme() {
  isDark.value = !isDark.value
  document.documentElement.classList.toggle('dark', isDark.value)
  localStorage.setItem('theme', isDark.value ? 'dark' : 'light')
}

onMounted(() => {
  if (userStore.token && !userStore.userInfo) {
    userStore.fetchUserInfo().catch(() => {})
  }
  if (userStore.token) {
    notifStore.initWs(userStore.token).catch(() => {})
  }
})

function onCommand(cmd: string) {
  if (cmd === 'logout') {
    // 防误触：退出前二次确认
    confirmBox('确定要退出登录吗？', '退出登录', { type: 'warning' }).then((ok) => {
      if (!ok) return
      notifStore.resetWs()
      userStore.logout()
      router.push('/login')
    })
  } else if (cmd === 'profile') {
    router.push('/profile')
  }
}

// 通知类型 → 详情落地页；无映射的类型（如定时提醒）点击仅标记已读
const notifyRouteMap: Record<string, { path: string; query?: Record<string, string> }> = {
  schedule_due: { path: '/schedule' },
  budget_over: { path: '/expense' },
  health_rule: { path: '/health' },
  weekly_report: { path: '/health' },
  butler_patrol: { path: '/ai', query: { tab: 'butler' } },
}

function onNotifyClick(n: NotificationItem) {
  if (!n.isRead) notifStore.read(n.id)
  const target = notifyRouteMap[n.type]
  if (!target) return
  drawerVisible.value = false
  router.push(target)
}
</script>

<style scoped>
.layout {
  height: 100%;
}
.aside {
  background: var(--aside-gradient);
  display: flex;
  flex-direction: column;
  transition: width 0.2s;
}
.logo {
  height: 64px;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
  color: #fff;
  font-size: 16px;
  font-weight: bold;
  letter-spacing: 1px;
  flex-shrink: 0;
}
/* 折叠态 logo 只显示徽章并居中 */
.logo.mini {
  justify-content: center;
  padding: 0;
}
.logo-badge {
  width: 30px;
  height: 30px;
  border-radius: 9px;
  background: rgba(255, 255, 255, 0.18);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 15px;
}
.side-menu {
  border-right: none;
  background: transparent;
  padding: 8px 0;
  flex: 1;
  overflow-y: auto;
}
.side-menu :deep(.el-menu-item) {
  margin: 4px 10px;
  border-radius: 10px;
  height: 44px;
  transition: background 0.2s, color 0.2s;
}
.side-menu :deep(.el-menu-item:hover) {
  background: rgba(255, 255, 255, 0.08);
  background-color: rgba(255, 255, 255, 0.08) !important;
}
.side-menu :deep(.el-menu-item.is-active) {
  background: var(--brand-gradient);
  background-color: transparent;
  font-weight: 600;
}
/* 折叠态下菜单项收窄居中，避免图标偏移 */
.side-menu.el-menu--collapse :deep(.el-menu-item) {
  margin: 4px 6px;
  width: auto;
}
/* 侧边栏底部：深色模式开关条 */
.aside-theme {
  flex-shrink: 0;
  margin: 8px 10px 14px;
  padding: 10px 12px;
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.08);
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 10px;
  cursor: pointer;
  transition: background 0.2s;
}
.aside-theme:hover {
  background: rgba(255, 255, 255, 0.16);
}
.aside-theme.mini {
  justify-content: center;
  padding: 6px;
  margin: 8px 6px 14px;
}
.aside-theme-icon {
  width: 32px;
  height: 32px;
  border-radius: 50%;
  background: var(--brand-gradient);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  flex-shrink: 0;
}
.aside-theme-text {
  color: #fff;
  font-size: 13px;
  font-weight: 600;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
/* 顶栏小头像 */
.user-avatar-sm {
  width: 22px;
  height: 22px;
  border-radius: 50%;
  object-fit: cover;
}
.header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  background: var(--surface-card);
  box-shadow: var(--shadow-header);
}
.header-right {
  display: flex;
  align-items: center;
  gap: 16px;
}
.page-title {
  font-size: 16px;
  font-weight: 600;
}
/* 顶栏时段问候语 */
.greeting {
  font-size: 13px;
  color: var(--text-secondary);
  white-space: nowrap;
}
/* 侧边栏折叠按钮与标题间距 */
.fold-btn {
  margin-right: 4px;
}
.user-info {
  display: flex;
  align-items: center;
  gap: 4px;
  cursor: pointer;
  color: var(--el-text-color-regular);
}
.main {
  background: var(--page-bg);
  padding: 20px;
}
.notify-toolbar {
  display: flex;
  justify-content: flex-end;
  margin-bottom: 8px;
}
.notify-item {
  padding: 10px 12px;
  border-radius: 10px;
  cursor: pointer;
  margin-bottom: 8px;
  border: 1px solid var(--border-soft);
}
.notify-item.unread {
  background: var(--brand-light-9);
  border-color: var(--el-color-primary-light-7);
}
.notify-head {
  display: flex;
  align-items: center;
  gap: 8px;
}
.notify-title {
  font-weight: 600;
  font-size: 14px;
}
.notify-content {
  font-size: 13px;
  color: var(--el-text-color-regular);
  margin-top: 4px;
  white-space: pre-wrap;
}
.notify-time {
  font-size: 12px;
  color: var(--text-secondary);
  margin-top: 4px;
}
.notify-more {
  text-align: center;
  padding: 4px 0 8px;
}
.notify-end {
  font-size: 12px;
  color: var(--text-placeholder);
}
</style>
